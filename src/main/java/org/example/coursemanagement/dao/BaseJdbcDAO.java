package org.example.coursemanagement.dao;

import java.sql.Connection;
import java.util.Objects;

/**
 * Abstract base class for JDBC DAOs backed by Apache Derby Embedded.
 */
public abstract class BaseJdbcDAO {
    protected final DatabaseManager dbManager;

    protected BaseJdbcDAO(DatabaseManager dbManager) {
        this.dbManager = Objects.requireNonNull(dbManager, "dbManager");
    }

    protected Connection connection() {
        return dbManager.getConnection();
    }
}
