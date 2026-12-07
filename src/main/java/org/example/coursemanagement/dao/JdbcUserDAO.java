package org.example.coursemanagement.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.TeacherUser;
import org.example.coursemanagement.model.UserRole;

/**
 * Apache Derby JDBC implementation of {@link UserDAO}.
 */
public class JdbcUserDAO extends BaseJdbcDAO implements UserDAO {
    public JdbcUserDAO(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    public Optional<AbstractUser> findByRoleAndId(UserRole role, String userId) {
        String sql = "SELECT USER_ID, ROLE, NAME, PASSWORD_SALT, PASSWORD_HASH, EXTRA_INFO "
                + "FROM USERS WHERE ROLE = ? AND USER_ID = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setString(2, userId.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapUser(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find user " + role + "/" + userId, ex);
        }
    }

    @Override
    public List<AbstractUser> findAll() {
        String sql = "SELECT USER_ID, ROLE, NAME, PASSWORD_SALT, PASSWORD_HASH, EXTRA_INFO "
                + "FROM USERS ORDER BY ROLE, USER_ID";
        List<AbstractUser> users = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(mapUser(rs));
            }
            return users;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to list users.", ex);
        }
    }

    @Override
    public void insert(AbstractUser user) {
        String sql = "INSERT INTO USERS (USER_ID, ROLE, NAME, PASSWORD_SALT, PASSWORD_HASH, EXTRA_INFO) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, user.getId());
            ps.setString(2, user.getRole().name());
            ps.setString(3, user.getName());
            ps.setString(4, user.getPasswordSalt());
            ps.setString(5, user.getPasswordHash());
            ps.setString(6, user.getExtraInfo());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to insert user " + user.getId(), ex);
        }
    }

    private AbstractUser mapUser(ResultSet rs) throws SQLException {
        String id = rs.getString("USER_ID");
        UserRole role = UserRole.fromString(rs.getString("ROLE"));
        String name = rs.getString("NAME");
        String salt = rs.getString("PASSWORD_SALT");
        String hash = rs.getString("PASSWORD_HASH");
        String extra = rs.getString("EXTRA_INFO");

        if (role == UserRole.STUDENT) {
            int maxCredits = StudentUser.DEFAULT_MAX_CREDITS;
            if (extra != null && !extra.isBlank()) {
                try {
                    maxCredits = Integer.parseInt(extra.trim());
                } catch (NumberFormatException ignored) {
                    maxCredits = StudentUser.DEFAULT_MAX_CREDITS;
                }
            }
            return new StudentUser(id, name, salt, hash, maxCredits);
        }
        return new TeacherUser(id, name, salt, hash, extra);
    }
}
