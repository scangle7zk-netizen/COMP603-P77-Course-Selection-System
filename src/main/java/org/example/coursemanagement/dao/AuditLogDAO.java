package org.example.coursemanagement.dao;

import java.util.List;
import org.example.coursemanagement.model.AuditEntry;

/**
 * Data Access Object interface for persistent audit log entries.
 */
public interface AuditLogDAO {
    void insert(AuditEntry entry);

    List<AuditEntry> findRecent(int limit);

    List<AuditEntry> search(String keyword, int limit);
}
