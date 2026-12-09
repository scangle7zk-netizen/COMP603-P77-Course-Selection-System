package org.example.coursemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.CourseDAO;
import org.example.coursemanagement.dao.DAOFactory;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.dao.SelectionDAO;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.Course;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * JUnit 4 tests verifying Apache Derby Embedded persistence and DAO read/write operations.
 */
public class DatabaseAndDaoTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private File dbDir;
    private DatabaseManager dbManager;
    private DAOFactory daoFactory;

    @Before
    public void setUp() throws Exception {
        dbDir = new File(tempFolder.newFolder("derby-dao-test"), "test_db");
        dbManager = DatabaseManager.getInstance();
        dbManager.configureForTesting(dbDir.toPath());
        dbManager.initialize();
        daoFactory = new DAOFactory(dbManager);
    }

    @After
    public void tearDown() {
        dbManager.shutdownSafely();
    }

    @Test
    public void persistsCreatedCourseAcrossDatabaseRestart() {
        CourseDAO courseDAO = daoFactory.createCourseDAO();
        Course newCourse = new Course("COMP712", "Software Architecture", "Dr. Grace Hopper",
                4, 40, "Layered architecture and design patterns.");
        courseDAO.insert(newCourse);

        // Shut down Derby Embedded completely and reopen the same directory
        dbManager.shutdownSafely();
        dbManager.configureForTesting(dbDir.toPath());
        dbManager.initialize();

        Optional<Course> reloaded = daoFactory.createCourseDAO().findByCode("COMP712");
        assertTrue("Inserted course should persist after Derby restart", reloaded.isPresent());
        assertEquals("Software Architecture", reloaded.get().getCourseName());
        assertEquals("Dr. Grace Hopper", reloaded.get().getTeacherName());
        assertEquals(4, reloaded.get().getCredits());
        assertEquals(40, reloaded.get().getCapacity());
    }

    @Test
    public void keepsEnrollmentEmptyAfterDroppingTheLastSelectionAndRestarting() {
        SelectionDAO selections = daoFactory.createSelectionDAO();
        assertEquals(1, selections.findByStudentId("S001").size());
        assertTrue(selections.delete("S001", "COMP603"));
        assertTrue(selections.findByStudentId("S001").isEmpty());

        dbManager.shutdownSafely();
        dbManager.initialize();

        assertTrue("Reopening Derby must preserve an empty enrollment list",
                selections.findByStudentId("S001").isEmpty());
        assertTrue("Reopening Derby must preserve the course itself",
                daoFactory.createCourseDAO().findByCode("COMP603").isPresent());
    }

    @Test
    public void updatesAndDeletesCourseInDerby() {
        CourseDAO courseDAO = daoFactory.createCourseDAO();
        courseDAO.insert(new Course("COMP701", "Cloud Basics", "Dr. Alan", 3, 25, "Intro"));

        Course modified = new Course("COMP701", "Cloud Engineering", "Dr. Alan Turing", 4, 35, "Updated");
        courseDAO.update(modified);

        Course fetched = courseDAO.findByCode("COMP701").orElseThrow();
        assertEquals("Cloud Engineering", fetched.getCourseName());
        assertEquals(35, fetched.getCapacity());

        assertTrue(courseDAO.delete("COMP701"));
        assertFalse(courseDAO.findByCode("COMP701").isPresent());
    }

    @Test
    public void recordsAndSearchesAuditLogsInDerby() {
        AuditLogDAO auditDAO = daoFactory.createAuditLogDAO();
        auditDAO.insert(new AuditEntry("CREATE_COURSE", "TEACHER", "T001", "COMP777", "SUCCESS", "Created test course"));

        List<AuditEntry> matches = auditDAO.search("COMP777", 20);
        assertEquals(1, matches.size());
        assertEquals("CREATE_COURSE", matches.get(0).getOperation());
        assertEquals("T001", matches.get(0).getActorId());
    }

    @Test
    public void aggregatesCourseEnrollmentCountAccurately() {
        CourseDAO courseDAO = daoFactory.createCourseDAO();
        SelectionDAO selectionDAO = daoFactory.createSelectionDAO();

        int initial = courseDAO.findByCode("COMP610").orElseThrow().getEnrolledCount();
        assertEquals(0, initial);

        selectionDAO.insert("S001", "COMP610");
        selectionDAO.insert("S002", "COMP610");
        assertEquals(2, courseDAO.findByCode("COMP610").orElseThrow().getEnrolledCount());

        assertTrue(selectionDAO.delete("S001", "COMP610"));
        assertEquals(1, courseDAO.findByCode("COMP610").orElseThrow().getEnrolledCount());
    }
}
