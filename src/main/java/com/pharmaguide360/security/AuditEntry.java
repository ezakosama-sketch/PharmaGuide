package com.pharmaguide360.security;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Immutable administrative and security audit trail entry. Never stores passwords,
 * cryptographic salts/hashes, or payment credentials.
 */
public final class AuditEntry implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int auditId;
    private final int actorId;
    private final String actorEmail;
    private final String action;
    private final String entityType;
    private final int entityId;
    private final LocalDateTime timestamp;
    private final String details;
    private final boolean success;

    public AuditEntry(int auditId, int actorId, String actorEmail, String action,
                      String entityType, int entityId, LocalDateTime timestamp,
                      String details, boolean success) {
        this.auditId = auditId;
        this.actorId = actorId;
        this.actorEmail = actorEmail == null ? "SYSTEM" : actorEmail.trim();
        this.action = action == null ? "" : action.trim();
        this.entityType = entityType == null ? "" : entityType.trim();
        this.entityId = entityId;
        this.timestamp = timestamp;
        this.details = details == null ? "" : details.trim();
        this.success = success;
    }

    public int getAuditId() {
        return auditId;
    }

    public int getActorId() {
        return actorId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public String getAction() {
        return action;
    }

    public String getEntityType() {
        return entityType;
    }

    public int getEntityId() {
        return entityId;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getDetails() {
        return details;
    }

    public boolean isSuccess() {
        return success;
    }
}
