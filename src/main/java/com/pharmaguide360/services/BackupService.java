package com.pharmaguide360.services;

import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.DataStorage;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Safe administrative backup, recovery, and system health verification service.
 * Never overwrites the original {@code .bak} backup during timestamped backups or recovery,
 * validates files prior to restoration, and creates a pre-restore safety backup first.
 */
public class BackupService {
    private static final DateTimeFormatter STAMP_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");

    public record BackupInfo(
            String fileName,
            Path path,
            long sizeBytes,
            LocalDateTime modifiedAt,
            boolean validIntegrity,
            String statusMessage) {
    }

    public record SystemHealthReport(
            String appVersion,
            String javaVersion,
            String osName,
            String dataFilePath,
            boolean dataFileAvailable,
            boolean dataFileIntegrityOk,
            long dataFileSizeBytes,
            String originalBackupPath,
            boolean originalBackupAvailable,
            int timestampedBackupCount,
            LocalDateTime lastSuccessfulBackupAt,
            Map<String, Integer> recordCounts,
            boolean servicesHealthy,
            String warningMessage) {
    }

    private final DataStorage storage;
    private final Database db;
    private final Clock clock;
    private final AuthorizationGuard guard;
    private final AuditService auditService;
    private LocalDateTime lastBackupTimestamp;

    public BackupService(DataStorage storage, Database db, SessionContext session) {
        this(storage, db, Clock.systemDefaultZone(), session);
    }

    public BackupService(DataStorage storage, Database db, Clock clock, SessionContext session) {
        this.storage = storage;
        this.db = db;
        this.clock = clock;
        this.guard = session == null
                ? AuthorizationGuard.unenforced(db)
                : AuthorizationGuard.enforced(db, session);
        this.auditService = new AuditService(db, clock, session);
    }

    public Path getBackupDirectory() {
        return storage.getFile().getParent().resolve("backups");
    }

    /** Creates a verified timestamped backup inside {@code backups/} without altering {@code .bak}. */
    public BackupInfo createBackup() throws IOException {
        guard.requireRole(UserRole.ADMIN);
        Path backupDir = getBackupDirectory();
        Files.createDirectories(backupDir);
        LocalDateTime now = LocalDateTime.now(clock);
        String name = "pharmaguide360_" + STAMP_FORMAT.format(now) + ".dat";
        Path target = backupDir.resolve(name);
        storage.writeToTargetAtomically(target, db);

        // Verify the newly written backup reads cleanly via serialization filter.
        storage.loadVerified(target);
        lastBackupTimestamp = now;
        auditService.record("BACKUP_CREATE", "Backup", 0, "Created verified backup " + name, true);
        return inspectBackupFile(target);
    }

