package org.example.coursemanagement.model;

import java.time.LocalDateTime;

/**
 * Persistent audit trail record stored in AUDIT_LOGS.
 */
public class AuditEntry {
    private final int logId;
    private final LocalDateTime loggedAt;
    private final String operation;
    private final String actorRole;
    private final String actorId;
    private final String target;
    private final String result;
    private final String details;

    public AuditEntry(int logId, LocalDateTime loggedAt, String operation, String actorRole,
                      String actorId, String target, String result, String details) {
        this.logId = logId;
        this.loggedAt = loggedAt;
        this.operation = operation;
        this.actorRole = actorRole;
        this.actorId = actorId;
        this.target = target;
        this.result = result;
        this.details = details == null ? "" : details;
    }

    public AuditEntry(String operation, String actorRole, String actorId,
                      String target, String result, String details) {
        this(0, LocalDateTime.now(), operation, actorRole, actorId, target, result, details);
    }

    public int getLogId() {
        return logId;
    }

    public LocalDateTime getLoggedAt() {
        return loggedAt;
    }

    public String getOperation() {
        return operation;
    }

    public String getActorRole() {
        return actorRole;
    }

    public String getActorId() {
        return actorId;
    }

    public String getTarget() {
        return target;
    }

    public String getResult() {
        return result;
    }

    public String getDetails() {
        return details;
    }
}
