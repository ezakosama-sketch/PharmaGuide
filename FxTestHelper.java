package com.pharmaguide360;

import java.nio.file.Paths;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javafx.application.Platform;
import org.junit.jupiter.api.Assumptions;

final class FxTestHelper {
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);
    private static final AtomicBoolean AVAILABLE = new AtomicBoolean(false);

    private FxTestHelper() {
    }

    static synchronized void ensureToolkit() {
        if (INITIALIZED.compareAndSet(false, true)) {
            try {
                if (System.getProperty("javafx.cachedir") == null
                        || System.getProperty("javafx.cachedir").isBlank()) {
                    System.setProperty("javafx.cachedir",
                            Paths.get(System.getProperty("java.io.tmpdir"),
                                    "pharmaguide360-surefire-jfx-cache").toString());
                }
                CountDownLatch latch = new CountDownLatch(1);
                Platform.startup(latch::countDown);
                AVAILABLE.set(latch.await(5, TimeUnit.SECONDS));
            } catch (IllegalStateException alreadyStarted) {
                AVAILABLE.set(probeToolkit());
            } catch (Throwable unavailable) {
                AVAILABLE.set(false);
            }
        }
        Assumptions.assumeTrue(AVAILABLE.get(), "JavaFX graphics toolkit unavailable");
    }

    private static boolean probeToolkit() {
        try {
            CountDownLatch probe = new CountDownLatch(1);
            Platform.runLater(probe::countDown);
            return probe.await(3, TimeUnit.SECONDS);
        } catch (Throwable t) {
            return false;
        }
    }

    static void runOnFxThread(Runnable action) throws Exception {
        ensureToolkit();
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("FX action timed out");
        }
        if (error.get() != null) {
            throw new RuntimeException(error.get());
        }
    }
}
