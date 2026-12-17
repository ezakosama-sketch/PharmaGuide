package com.pharmaguide360.gui.controllers;

import com.pharmaguide360.exceptions.UnauthorizedException;
import com.pharmaguide360.exceptions.ValidationException;
import com.pharmaguide360.gui.AppContext;
import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.services.AdminAnalyticsService.AnalyticsSnapshot;
import com.pharmaguide360.services.BackupService.BackupInfo;
import com.pharmaguide360.services.BackupService.SystemHealthReport;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.Admin;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * Coordinates administrator governance operations (Analytics & Reports, Immutable Audit Trail,
 * Verified Backup/Restore, and System Health) strictly through session-aware services.
 */
public class AdminGovernanceController {
    private final AppContext context;

    public AdminGovernanceController(AppContext context) {
        this.context = context;
    }

    public Admin requireCurrentAdmin() {
        User current = context.getSessionContext().getCurrentUser();
        if (!(current instanceof Admin admin) || current.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Administrator role required.");
        }
        return admin;
    }

    public AnalyticsSnapshot loadAnalytics(LocalDate fromDate, LocalDate toDate) {
        requireCurrentAdmin();
        return context.getAdminAnalyticsService().computeSnapshot(fromDate, toDate);
    }

    public List<AuditEntry> searchAuditTrail(String keyword, LocalDate fromDate, LocalDate toDate) {
        requireCurrentAdmin();
        return context.getAuditService().searchAuditEntries(keyword, fromDate, toDate);
    }

    public SystemHealthReport loadSystemHealth() {
        requireCurrentAdmin();
        return context.getBackupService().checkSystemHealth();
    }

    public List<BackupInfo> listBackups() {
        requireCurrentAdmin();
        return context.getBackupService().listBackups();
    }

    public BackupInfo createBackup() {
        requireCurrentAdmin();
        try {
            return context.getBackupService().createBackup();
        } catch (IOException ex) {
            throw new ValidationException("Backup failed: " + ex.getMessage());
        }
    }

    public void restoreBackup(Path backupFile) {
        requireCurrentAdmin();
        try {
            Database restored = context.getBackupService().restoreBackup(backupFile);
            context.applyRestoredDatabase(restored);
        } catch (IOException ex) {
            throw new ValidationException("Restore failed: " + ex.getMessage());
        }
    }
}
