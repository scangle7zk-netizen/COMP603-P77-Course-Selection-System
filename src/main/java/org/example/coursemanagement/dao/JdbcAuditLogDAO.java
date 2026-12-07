package org.example.coursemanagement.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.example.coursemanagement.model.AuditEntry;

/**
 * Apache Derby JDBC implementation of {@link AuditLogDAO}.
 */
public class JdbcAuditLogDAO extends BaseJdbcDAO implements AuditLogDAO {
    public JdbcAuditLogDAO(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    public void insert(AuditEntry entry) {
        String sql = "INSERT INTO AUDIT_LOGS (OPERATION, ACTOR_ROLE, ACTOR_ID, TARGET, RESULT, DETAILS) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, entry.getOperation());
            ps.setString(2, entry.getActorRole());
            ps.setString(3, entry.getActorId());
            ps.setString(4, entry.getTarget());
            ps.setString(5, entry.getResult());
            ps.setString(6, entry.getDetails());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to write audit log entry.", ex);
        }
    }

    @Override
    public List<AuditEntry> findRecent(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 500));
        String sql = "SELECT LOG_ID, LOGGED_AT, OPERATION, ACTOR_ROLE, ACTOR_ID, TARGET, RESULT, DETAILS "
                + "FROM AUDIT_LOGS ORDER BY LOG_ID DESC FETCH FIRST ? ROWS ONLY";
        List<AuditEntry> logs = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setInt(1, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(mapEntry(rs));
                }
            }
            return logs;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to read audit logs.", ex);
        }
    }

    @Override
    public List<AuditEntry> search(String keyword, int limit) {
        if (keyword == null || keyword.isBlank()) {
            return findRecent(limit);
        }
        int safeLimit = Math.max(1, Math.min(limit, 500));
        String pattern = "%" + keyword.trim().toLowerCase() + "%";
        String sql = "SELECT LOG_ID, LOGGED_AT, OPERATION, ACTOR_ROLE, ACTOR_ID, TARGET, RESULT, DETAILS "
                + "FROM AUDIT_LOGS "
                + "WHERE LOWER(OPERATION) LIKE ? OR LOWER(ACTOR_ID) LIKE ? OR LOWER(TARGET) LIKE ? OR LOWER(RESULT) LIKE ? "
                + "ORDER BY LOG_ID DESC FETCH FIRST ? ROWS ONLY";
        List<AuditEntry> logs = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            ps.setString(4, pattern);
            ps.setInt(5, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    logs.add(mapEntry(rs));
                }
            }
            return logs;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to search audit logs.", ex);
        }
    }

    private AuditEntry mapEntry(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("LOGGED_AT");
        LocalDateTime loggedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();
        return new AuditEntry(
                rs.getInt("LOG_ID"),
                loggedAt,
                rs.getString("OPERATION"),
                rs.getString("ACTOR_ROLE"),
                rs.getString("ACTOR_ID"),
                rs.getString("TARGET"),
                rs.getString("RESULT"),
                rs.getString("DETAILS")
        );
    }
}
