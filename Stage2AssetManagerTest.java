package com.pharmaguide360;

import com.pharmaguide360.gui.components.ImageAssetManager;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.users.Doctor;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Automated Stage 2 tests covering offline asset availability, distinct entity mappings,
 * in-memory caching, non-blocking FX UI updates, fallback handling, classpath fallback,
 * path-traversal rejection, and concurrent thread safety.
 */
class Stage2AssetManagerTest {

    @BeforeAll
    static void initFx() {
        FxTestHelper.ensureToolkit();
    }

    @Test
    void all21HealthcareAssetsExistAndLoadCleanly(@TempDir Path tempDir) throws Exception {
        ImageAssetManager manager = new ImageAssetManager(Path.of("assets"));
        List<String> keys = ImageAssetManager.listKnownAssets();
        assertEquals(21, keys.size());
        assertEquals(21, new HashSet<>(keys).size());

        for (String key : keys) {
            assertTrue(manager.isAssetAvailable(key), "Missing asset: " + key);
            Path localPath = manager.resolveLocalAssetPath(key);
            assertNotNull(localPath, "Local disk asset path should resolve: " + key);
            assertTrue(Files.size(localPath) > 512, "Asset file too small / invalid: " + key);

            Image image = manager.loadAsync(key, 128, 128, ThemePalette.of(ThemeMode.LIGHT))
                    .get(10, TimeUnit.SECONDS);
            assertNotNull(image, "Loaded image must not be null: " + key);
            assertFalse(image.isError(), "Loaded image had decode error: " + key);
            assertTrue(image.getWidth() > 0 && image.getHeight() > 0, "Invalid decoded dimensions: " + key);
        }
        assertEquals(21, manager.getCacheSize());
        manager.clearCache();
        assertEquals(0, manager.getCacheSize());
    }

    @Test
    void distinctEntityMappingsUseVariedAssets() {
        Doctor cardio = new Doctor(1, "Dr. Tariq", "tariq@pg.test", "0501112233", "h", "s",
                "Cardiology", 12, new BigDecimal("250.00"));
        Doctor derma = new Doctor(2, "Dr. Sami", "sami@pg.test", "0501112234", "h", "s",
                "Dermatology", 9, new BigDecimal("180.00"));
        Doctor general = new Doctor(3, "Dr. Layla", "layla@pg.test", "0501112235", "h", "s",
                "Family Medicine", 7, new BigDecimal("150.00"));
        Doctor neuro = new Doctor(4, "Dr. Nadia", "nadia@pg.test", "0501112236", "h", "s",
                "Neurology", 11, new BigDecimal("220.00"));

        Set<String> docAssets = Set.of(
                ImageAssetManager.resolveDoctorAsset(cardio),
                ImageAssetManager.resolveDoctorAsset(derma),
                ImageAssetManager.resolveDoctorAsset(general),
                ImageAssetManager.resolveDoctorAsset(neuro)
        );
        assertEquals(4, docAssets.size(), "Doctors across distinct specialties/identities must get distinct assets");

        Set<String> pharmAssets = Set.of(
                ImageAssetManager.resolvePharmacyAsset(1, "Shifa Care Pharmacy", true),
                ImageAssetManager.resolvePharmacyAsset(2, "MedHub Central Pharmacy", true),
                ImageAssetManager.resolvePharmacyAsset(3, "Crescent Wellness Pharmacy", true),
                ImageAssetManager.resolvePharmacyAsset(4, "Old Depot Pharmacy", false)
        );
        assertEquals(4, pharmAssets.size(), "Pharmacies must map to 4 distinct visuals");

        Set<String> hospAssets = Set.of(
                ImageAssetManager.resolveHospitalAsset("Cardiology"),
                ImageAssetManager.resolveHospitalAsset("Dermatology"),
                ImageAssetManager.resolveHospitalAsset("General Medicine")
        );
        assertEquals(3, hospAssets.size(), "Hospital contexts must map to 3 distinct visuals");

        Medicine m1 = new Medicine(1, "ParaCare 500", "Analgesic relief", "500mg");
        m1.addActiveIngredient(new ActiveIngredient(1, "Paracetamol", ""));
        Medicine m2 = new Medicine(2, "FlexoRelief 400", "Anti-inflammatory NSAID", "400mg");
        m2.addActiveIngredient(new ActiveIngredient(2, "Ibuprofen", ""));
        Medicine m3 = new Medicine(3, "AmoxiPrime 500", "Broad spectrum antibiotic", "500mg");
        m3.addActiveIngredient(new ActiveIngredient(3, "Amoxicillin", ""));
        Medicine m4 = new Medicine(4, "CardioShield 20", "Cholesterol & cardio care", "20mg");
        m4.addActiveIngredient(new ActiveIngredient(4, "Atorvastatin", ""));
        Medicine m5 = new Medicine(5, "GastroCalm 20", "Gastric reflux control", "20mg");
        m5.addActiveIngredient(new ActiveIngredient(5, "Omeprazole", ""));
        Medicine m6 = new Medicine(6, "AllergyClear 10", "Antihistamine", "10mg");
        m6.addActiveIngredient(new ActiveIngredient(6, "Cetirizine", ""));

        Set<String> medAssets = Set.of(
                ImageAssetManager.resolveMedicineAsset(m1),
                ImageAssetManager.resolveMedicineAsset(m2),
                ImageAssetManager.resolveMedicineAsset(m3),
                ImageAssetManager.resolveMedicineAsset(m4),
                ImageAssetManager.resolveMedicineAsset(m5),
                ImageAssetManager.resolveMedicineAsset(m6)
        );
        assertEquals(6, medAssets.size(), "Medicines across categories must map to 6 distinct visuals");
    }

