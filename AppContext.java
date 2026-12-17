package com.pharmaguide360.gui;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.theme.I18n;
import com.pharmaguide360.gui.theme.Language;
import com.pharmaguide360.gui.theme.ThemeMode;
import com.pharmaguide360.gui.theme.ThemePalette;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.services.AdminAnalyticsService;
import com.pharmaguide360.services.AppointmentService;
import com.pharmaguide360.services.AuditService;
import com.pharmaguide360.services.BackupService;
import com.pharmaguide360.services.MedicalRecordService;
import com.pharmaguide360.services.MedicineService;
import com.pharmaguide360.services.PharmacyService;
import com.pharmaguide360.services.PrescriptionService;
import com.pharmaguide360.services.UserService;
import com.pharmaguide360.storage.DataStorage;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.storage.SampleData;
import com.pharmaguide360.storage.TestDatasetPopulator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Stream;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

/**
 * Shared application context wiring {@link DataStorage}, {@link SessionContext},
 * session-aware services, and UI theme/language state.
 */
public class AppContext {
    private final DataStorage storage;
    private Database database;
    private final SessionContext sessionContext;
    private UserService userService;
    private AppointmentService appointmentService;
    private MedicalRecordService medicalRecordService;
    private MedicineService medicineService;
    private PrescriptionService prescriptionService;
    private PharmacyService pharmacyService;
    private AuditService auditService;
    private AdminAnalyticsService adminAnalyticsService;
    private BackupService backupService;
    private final Object storageLock = new Object();
    private final boolean testEnvironment;

    private final ObjectProperty<ThemeMode> themeMode = new SimpleObjectProperty<>(ThemeMode.LIGHT);
    private final ObjectProperty<Language> language = new SimpleObjectProperty<>(Language.EN);

    public AppContext(DataStorage storage, Database database) {
        this(storage, database, false);
    }

    public AppContext(DataStorage storage, Database database, boolean testEnvironment) {
        this.storage = storage;
        this.sessionContext = new SessionContext();
        this.testEnvironment = testEnvironment;
        wireDatabase(database);
    }

    private void wireDatabase(Database db) {
        this.database = db;
        this.userService = new UserService(db, sessionContext);
        this.appointmentService = new AppointmentService(db, sessionContext);
        this.medicalRecordService = new MedicalRecordService(db, sessionContext);
        this.medicineService = new MedicineService(db, sessionContext);
        this.prescriptionService = new PrescriptionService(db, sessionContext);
        this.pharmacyService = new PharmacyService(db, sessionContext);
        this.auditService = new AuditService(db, sessionContext);
        this.adminAnalyticsService = new AdminAnalyticsService(db, sessionContext);
        this.backupService = new BackupService(storage, db, sessionContext);
    }

    /** Atomically switches the active in-memory database after verified backup restoration. */
    public void applyRestoredDatabase(Database restored) {
        synchronized (storageLock) {
            wireDatabase(restored);
            var current = sessionContext.getCurrentUser();
            if (current != null) {
                var refreshed = restored.getUsers().values().stream()
                        .filter(u -> u.getEmail().equalsIgnoreCase(current.getEmail()) && u.isActive())
                        .findFirst()
                        .orElse(null);
                sessionContext.setCurrentUser(refreshed);
            }
        }
    }

    public static AppContext initialize(Path dataFile) {
        return initializeInternal(dataFile, false);
    }

    /** Initializes an isolated test environment populated via {@link TestDatasetPopulator} when absent. */
    public static AppContext initializeTestEnvironment(Path testDataFile) {
        return initializeInternal(testDataFile, true);
    }

    /**
     * Deliberately resets and reseeds ONLY the isolated test environment under
     * {@code data/test-environment/}. Rejects production paths, symlinks, and path traversal.
     */
    public static AppContext resetTestEnvironment() throws IOException {
        return resetTestEnvironment(
                Paths.get(TestDatasetPopulator.TEST_ENV_DIR),
                Paths.get(TestDatasetPopulator.TEST_DATA_FILE));
    }

