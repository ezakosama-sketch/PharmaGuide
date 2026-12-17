package com.pharmaguide360.gui;

import com.pharmaguide360.main.Main;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import javafx.application.Application;

/**
 * Classpath-friendly main launcher. Starts the JavaFX desktop UI by default,
 * or delegates to the legacy console UI when {@code --cli} is passed.
 */
public final class GuiLauncher {
    private GuiLauncher() {
    }

    public static void main(String[] args) {
        ensureWritableJavaFxCache();
        for (int i = 0; i < args.length; i++) {
            if ("--cli".equalsIgnoreCase(args[i])) {
                String[] cliArgs = Arrays.stream(args)
                        .filter(a -> !"--cli".equalsIgnoreCase(a))
                        .toArray(String[]::new);
                Main.main(cliArgs);
                return;
            }
        }
        Application.launch(PharmaGuideApp.class, args);
    }

    static void ensureWritableJavaFxCache() {
        String existing = System.getProperty("javafx.cachedir");
        if (existing != null && !existing.isBlank()) {
            return;
        }
        Path cacheDir = Paths.get(System.getProperty("java.io.tmpdir"), "pharmaguide360-openjfx-cache");
        System.setProperty("javafx.cachedir", cacheDir.toString());
    }
}
