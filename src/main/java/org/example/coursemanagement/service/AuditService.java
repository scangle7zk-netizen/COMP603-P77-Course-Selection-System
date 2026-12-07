package org.example.coursemanagement.service;

import java.util.List;
import java.util.stream.Collectors;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;

/**
 * Business service for querying persisted audit logs with role-appropriate scoping.
 */
public class AuditService {
    private final AuditLogDAO auditLogDAO;

    public AuditService(AuditLogDAO auditLogDAO) {
        this.auditLogDAO = auditLogDAO;
    }

    public List<AuditEntry> getRecentLogs(AbstractUser actor, String keyword, int limit) {
        if (actor == null) {
            return List.of();
        }
        List<AuditEntry> logs = (keyword == null || keyword.isBlank())
                ? auditLogDAO.findRecent(limit)
                : auditLogDAO.search(keyword, limit);

        if (actor.canManageCourses()) {
            return logs;
        }
        return logs.stream()
                .filter(entry -> actor.getId().equals(entry.getActorId()))
                .collect(Collectors.toList());
    }
}
