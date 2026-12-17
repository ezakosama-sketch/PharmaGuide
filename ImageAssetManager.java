package com.pharmaguide360.gui.components;

import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.medicines.ActiveIngredient;
import com.pharmaguide360.medicines.Medicine;
import com.pharmaguide360.users.Doctor;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javafx.application.Platform;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelWriter;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

/**
 * Thread-safe, non-blocking local asset loader and in-memory cache for offline PNG visuals.
 * Resolves paths across workspace folders and packaged JAR resources, never accesses external URLs,
 * and supplies deterministic programmatic fallback images if an asset file is missing or unreadable.
 */
public final class ImageAssetManager {
    public static final String DOC_GENERAL_FEMALE = "doctors/doctor_general_female.png";
    public static final String DOC_CARDIOLOGY_MALE = "doctors/doctor_cardiology_male.png";
    public static final String DOC_DERMATOLOGY_MALE = "doctors/doctor_dermatology_male.png";
    public static final String DOC_SPECIALIST_FEMALE = "doctors/doctor_specialist_female.png";

    public static final String HOSP_MEDICAL_CENTER = "hospitals/hospital_medical_center.png";
    public static final String HOSP_HEART_PAVILION = "hospitals/hospital_heart_pavilion.png";
    public static final String HOSP_RECEPTION = "hospitals/hospital_reception.png";

    public static final String PHARM_SHIFA = "pharmacies/pharmacy_shifa_storefront.png";
    public static final String PHARM_MEDHUB = "pharmacies/pharmacy_medhub_interior.png";
    public static final String PHARM_CRESCENT = "pharmacies/pharmacy_crescent_wellness.png";
    public static final String PHARM_ARCHIVE = "pharmacies/pharmacy_archive_classic.png";

    public static final String MED_ANALGESIC = "medicines/med_analgesic_tablets.png";
    public static final String MED_NSAID = "medicines/med_nsaid_relief.png";
    public static final String MED_ANTIBIOTIC = "medicines/med_antibiotic_capsules.png";
    public static final String MED_CARDIO = "medicines/med_cardio_care.png";
    public static final String MED_GASTRIC = "medicines/med_gastric_shield.png";
    public static final String MED_ALLERGY_METABOLIC = "medicines/med_allergy_metabolic.png";

    public static final String ILL_PATIENT_CARE = "illustrations/ill_patient_care.png";
    public static final String ILL_APPOINTMENTS = "illustrations/ill_appointments.png";
    public static final String ILL_MEDICAL_RECORDS = "illustrations/ill_medical_records.png";
    public static final String ILL_PHARMACY_DELIVERY = "illustrations/ill_pharmacy_delivery.png";

    private static final List<String> KNOWN_ASSETS = List.of(
            DOC_GENERAL_FEMALE, DOC_CARDIOLOGY_MALE, DOC_DERMATOLOGY_MALE, DOC_SPECIALIST_FEMALE,
            HOSP_MEDICAL_CENTER, HOSP_HEART_PAVILION, HOSP_RECEPTION,
            PHARM_SHIFA, PHARM_MEDHUB, PHARM_CRESCENT, PHARM_ARCHIVE,
            MED_ANALGESIC, MED_NSAID, MED_ANTIBIOTIC, MED_CARDIO, MED_GASTRIC, MED_ALLERGY_METABOLIC,
            ILL_PATIENT_CARE, ILL_APPOINTMENTS, ILL_MEDICAL_RECORDS, ILL_PHARMACY_DELIVERY
    );

    private static final ImageAssetManager DEFAULT_INSTANCE = new ImageAssetManager(Paths.get("assets"));