    public List<BackupInfo> listBackups() {
        guard.requireRole(UserRole.ADMIN);
        Path backupDir = getBackupDirectory();
        if (!Files.exists(backupDir) || !Files.isDirectory(backupDir)) {
            return List.of();
        }
        List<BackupInfo> results = new ArrayList<>();
        try (Stream<Path> stream = Files.list(backupDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".dat"))
                    .forEach(p -> results.add(inspectBackupFile(p)));
        } catch (IOException ex) {
            throw new ValidationException("Failed to list backups: " + ex.getMessage());
        }
        results.sort(Comparator.comparing(BackupInfo::modifiedAt).reversed()
                .thenComparing(BackupInfo::fileName).reversed());
        return results;
    }

    public BackupInfo inspectBackupFile(Path backupPath) {
        guard.requireRole(UserRole.ADMIN);
        try {
            long size = Files.size(backupPath);
            LocalDateTime modified = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(Files.getLastModifiedTime(backupPath).toMillis()),
                    clock.getZone() != null ? clock.getZone() : ZoneId.systemDefault());
            Database loaded = storage.loadVerified(backupPath);
            String summary = "Valid (Users=" + loaded.getUsers().size()
                    + ", Appointments=" + loaded.getAppointments().size()
                    + ", Orders=" + loaded.getOrders().size() + ")";
            return new BackupInfo(backupPath.getFileName().toString(), backupPath, size,
                    modified, true, summary);
        } catch (IOException ex) {
            return new BackupInfo(backupPath.getFileName().toString(), backupPath, 0L,
                    LocalDateTime.now(clock), false, "Corrupt/incompatible: " + ex.getMessage());
        }
    }

    /**
     * Validates {@code backupFile} (must be a regular {@code .dat} file resolved inside the
     * backup directory with no traversal or symlink escape), verifies serialized integrity,
     * writes a timestamped safety backup of the current database, and atomically replaces the
     * active data file without overwriting {@code .bak}.
     */
    public Database restoreBackup(Path backupFile) throws IOException {
        guard.requireRole(UserRole.ADMIN);
        Path validatedPath = validateRestoreCandidatePath(backupFile);

        Database verifiedRestored;
        try {
            verifiedRestored = storage.loadVerified(validatedPath);
        } catch (IOException ex) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Rejected invalid backup " + validatedPath.getFileName() + ": " + ex.getMessage(), false);
            throw new ValidationException("Backup file failed integrity check and was not restored: "
                    + ex.getMessage());
        }

        Path backupDir = getBackupDirectory();
        Files.createDirectories(backupDir);
        Path safetyBackup = backupDir.resolve("safety_pre_restore_" + STAMP_FORMAT.format(LocalDateTime.now(clock)) + ".dat");
        storage.writeToTargetAtomically(safetyBackup, db);
        storage.loadVerified(safetyBackup);

        auditService.record("BACKUP_RESTORE", "Backup", 0,
                "Restored from " + validatedPath.getFileName() + " (safety copy: " + safetyBackup.getFileName() + ")",
                true);
        // Also record restoration entry inside the restored DB audit log.
        new AuditService(verifiedRestored, clock, null).record(
                "BACKUP_RESTORE", "Backup", 0,
                "Database restored from " + validatedPath.getFileName()
                        + " (pre-restore safety copy: " + safetyBackup.getFileName() + ")",
                true);

        storage.writeToTargetAtomically(storage.getFile(), verifiedRestored);
        return verifiedRestored;
    }

    private Path validateRestoreCandidatePath(Path backupFile) {
        if (backupFile == null) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0, "Missing backup path", false);
            throw new ValidationException("Selected backup file is required.");
        }
        Path backupDir = getBackupDirectory().toAbsolutePath().normalize();
        if (!Files.exists(backupFile, LinkOption.NOFOLLOW_LINKS)) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Backup path does not exist: " + backupFile.getFileName(), false);
            throw new ValidationException("Selected backup file does not exist.");
        }
        if (Files.isSymbolicLink(backupFile)) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Rejected symbolic link backup candidate: " + backupFile.getFileName(), false);
            throw new ValidationException("Symbolic links are not permitted as backup restore sources.");
        }
        if (Files.isDirectory(backupFile, LinkOption.NOFOLLOW_LINKS)
                || !Files.isRegularFile(backupFile, LinkOption.NOFOLLOW_LINKS)) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Rejected non-regular backup candidate: " + backupFile.getFileName(), false);
            throw new ValidationException("Backup restore source must be a regular file.");
        }
        String fileName = backupFile.getFileName() != null ? backupFile.getFileName().toString() : "";
        if (!fileName.toLowerCase().endsWith(".dat")) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Rejected non-.dat backup extension: " + fileName, false);
            throw new ValidationException("Backup restore file must have a .dat extension.");
        }
        try {
            Files.createDirectories(backupDir);
            Path realBackupDir = backupDir.toRealPath();
            Path normalizedCandidate = backupFile.toAbsolutePath().normalize();
            Path realCandidate = backupFile.toRealPath();
            if (!normalizedCandidate.startsWith(backupDir) || !realCandidate.startsWith(realBackupDir)) {
                auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                        "Blocked backup restore path outside backup directory: " + fileName, false);
                throw new ValidationException(
                        "Backup restore is restricted to verified files inside the backup directory.");
            }
            return realCandidate;
        } catch (IOException ex) {
            auditService.record("BACKUP_RESTORE_FAILED", "Backup", 0,
                    "Failed to resolve backup real path: " + ex.getMessage(), false);
            throw new ValidationException("Unable to validate backup file path: " + ex.getMessage());
        }
    }

    public SystemHealthReport checkSystemHealth() {
        guard.requireRole(UserRole.ADMIN);
        Path dataFile = storage.getFile();
        Path origBak = storage.getBackupFile();
        boolean dataExists = Files.exists(dataFile);
        boolean bakExists = Files.exists(origBak);
        long dataSize = 0L;
        boolean integrityOk = false;
        StringBuilder warnings = new StringBuilder();

        if (dataExists) {
            try {
                dataSize = Files.size(dataFile);
                storage.loadVerified(dataFile);
                integrityOk = true;
            } catch (IOException ex) {
                warnings.append("Data file integrity check failed: ").append(ex.getMessage()).append(" ");
            }
        } else {
            warnings.append("Active data file has not been written yet. ");
        }
        if (!bakExists) {
            warnings.append("Primary .bak file is not present yet. ");
        }

        List<BackupInfo> backups = listBackups();
        LocalDateTime latestBackup = lastBackupTimestamp;
        if (latestBackup == null && !backups.isEmpty()) {
            latestBackup = backups.stream()
                    .filter(BackupInfo::validIntegrity)
                    .map(BackupInfo::modifiedAt)
                    .findFirst()
                    .orElse(null);
        }

        boolean healthy = dataExists && integrityOk && db != null && !db.isEmpty();
        return new SystemHealthReport(
                "1.0.0",
                System.getProperty("java.version"),
                System.getProperty("os.name"),
                dataFile.toString(),
                dataExists,
                integrityOk,
                dataSize,
                origBak.toString(),
                bakExists,
                backups.size(),
                latestBackup,
                db.getStatistics(),
                healthy,
                warnings.toString().trim()
        );
    }
}
