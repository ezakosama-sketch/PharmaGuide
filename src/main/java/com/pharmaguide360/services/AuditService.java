package com.pharmaguide360.services;

import com.pharmaguide360.security.AuditEntry;
import com.pharmaguide360.security.AuthorizationGuard;
import com.pharmaguide360.security.SessionContext;
import com.pharmaguide360.storage.Database;
import com.pharmaguide360.users.User;
import com.pharmaguide360.users.UserRole;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Append-only audit trail service recording sensitive administrative and clinical operations
 * without exposing passwords, salts, hashes, or payment credentials.
 */
public class AuditService {
    private final Database db;
    private final Clock clock;
    private final AuthorizationGuard guard;
    private final SessionContext session;

    public AuditService(Database db) {
        this(db, Clock.systemDefaultZone(), null, AuthorizationGuard.unenforced(db));
    }

    public AuditService(Database db, SessionContext session) {
        this(db, Clock.systemDefaultZone(), session, AuthorizationGuard.enforced(db, session));
    }

    public AuditService(Database db, Clock clock, SessionContext session) {
        this(db, clock, session, session == null
                ? AuthorizationGuard.unenforced(db)
                : AuthorizationGuard.enforced(db, session));
    }

    private AuditService(Database db, Clock clock, SessionContext session, AuthorizationGuard guard) {
        this.db = db;
        this.clock = clock;
        this.session = session;
        this.guard = guard;
    }

    /** Records an immutable audit entry in the database without exposing sensitive secrets. */
    public AuditEntry record(String action, String entityType, int entityId,
                             String details, boolean success) {
        User actor = session != null ? session.getCurrentUser() : null;
        int actorId = actor != null ? actor.getId() : 0;
        String actorEmail = actor != null ? actor.getEmail() : "SYSTEM";
        AuditEntry entry = new AuditEntry(
                db.getIdGenerator().nextId("audit"),
                actorId,
                actorEmail,
                action,
                entityType,
                entityId,
                LocalDateTime.now(clock),
                details,
                success);
        db.appendAuditEntry(entry);
        return entry;
    }

    /** Returns all recorded audit entries newest-first (administrator only). */
    public List<AuditEntry> getAuditEntries() {
        guard.requireRole(UserRole.ADMIN);
        List<AuditEntry> copy = new ArrayList<>(db.getAuditTrail());
        copy.sort(Comparator.comparing(AuditEntry::getTimestamp).reversed()
                .thenComparing(Comparator.comparingInt(AuditEntry::getAuditId).reversed()));
        return Collections.unmodifiableList(copy);
    }

    /** Filters audit entries by keyword and optional date bounds (administrator only). */
    public List<AuditEntry> searchAuditEntries(String keyword, LocalDate fromDate, LocalDate toDate) {
        guard.requireRole(UserRole.ADMIN);
        String needle = keyword == null ? "" : keyword.trim().toLowerCase();
        List<AuditEntry> result = new ArrayList<>();
        for (AuditEntry entry : getAuditEntries()) {
            LocalDate entryDate = entry.getTimestamp() != null ? entry.getTimestamp().toLocalDate() : null;
            if (fromDate != null && (entryDate == null || entryDate.isBefore(fromDate))) {
                continue;
            }
            if (toDate != null && (entryDate == null || entryDate.isAfter(toDate))) {
                continue;
            }
            if (!needle.isEmpty()) {
                boolean matches = entry.getAction().toLowerCase().contains(needle)
                        || entry.getEntityType().toLowerCase().contains(needle)
                        || entry.getActorEmail().toLowerCase().contains(needle)
                        || entry.getDetails().toLowerCase().contains(needle)
                        || String.valueOf(entry.getEntityId()).equals(needle);
                if (!matches) {
                    continue;
                }
            }
            result.add(entry);
        }
        return Collections.unmodifiableList(result);
    }
}
