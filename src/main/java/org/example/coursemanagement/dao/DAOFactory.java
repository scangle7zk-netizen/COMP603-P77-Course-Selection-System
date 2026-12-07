package org.example.coursemanagement.dao;

import java.util.Objects;

/**
 * Factory pattern for constructing JDBC DAO implementations bound to a {@link DatabaseManager}.
 * Keeps services decoupled from concrete JDBC classes (Dependency Inversion Principle).
 */
public class DAOFactory {
    private final DatabaseManager dbManager;

    public DAOFactory(DatabaseManager dbManager) {
        this.dbManager = Objects.requireNonNull(dbManager, "dbManager");
    }

    public static DAOFactory defaultFactory() {
        return new DAOFactory(DatabaseManager.getInstance());
    }

    public UserDAO createUserDAO() {
        return new JdbcUserDAO(dbManager);
    }

    public CourseDAO createCourseDAO() {
        return new JdbcCourseDAO(dbManager);
    }

    public TimetableDAO createTimetableDAO() {
        return new JdbcTimetableDAO(dbManager);
    }

    public SelectionDAO createSelectionDAO() {
        return new JdbcSelectionDAO(dbManager);
    }

    public AuditLogDAO createAuditLogDAO() {
        return new JdbcAuditLogDAO(dbManager);
    }
}
