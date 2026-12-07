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
    private boolean initialized;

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
        this.initialized = false;
    }

    /**
     * Restores the default embedded database path.
     */
    public synchronized void resetToDefaultPath() {
        shutdownSafely();
        this.dbPath = DEFAULT_DB_DIR;
        this.initialized = false;
    }

    public synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                String url = "jdbc:derby:" + dbPath + ";create=true";
                connection = DriverManager.getConnection(url);
            }
            if (!initialized) {
                initializeSchema(connection);
                seedDemoDataIfEmpty(connection);
                initialized = true;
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
        if (connection != null) {
            try {
                if (!connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException ignored) {
                // Ignore close error during shutdown
            } finally {
                connection = null;
            }
        }
        if (dbPath != null) {
            try {
                DriverManager.getConnection("jdbc:derby:" + dbPath + ";shutdown=true");
            } catch (SQLException ex) {
                // SQLState 08006 / XJ015 indicates normal Derby Embedded shutdown
                String state = ex.getSQLState();
                if (!"08006".equals(state) && !"XJ015".equals(state)) {
                    // Database may not have been booted yet; ignore cleanly
                }
            }
        }
        initialized = false;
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
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(null, null, tableName.toUpperCase(), new String[]{"TABLE"})) {
            if (!rs.next()) {
                try (Statement stmt = conn.createStatement()) {
                    stmt.executeUpdate(ddl);
                }
            }
        }
    }

    private void seedDemoDataIfEmpty(Connection conn) throws SQLException {
        if (countRows(conn, "USERS") == 0) {
            seedUser(conn, "T001", "TEACHER", "Dr. Alice Smith", "teacher123", "Computer Science");
            seedUser(conn, "S001", "STUDENT", "Sitao Shen", "student123", "15");
            seedUser(conn, "S002", "STUDENT", "Guanhong Chen", "student123", "15");
        }
        if (countRows(conn, "COURSES") == 0) {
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
        }
        if (countRows(conn, "TIMETABLES") == 0) {
            seedTimetable(conn, "TT-2026-S1", "2026 Semester 1 Core Schedule");
            seedTimetable(conn, "TT-2026-S2", "2026 Semester 2 Draft Schedule");

            seedEntry(conn, "TT-2026-S1", "COMP603", 1, 1, 2, "WZ-301");
            seedEntry(conn, "TT-2026-S1", "COMP610", 2, 3, 4, "WZ-204");
            seedEntry(conn, "TT-2026-S1", "COMP602", 3, 1, 2, "WT-105");
            seedEntry(conn, "TT-2026-S1", "COMP507", 4, 5, 6, "WZ-402");
            seedEntry(conn, "TT-2026-S1", "COMP604", 5, 3, 4, "WT-308");
        }
        if (countRows(conn, "SELECTIONS") == 0) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO SELECTIONS (STUDENT_ID, COURSE_CODE) VALUES (?, ?)")) {
                ps.setString(1, "S001");
                ps.setString(2, "COMP603");
                ps.executeUpdate();
            }
        }
        if (countRows(conn, "AUDIT_LOGS") == 0) {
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
    }

    private int countRows(Connection conn, String tableName) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM " + tableName)) {
            return rs.next() ? rs.getInt(1) : 0;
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