    /**
     * Strictly validates that {@code targetDataFile} resides inside {@code allowedTestEnvRoot}
     * (never production files or symlinks), removes old isolated test files, and reseeds.
     */
    public static AppContext resetTestEnvironment(Path allowedTestEnvRoot, Path targetDataFile)
            throws IOException {
        if (allowedTestEnvRoot == null || targetDataFile == null) {
            throw new ValidationException("Test environment root and target file are required.");
        }
        Path fileName = targetDataFile.getFileName();
        if (fileName == null || !fileName.toString().endsWith(".dat")) {
            throw new ValidationException("Test data target must be a .dat file inside test-environment.");
        }
        if (Files.isSymbolicLink(allowedTestEnvRoot)) {
            throw new ValidationException("Test environment root must not be a symbolic link.");
        }
        Path normalizedRoot = allowedTestEnvRoot.toAbsolutePath().normalize();
        Path normalizedTarget = targetDataFile.toAbsolutePath().normalize();
        if (!normalizedTarget.startsWith(normalizedRoot) || normalizedTarget.equals(normalizedRoot)) {
            throw new ValidationException("Reset refused: target path escapes isolated test environment.");
        }
        // Explicitly reject default production filenames anywhere just in case.
        Path prodData = Paths.get("data", "pharmaguide360.dat").toAbsolutePath().normalize();
        Path prodBak = Paths.get("data", "pharmaguide360.dat.bak").toAbsolutePath().normalize();
        if (normalizedTarget.equals(prodData) || normalizedTarget.equals(prodBak)
                || "pharmaguide360.dat".equalsIgnoreCase(fileName.toString())) {
            throw new ValidationException("Reset refused: production data files can never be reset.");
        }
        Path cursor = normalizedTarget.getParent();
        while (cursor != null && !cursor.equals(normalizedRoot)) {
            if (Files.exists(cursor, LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(cursor)) {
                throw new ValidationException("Symbolic link inside test environment path is not allowed.");
            }
            cursor = cursor.getParent();
        }
        Files.createDirectories(normalizedRoot);
        Files.createDirectories(normalizedTarget.getParent());
        Path realRoot = normalizedRoot.toRealPath(LinkOption.NOFOLLOW_LINKS);
        Path realParent = normalizedTarget.getParent().toRealPath(LinkOption.NOFOLLOW_LINKS);
        if (!realParent.startsWith(realRoot)) {
            throw new ValidationException("Reset refused: resolved parent directory escapes test environment.");
        }
        Path validatedTarget = realParent.resolve(fileName);
        if (Files.isSymbolicLink(validatedTarget)) {
            throw new ValidationException("Reset refused: target file is a symbolic link.");
        }
        Files.deleteIfExists(validatedTarget);
        Path bak = realParent.resolve(fileName + ".bak");
        if (Files.isRegularFile(bak, LinkOption.NOFOLLOW_LINKS)) {
            Files.deleteIfExists(bak);
        }
        Path backupsDir = realParent.resolve("backups");
        if (Files.isDirectory(backupsDir, LinkOption.NOFOLLOW_LINKS)) {
            try (Stream<Path> stream = Files.list(backupsDir)) {
                for (Path p : stream.toList()) {
                    if (Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)
                            && p.getFileName().toString().endsWith(".dat")) {
                        Files.deleteIfExists(p);
                    }
                }
            }
        }
        DataStorage storage = new DataStorage(validatedTarget);
        Database db = createPopulatedDatabase(storage, true);
        return new AppContext(storage, db, true);
    }

    private static AppContext initializeInternal(Path dataFile, boolean testEnvironment) {
        DataStorage storage = new DataStorage(dataFile);
        Database db;
        try {
            db = storage.load().orElseGet(() -> createPopulatedDatabase(storage, testEnvironment));
        } catch (IOException e) {
            try {
                storage.quarantineCorruptFiles();
            } catch (IOException ignored) {
                // Keep startup resilient; fallback to clean database.
            }
            db = createPopulatedDatabase(storage, testEnvironment);
        }
        return new AppContext(storage, db, testEnvironment);
    }

    private static Database createPopulatedDatabase(DataStorage storage, boolean testEnvironment) {
        Database db = new Database();
        if (testEnvironment) {
            TestDatasetPopulator.populate(db);
        } else {
            SampleData.populate(db);
        }
        try {
            storage.save(db);
            if (testEnvironment) {
                // Save a second pass so test-environment .bak exists alongside an initial verified backup.
                storage.save(db);
                Path backupsDir = storage.getFile().getParent().resolve("backups");
                Files.createDirectories(backupsDir);
                String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
                Path initialBackup = backupsDir.resolve("pharmaguide360_seed_" + stamp + ".dat");
                storage.writeToTargetAtomically(initialBackup, db);
            }
        } catch (IOException ignored) {
            // Reported on subsequent user saves if disk is read-only.
        }
        return db;
    }

    public void save() throws IOException {
        synchronized (storageLock) {
            storage.save(database);
        }
    }

    public boolean saveQuietly() {
        try {
            save();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public SessionContext getSessionContext() {
        return sessionContext;
    }

    public UserService getUserService() {
        return userService;
    }

    public AppointmentService getAppointmentService() {
        return appointmentService;
    }

    public MedicalRecordService getMedicalRecordService() {
        return medicalRecordService;
    }

    public MedicineService getMedicineService() {
        return medicineService;
    }

    public PrescriptionService getPrescriptionService() {
        return prescriptionService;
    }

    public PharmacyService getPharmacyService() {
        return pharmacyService;
    }

    public AuditService getAuditService() {
        return auditService;
    }

    public AdminAnalyticsService getAdminAnalyticsService() {
        return adminAnalyticsService;
    }

    public BackupService getBackupService() {
        return backupService;
    }

    public ObjectProperty<ThemeMode> themeModeProperty() {
        return themeMode;
    }

    public ThemeMode getThemeMode() {
        return themeMode.get();
    }

    public ThemePalette getPalette() {
        return ThemePalette.of(themeMode.get());
    }

    public void toggleTheme() {
        themeMode.set(themeMode.get() == ThemeMode.LIGHT ? ThemeMode.DARK : ThemeMode.LIGHT);
    }

    public ObjectProperty<Language> languageProperty() {
        return language;
    }

    public Language getLanguage() {
        return language.get();
    }

    public void toggleLanguage() {
        language.set(language.get() == Language.EN ? Language.AR : Language.EN);
    }

    public String tr(String key) {
        return I18n.get(language.get(), key);
    }

    public boolean isTestEnvironment() {
        return testEnvironment;
    }
}