    @Test
    void cachingReturnsIdenticalInstanceOnRepeatLoads() throws Exception {
        ImageAssetManager manager = new ImageAssetManager(Path.of("assets"));
        ThemePalette light = ThemePalette.of(ThemeMode.LIGHT);

        Image first = manager.loadAsync(ImageAssetManager.MED_CARDIO, 96, 96, light).get(5, TimeUnit.SECONDS);
        Image second = manager.loadAsync(ImageAssetManager.MED_CARDIO, 96, 96, light).get(5, TimeUnit.SECONDS);
        Image third = manager.loadSynchronouslyOrFallback(ImageAssetManager.MED_CARDIO, 96, 96, light);

        assertSame(first, second, "Cached async load must return identical Image instance");
        assertSame(first, third, "Cached sync load must return identical Image instance");
        assertEquals(1, manager.getCacheSize());
    }

    @Test
    void missingCorruptAndTraversalPathsProduceFallbackWithoutThrowing(@TempDir Path tempDir) throws Exception {
        Path doctorsDir = Files.createDirectories(tempDir.resolve("doctors"));
        Files.writeString(doctorsDir.resolve("corrupt.png"), "not-a-valid-png-payload");

        ImageAssetManager manager = new ImageAssetManager(tempDir);
        ThemePalette dark = ThemePalette.of(ThemeMode.DARK);

        assertFalse(manager.isAssetAvailable("../data/pharmaguide360.dat"));
        assertFalse(manager.isAssetAvailable("https://example.com/image.png"));
        assertFalse(manager.isAssetAvailable("doctors/does_not_exist_12345.png"));

        Image missing = manager.loadAsync("doctors/does_not_exist_12345.png", 100, 100, dark).get(5, TimeUnit.SECONDS);
        Image corrupt = manager.loadAsync("doctors/corrupt.png", 100, 100, dark).get(5, TimeUnit.SECONDS);
        Image traversal = manager.loadAsync("../data/pharmaguide360.dat", 100, 100, dark).get(5, TimeUnit.SECONDS);
        Image external = manager.loadSynchronouslyOrFallback("https://example.com/pic.png", 100, 100, dark);

        for (Image fallback : List.of(missing, corrupt, traversal, external)) {
            assertNotNull(fallback);
            assertFalse(fallback.isError());
            assertEquals(100.0, fallback.getWidth(), 0.5);
            assertEquals(100.0, fallback.getHeight(), 0.5);
        }
        assertEquals(0, manager.getCacheSize(), "Fallback renders must not pollute asset cache");
    }

