package org.example.coursemanagement.dao;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.example.coursemanagement.util.PasswordHasher;

/**
 * Singleton manager for the Apache Derby Embedded database.
 * Handles zero-configuration embedded startup, idempotent schema creation,
 * first-run demo data seeding, and graceful shutdown.
 */
public final class DatabaseManager {
    private static final String DEFAULT_DB_DIR = "data/course_management_db";
    private static volatile DatabaseManager instance;

    private String dbPath;
    private Connection connection;

    private DatabaseManager(String dbPath) {
        this.dbPath = dbPath;
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdownSafely));
    }

    public static DatabaseManager getInstance() {
        if (instance == null) {
            synchronized (DatabaseManager.class) {
                if (instance == null) {
                    instance = new DatabaseManager(DEFAULT_DB_DIR);
                }
            }
        }
        return instance;
    }

    /**
     * Reconfigures the singleton to use an isolated Derby Embedded directory (used by JUnit 4 tests).
     */
    public synchronized void configureForTesting(Path testDbDir) {
        shutdownSafely();
        this.dbPath = testDbDir.toAbsolutePath().toString().replace('\\', '/');
    }

    /**
     * Restores the default embedded database path.
     */
    public synchronized void resetToDefaultPath() {
        shutdownSafely();
        this.dbPath = DEFAULT_DB_DIR;
    }

    public synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                String url = "jdbc:derby:" + dbPath + ";create=true";
                connection = DriverManager.getConnection(url);
                try {
                    initializeDatabase(connection);
                } catch (SQLException | RuntimeException exception) {
                    shutdownSafely();
                    throw exception;
                }
            }
            return connection;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to connect to Apache Derby Embedded database at " + dbPath, ex);
        }
    }

    public synchronized void initialize() {
        getConnection();
    }

    public synchronized void shutdownSafely() {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException exception) {
            System.err.println("Could not close the Derby connection: " + exception.getMessage());
        } finally {
            connection = null;
        }
        try {
            DriverManager.getConnection("jdbc:derby:" + dbPath + ";shutdown=true");
        } catch (SQLException exception) {
            if (!"08006".equals(exception.getSQLState())) {
                System.err.println("Could not shut down the Derby database: " + exception.getMessage());
            }
        }
    }

    /** Stops the engine and its background services when the desktop application exits. */
    public synchronized void shutdownEngine() {
        shutdownSafely();
        try {
            DriverManager.getConnection("jdbc:derby:;shutdown=true;deregister=false");
        } catch (SQLException exception) {
            // Derby reports a successful system shutdown through SQL state XJ015.
            if (!"XJ015".equals(exception.getSQLState())) {
                System.err.println("Could not shut down the Derby engine: " + exception.getMessage());
            }
        }
    }

    private void initializeDatabase(Connection conn) throws SQLException {
        conn.setAutoCommit(false);
        try {
            // An existing USERS table identifies a database even when its business tables are empty.
            boolean firstRun = !tableExists(conn, "USERS");
            initializeSchema(conn);
            if (firstRun) {
                seedDemoData(conn);
            }
            conn.commit();
        } catch (SQLException | RuntimeException exception) {
            try {
                conn.rollback();
            } catch (SQLException rollbackFailure) {
                exception.addSuppressed(rollbackFailure);
            }
            throw exception;
        }
        conn.setAutoCommit(true);
    }

    private void initializeSchema(Connection conn) throws SQLException {
        createTableIfMissing(conn, "USERS",
                "CREATE TABLE USERS ("
                        + "USER_ID VARCHAR(50) NOT NULL, "
                        + "ROLE VARCHAR(20) NOT NULL, "
                        + "NAME VARCHAR(100) NOT NULL, "
                        + "PASSWORD_SALT VARCHAR(100) NOT NULL, "
                        + "PASSWORD_HASH VARCHAR(100) NOT NULL, "
                        + "EXTRA_INFO VARCHAR(100), "
                        + "PRIMARY KEY (ROLE, USER_ID)"
                        + ")");

        createTableIfMissing(conn, "COURSES",
                "CREATE TABLE COURSES ("
                        + "COURSE_CODE VARCHAR(30) NOT NULL PRIMARY KEY, "
                        + "COURSE_NAME VARCHAR(120) NOT NULL UNIQUE, "
                        + "TEACHER_NAME VARCHAR(100) NOT NULL, "
                        + "CREDITS INT NOT NULL, "
                        + "CAPACITY INT NOT NULL, "
                        + "DESCRIPTION VARCHAR(500)"
                        + ")");

        createTableIfMissing(conn, "TIMETABLES",
                "CREATE TABLE TIMETABLES ("
                        + "TIMETABLE_ID VARCHAR(50) NOT NULL PRIMARY KEY, "
                        + "TITLE VARCHAR(120) NOT NULL"
                        + ")");

        createTableIfMissing(conn, "TIMETABLE_ENTRIES",
                "CREATE TABLE TIMETABLE_ENTRIES ("
                        + "ENTRY_ID INT GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1) PRIMARY KEY, "
                        + "TIMETABLE_ID VARCHAR(50) NOT NULL REFERENCES TIMETABLES(TIMETABLE_ID) ON DELETE CASCADE, "
                        + "COURSE_CODE VARCHAR(30) NOT NULL REFERENCES COURSES(COURSE_CODE) ON DELETE CASCADE, "
                        + "WEEKDAY INT NOT NULL, "
                        + "START_PERIOD INT NOT NULL, "
                        + "END_PERIOD INT NOT NULL, "
                        + "LOCATION VARCHAR(100) NOT NULL"
                        + ")");

        createTableIfMissing(conn, "SELECTIONS",
                "CREATE TABLE SELECTIONS ("
                        + "SELECTION_ID INT GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1) PRIMARY KEY, "
                        + "STUDENT_ID VARCHAR(50) NOT NULL, "
                        + "COURSE_CODE VARCHAR(30) NOT NULL REFERENCES COURSES(COURSE_CODE) ON DELETE CASCADE, "
                        + "SELECTED_AT TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "UNIQUE (STUDENT_ID, COURSE_CODE)"
                        + ")");

        createTableIfMissing(conn, "AUDIT_LOGS",
                "CREATE TABLE AUDIT_LOGS ("
                        + "LOG_ID INT GENERATED ALWAYS AS IDENTITY (START WITH 1, INCREMENT BY 1) PRIMARY KEY, "
                        + "LOGGED_AT TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "OPERATION VARCHAR(60) NOT NULL, "
                        + "ACTOR_ROLE VARCHAR(20) NOT NULL, "
                        + "ACTOR_ID VARCHAR(50) NOT NULL, "
                        + "TARGET VARCHAR(120) NOT NULL, "
                        + "RESULT VARCHAR(40) NOT NULL, "
                        + "DETAILS VARCHAR(500)"
                        + ")");
    }

    private void createTableIfMissing(Connection conn, String tableName, String ddl) throws SQLException {
        if (!tableExists(conn, tableName)) {
            try (Statement stmt = conn.createStatement()) {
                stmt.executeUpdate(ddl);
            }
        }
    }

    private boolean tableExists(Connection conn, String tableName) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, conn.getSchema(), tableName, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private void seedDemoData(Connection conn) throws SQLException {
        seedUser(conn, "T001", "TEACHER", "Dr. Alice Smith", "teacher123", "Computer Science");
        seedUser(conn, "S001", "STUDENT", "Sitao Shen", "student123", "15");
        seedUser(conn, "S002", "STUDENT", "Guanhong Chen", "student123", "15");

        seedCourse(conn, "COMP603", "Program Design & Construction", "Dr. Alice Smith", 4, 30,
                "OOP principles, software design patterns, GUI, Derby JDBC, and JUnit testing.");
        seedCourse(conn, "COMP610", "Data Structures & Algorithms", "Prof. Bob Lin", 4, 25,
                "Trees, graphs, hashing, sorting, and algorithmic complexity analysis.");
        seedCourse(conn, "COMP602", "Software Development Practice", "Dr. Carol Wang", 3, 20,
                "Agile engineering practices, Git collaboration, and team delivery.");
        seedCourse(conn, "COMP507", "Database System Design", "Dr. David Chen", 3, 2,
                "Relational modelling, SQL queries, normalization, and transactions (small demo cap).");
        seedCourse(conn, "COMP604", "Operating Systems", "Prof. Eva Patel", 4, 30,
                "Processes, threads, scheduling, concurrency, and memory management.");

        seedTimetable(conn, "TT-2026-S1", "2026 Semester 1 Core Schedule");
        seedTimetable(conn, "TT-2026-S2", "2026 Semester 2 Draft Schedule");

        seedEntry(conn, "TT-2026-S1", "COMP603", 1, 1, 2, "WZ-301");
        seedEntry(conn, "TT-2026-S1", "COMP610", 2, 3, 4, "WZ-204");
        seedEntry(conn, "TT-2026-S1", "COMP602", 3, 1, 2, "WT-105");
        seedEntry(conn, "TT-2026-S1", "COMP507", 4, 5, 6, "WZ-402");
        seedEntry(conn, "TT-2026-S1", "COMP604", 5, 3, 4, "WT-308");

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO SELECTIONS (STUDENT_ID, COURSE_CODE) VALUES (?, ?)")) {
            ps.setString(1, "S001");
            ps.setString(2, "COMP603");
            ps.executeUpdate();
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO AUDIT_LOGS (OPERATION, ACTOR_ROLE, ACTOR_ID, TARGET, RESULT, DETAILS) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, "SYSTEM_INIT");
            ps.setString(2, "SYSTEM");
            ps.setString(3, "DERBY_EMBEDDED");
            ps.setString(4, "SCHEMA_V2");
            ps.setString(5, "SUCCESS");
            ps.setString(6, "Initialized embedded Derby schema and seeded default demo records.");
            ps.executeUpdate();
        }
    }

    private void seedUser(Connection conn, String id, String role, String name,
                          String plainPassword, String extraInfo) throws SQLException {
        PasswordHasher.HashPair pair = PasswordHasher.hashPassword(plainPassword);
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO USERS (USER_ID, ROLE, NAME, PASSWORD_SALT, PASSWORD_HASH, EXTRA_INFO) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, id);
            ps.setString(2, role);
            ps.setString(3, name);
            ps.setString(4, pair.salt());
            ps.setString(5, pair.hash());
            ps.setString(6, extraInfo);
            ps.executeUpdate();
        }
    }

    private void seedCourse(Connection conn, String code, String name, String teacher,
                            int credits, int capacity, String description) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO COURSES (COURSE_CODE, COURSE_NAME, TEACHER_NAME, CREDITS, CAPACITY, DESCRIPTION) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, code);
            ps.setString(2, name);
            ps.setString(3, teacher);
            ps.setInt(4, credits);
            ps.setInt(5, capacity);
            ps.setString(6, description);
            ps.executeUpdate();
        }
    }

    private void seedTimetable(Connection conn, String id, String title) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO TIMETABLES (TIMETABLE_ID, TITLE) VALUES (?, ?)")) {
            ps.setString(1, id);
            ps.setString(2, title);
            ps.executeUpdate();
        }
    }

    private void seedEntry(Connection conn, String timetableId, String courseCode,
                           int weekday, int startPeriod, int endPeriod, String location) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO TIMETABLE_ENTRIES (TIMETABLE_ID, COURSE_CODE, WEEKDAY, START_PERIOD, END_PERIOD, LOCATION) "
                        + "VALUES (?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, timetableId);
            ps.setString(2, courseCode);
            ps.setInt(3, weekday);
            ps.setInt(4, startPeriod);
            ps.setInt(5, endPeriod);
            ps.setString(6, location);
            ps.executeUpdate();
        }
    }
}