    private final Path assetRoot;
    private final ConcurrentHashMap<String, Image> cache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CompletableFuture<Image>> inflight = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Image> fallbackCache = new ConcurrentHashMap<>();
    private final ExecutorService loaderExecutor = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "pg360-asset-loader");
        thread.setDaemon(true);
        return thread;
    });

    public ImageAssetManager(Path assetRoot) {
        this.assetRoot = Objects.requireNonNull(assetRoot, "Asset root path is required.")
                .toAbsolutePath().normalize();
    }

    public static ImageAssetManager getDefault() {
        return DEFAULT_INSTANCE;
    }

    public static List<String> listKnownAssets() {
        return KNOWN_ASSETS;
    }

    public Path getAssetRoot() {
        return assetRoot;
    }

    /**
     * Resolves an asset key strictly inside {@link #assetRoot} when present on disk, rejecting
     * traversal or absolute escapes. Returns {@code null} if not found as a local regular file.
     */
    public Path resolveLocalAssetPath(String assetKey) {
        String normalizedKey = sanitizeAssetKey(assetKey);
        if (normalizedKey == null) {
            return null;
        }
        Path candidate = assetRoot.resolve(normalizedKey).normalize();
        if (!candidate.startsWith(assetRoot) || Files.isSymbolicLink(candidate)) {
            return null;
        }
        if (Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
            return candidate;
        }
        Path fallbackRelative = Paths.get("..", "assets").toAbsolutePath().normalize().resolve(normalizedKey).normalize();
        if (fallbackRelative.startsWith(Paths.get("..", "assets").toAbsolutePath().normalize())
                && Files.isRegularFile(fallbackRelative, LinkOption.NOFOLLOW_LINKS)) {
            return fallbackRelative;
        }
        return null;
    }

    /** True when the asset exists either on disk under {@code assets/} or as a bundled JAR resource. */
    public boolean isAssetAvailable(String assetKey) {
        String normalizedKey = sanitizeAssetKey(assetKey);
        if (normalizedKey == null) {
            return false;
        }
        if (resolveLocalAssetPath(normalizedKey) != null) {
            return true;
        }
        return ImageAssetManager.class.getResource("/assets/" + normalizedKey) != null;
    }

    /**
     * Immediately assigns a cached image or lightweight fallback onto {@code view}, then loads the
     * target PNG asynchronously on a background thread and swaps it in on the JavaFX Application Thread.
     */
    public void loadInto(ImageView view, String assetKey, double fitWidth, double fitHeight, ThemePalette palette) {
        if (view == null) {
            return;
        }
        view.setPreserveRatio(true);
        view.setSmooth(true);
        if (fitWidth > 0) {
            view.setFitWidth(fitWidth);
        }
        if (fitHeight > 0) {
            view.setFitHeight(fitHeight);
        }
        String cacheKey = buildCacheKey(assetKey, fitWidth, fitHeight);
        Image cached = cacheKey != null ? cache.get(cacheKey) : null;
        if (cached != null) {
            view.setImage(cached);
            return;
        }
        view.setImage(getOrCreateFallbackImage(assetKey, fitWidth, fitHeight, palette));
        if (cacheKey == null) {
            return;
        }
        loadAsync(assetKey, fitWidth, fitHeight, palette).thenAccept(image -> {
            if (image == null) {
                return;
            }
            Runnable apply = () -> view.setImage(image);
            if (Platform.isFxApplicationThread()) {
                apply.run();
            } else {
                Platform.runLater(apply);
            }
        });
    }

    /** Asynchronously loads and caches an image without blocking the JavaFX UI thread. */
    public CompletableFuture<Image> loadAsync(String assetKey, double width, double height, ThemePalette palette) {
        String normalizedKey = sanitizeAssetKey(assetKey);
        if (normalizedKey == null) {
            return CompletableFuture.completedFuture(getOrCreateFallbackImage("invalid", width, height, palette));
        }
        String cacheKey = buildCacheKey(normalizedKey, width, height);
        Image cached = cache.get(cacheKey);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return inflight.computeIfAbsent(cacheKey, ignored ->
                CompletableFuture.supplyAsync(() -> {
                    try {
                        Image loaded = readImageFromDiskOrResource(normalizedKey, width, height);
                        if (loaded != null && !loaded.isError() && loaded.getWidth() > 0) {
                            cache.put(cacheKey, loaded);
                            return loaded;
                        }
                    } catch (RuntimeException ignoredEx) {
                        // Fall back to generated placeholder below.
                    }
                    return getOrCreateFallbackImage(normalizedKey, width, height, palette);
                }, loaderExecutor).whenComplete((res, err) -> inflight.remove(cacheKey)));
    }

    /** Loads synchronously (primarily for tests or off-FX prewarming), returning fallback if missing. */
    public Image loadSynchronouslyOrFallback(String assetKey, double width, double height, ThemePalette palette) {
        String normalizedKey = sanitizeAssetKey(assetKey);
        if (normalizedKey == null) {
            return getOrCreateFallbackImage("invalid", width, height, palette);
        }
        String cacheKey = buildCacheKey(normalizedKey, width, height);
        Image cached = cache.get(cacheKey);
        if (cached != null) {
            return cached;
        }
        Image loaded = readImageFromDiskOrResource(normalizedKey, width, height);
        if (loaded != null && !loaded.isError() && loaded.getWidth() > 0) {
            cache.put(cacheKey, loaded);
            return loaded;
        }
        return getOrCreateFallbackImage(normalizedKey, width, height, palette);
    }

    public int getCacheSize() {
        return cache.size();
    }

    public void clearCache() {
        cache.clear();
        fallbackCache.clear();
    }

    private Image readImageFromDiskOrResource(String normalizedKey, double width, double height) {
        Path diskPath = resolveLocalAssetPath(normalizedKey);
        if (diskPath != null) {
            try (InputStream stream = Files.newInputStream(diskPath)) {
                return decodeStream(stream, width, height);
            } catch (IOException ignored) {
                return null;
            }
        }
        try (InputStream resourceStream = ImageAssetManager.class.getResourceAsStream("/assets/" + normalizedKey)) {
            if (resourceStream != null) {
                return decodeStream(resourceStream, width, height);
            }
        } catch (IOException ignored) {
            return null;
        }
        return null;
    }

    private Image decodeStream(InputStream stream, double width, double height) {
        if (width > 0 && height > 0) {
            return new Image(stream, width, height, true, true);
        }
        return new Image(stream);
    }

    /** Pure-Java deterministic fallback visual (deep navy + teal clinical emblem) if PNG is absent. */
    public Image getOrCreateFallbackImage(String keyHint, double reqWidth, double reqHeight, ThemePalette palette) {
        int w = (int) Math.max(48, Math.min(360, Math.round(reqWidth > 0 ? reqWidth : 96)));
        int h = (int) Math.max(48, Math.min(360, Math.round(reqHeight > 0 ? reqHeight : 96)));
        String key = (keyHint == null ? "default" : keyHint) + "@" + w + "x" + h + ":"
                + (palette != null ? palette.getMode().name() : "LIGHT");
        return fallbackCache.computeIfAbsent(key, ignored -> renderClinicalFallbackTile(w, h, palette));
    }

    private static Image renderClinicalFallbackTile(int width, int height, ThemePalette palette) {
        WritableImage img = new WritableImage(width, height);
        PixelWriter writer = img.getPixelWriter();
        Color bg = palette != null ? palette.getTealBg() : Color.web("#E6F4F1");
        Color border = palette != null ? palette.getBorder() : Color.web("#CBD5E1");
        Color accent = palette != null ? palette.getTeal() : Color.web("#0D9488");
        Color navy = palette != null ? palette.getPrimary() : Color.web("#0F2D4E");

        int cx = width / 2;
        int cy = height / 2;
        int armHalfLen = Math.max(8, Math.min(width, height) / 5);
        int armHalfThick = Math.max(3, armHalfLen / 3);
        int badgeRadius = Math.max(14, Math.min(width, height) / 3);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                boolean isBorder = x < 2 || y < 2 || x >= width - 2 || y >= height - 2;
                if (isBorder) {
                    writer.setColor(x, y, border);
                    continue;
                }
                int dx = x - cx;
                int dy = y - cy;
                boolean inCross = (Math.abs(dx) <= armHalfThick && Math.abs(dy) <= armHalfLen)
                        || (Math.abs(dy) <= armHalfThick && Math.abs(dx) <= armHalfLen);
                if (inCross) {
                    writer.setColor(x, y, accent);
                } else if (dx * dx + dy * dy <= badgeRadius * badgeRadius) {
                    writer.setColor(x, y, navy);
                } else {
                    writer.setColor(x, y, bg);
                }
            }
        }
        return img;
    }

    /** Maps a doctor to a distinct local portrait matching specialty and identity. */
    public static String resolveDoctorAsset(Doctor doctor) {
        if (doctor == null) {
            return DOC_GENERAL_FEMALE;
        }
        String spec = doctor.getSpecialization() == null ? "" : doctor.getSpecialization().toLowerCase(Locale.ROOT);
        String name = doctor.getName() == null ? "" : doctor.getName().toLowerCase(Locale.ROOT);
        if (spec.contains("cardio")) {
            return DOC_CARDIOLOGY_MALE;
        }
        if (spec.contains("derma")) {
            return DOC_DERMATOLOGY_MALE;
        }
        if (name.contains("layla")) {
            return DOC_GENERAL_FEMALE;
        }
        return (doctor.getId() % 2 == 0) ? DOC_SPECIALIST_FEMALE : DOC_GENERAL_FEMALE;
    }

    /** Maps a pharmacy to a distinct local storefront or interior visual. */
    public static String resolvePharmacyAsset(int pharmacyId, String pharmacyName, boolean active) {
        if (!active) {
            return PHARM_ARCHIVE;
        }
        String lower = pharmacyName == null ? "" : pharmacyName.toLowerCase(Locale.ROOT);
        if (lower.contains("medhub")) {
            return PHARM_MEDHUB;
        }
        if (lower.contains("crescent") || lower.contains("wellness")) {
            return PHARM_CRESCENT;
        }
        if (lower.contains("shifa")) {
            return PHARM_SHIFA;
        }
        return switch (Math.abs(pharmacyId) % 3) {
            case 0 -> PHARM_CRESCENT;
            case 1 -> PHARM_SHIFA;
            default -> PHARM_MEDHUB;
        };
    }

    /** Maps a medicine to a distinct pharmaceutical category packaging image. */
    public static String resolveMedicineAsset(Medicine medicine) {
        if (medicine == null) {
            return MED_ANALGESIC;
        }
        String joined = (medicine.getName() + " " + medicine.getDescription() + " "
                + medicine.getActiveIngredients().stream()
                .map(ActiveIngredient::getName).reduce("", (a, b) -> a + " " + b))
                .toLowerCase(Locale.ROOT);
        if (joined.contains("amoxi") || joined.contains("antibiotic")) {
            return MED_ANTIBIOTIC;
        }
        if (joined.contains("apixaban") || joined.contains("atorva") || joined.contains("aspirin")
                || joined.contains("cholesterol") || joined.contains("cardio")) {
            return MED_CARDIO;
        }
        if (joined.contains("omeprazole") || joined.contains("gastro") || joined.contains("reflux")) {
            return MED_GASTRIC;
        }
        if (joined.contains("ibuprofen") || joined.contains("nsaid") || joined.contains("flexo")) {
            return MED_NSAID;
        }
        if (joined.contains("cetirizine") || joined.contains("metformin") || joined.contains("allergy")) {
            return MED_ALLERGY_METABOLIC;
        }
        return MED_ANALGESIC;
    }

    /** Maps a clinical specialization to an appropriate medical facility image. */
    public static String resolveHospitalAsset(String specialization) {
        String lower = specialization == null ? "" : specialization.toLowerCase(Locale.ROOT);
        if (lower.contains("cardio")) {
            return HOSP_HEART_PAVILION;
        }
        if (lower.contains("reception") || lower.contains("derma")) {
            return HOSP_RECEPTION;
        }
        return HOSP_MEDICAL_CENTER;
    }

    private static String sanitizeAssetKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String trimmed = rawKey.trim().replace('\\', '/');
        while (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.contains("..") || trimmed.contains(":") || trimmed.isEmpty()) {
            return null;
        }
        return trimmed;
    }

    private static String buildCacheKey(String rawKey, double width, double height) {
        String normalized = sanitizeAssetKey(rawKey);
        if (normalized == null) {
            return null;
        }
        return normalized + "|" + Math.round(Math.max(0, width)) + "x" + Math.round(Math.max(0, height));
    }
}