    @Test
    void classpathFallbackLoadsWhenLocalFolderIsEmpty(@TempDir Path emptyRoot) throws Exception {
        ImageAssetManager manager = new ImageAssetManager(emptyRoot);
        assertNull(manager.resolveLocalAssetPath(ImageAssetManager.DOC_GENERAL_FEMALE));
        assertTrue(manager.isAssetAvailable(ImageAssetManager.DOC_GENERAL_FEMALE),
                "Packaged classpath /assets/ resource must remain available even without local folder");

        Image img = manager.loadAsync(ImageAssetManager.DOC_GENERAL_FEMALE, 120, 120, ThemePalette.of(ThemeMode.LIGHT))
                .get(5, TimeUnit.SECONDS);
        assertNotNull(img);
        assertFalse(img.isError());
        assertTrue(img.getWidth() > 0);
    }

    @Test
    void loadIntoPopulatesImageViewNonBlockingOnFxThread() throws Exception {
        ImageAssetManager manager = new ImageAssetManager(Path.of("assets"));
        ThemePalette light = ThemePalette.of(ThemeMode.LIGHT);
        ImageView[] holder = new ImageView[1];
        Image[] immediateRef = new Image[1];

        FxTestHelper.runOnFxThread(() -> {
            ImageView view = new ImageView();
            manager.loadInto(view, ImageAssetManager.ILL_APPOINTMENTS, 160, 90, light);
            immediateRef[0] = view.getImage();
            holder[0] = view;
        });

        assertNotNull(immediateRef[0], "loadInto must assign placeholder immediately without blocking FX thread");
        assertEquals(160.0, holder[0].getFitWidth(), 0.1);
        assertEquals(90.0, holder[0].getFitHeight(), 0.1);

        // Wait briefly for background decode + Platform.runLater swap.
        long deadline = System.currentTimeMillis() + 5000L;
        while (System.currentTimeMillis() < deadline && manager.getCacheSize() == 0) {
            Thread.sleep(25);
        }
        assertEquals(1, manager.getCacheSize());

        FxTestHelper.runOnFxThread(() -> {
            Image finalImg = holder[0].getImage();
            assertNotNull(finalImg);
            assertFalse(finalImg.isError());
            assertNotSame(immediateRef[0], finalImg, "ImageView should transition from fallback to loaded PNG");
        });
    }

    @Test
    void concurrentLoadsRemainThreadSafe() throws Exception {
        ImageAssetManager manager = new ImageAssetManager(Path.of("assets"));
        ThemePalette light = ThemePalette.of(ThemeMode.LIGHT);
        List<String> keys = ImageAssetManager.listKnownAssets();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch ready = new CountDownLatch(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<List<Image>>> tasks = new ArrayList<>();

        for (int t = 0; t < 8; t++) {
            final int workerId = t;
            tasks.add(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                List<Image> results = new ArrayList<>();
                for (int i = 0; i < keys.size(); i++) {
                    String key = keys.get((i + workerId) % keys.size());
                    CompletableFuture<Image> future = manager.loadAsync(key, 80, 80, light);
                    results.add(future.get(10, TimeUnit.SECONDS));
                }
                return results;
            });
        }

        List<Future<List<Image>>> futures = new ArrayList<>();
        for (Callable<List<Image>> task : tasks) {
            futures.add(pool.submit(task));
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        for (Future<List<Image>> future : futures) {
            List<Image> loaded = future.get(15, TimeUnit.SECONDS);
            assertEquals(keys.size(), loaded.size());
            for (Image img : loaded) {
                assertNotNull(img);
                assertFalse(img.isError());
                assertTrue(img.getWidth() > 0);
            }
        }
        pool.shutdownNow();
        assertEquals(21, manager.getCacheSize());
    }
}
