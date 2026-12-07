package org.example.coursemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DAOFactory;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.ServiceResult;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * JUnit 4 tests for authentication, registration, RBAC, and course catalogue rules.
 */
public class AuthAndCourseServiceTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private DatabaseManager dbManager;
    private CourseManagementController controller;

    @Before
    public void setUp() throws Exception {
        File dbDir = new File(tempFolder.newFolder("derby-auth-test"), "test_db");
        dbManager = DatabaseManager.getInstance();
        dbManager.configureForTesting(dbDir.toPath());
        dbManager.initialize();
        controller = new CourseManagementController(new DAOFactory(dbManager));
    }

    @After
    public void tearDown() {
        dbManager.shutdownSafely();
    }

    @Test
    public void registersAndAuthenticatesNewStudentAccount() {
        ServiceResult<StudentUser> reg = controller.registerStudent("S900", "Alex Mercer", "secret123", 12);
        assertTrue(reg.isSuccess());

        ServiceResult<AbstractUser> login = controller.login(UserRole.STUDENT, "S900", "secret123");
        assertTrue(login.isSuccess());
        assertNotNull(login.getData());
        assertEquals("S900", login.getData().getId());
        assertEquals(UserRole.STUDENT, login.getData().getRole());
    }

    @Test
    public void rejectsLoginWithWrongPassword() {
        ServiceResult<AbstractUser> login = controller.login(UserRole.TEACHER, "T001", "wrongPassword");
        assertFalse(login.isSuccess());
        assertFalse(controller.isLoggedIn());
    }

    @Test
    public void rejectsStudentAttemptingToCreateCourse() {
        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());

        ServiceResult<Course> res = controller.createCourse(
                "COMP999", "Unauthorized Course", "Sitao Shen", 3, 20, "Should fail");
        assertFalse("Student must not be permitted to create courses", res.isSuccess());
        assertTrue(res.getMessage().toLowerCase().contains("access denied"));
    }

    @Test
    public void rejectsReducingCapacityBelowEnrolledCount() {
        // S001 is pre-enrolled in COMP603; enroll S002 so enrolled count becomes 2
        assertTrue(controller.login(UserRole.STUDENT, "S002", "student123").isSuccess());
        assertTrue(controller.enrollInCourse("COMP603").isSuccess());
        controller.logout();

        assertTrue(controller.login(UserRole.TEACHER, "T001", "teacher123").isSuccess());

        // Boundary: capacity == 2 (equals current enrolled count) must succeed
        ServiceResult<Course> exactBoundary = controller.updateCourse(
                "COMP603", "Program Design & Construction", "Dr. Alice Smith", 4, 2, "Tight cap");
        assertTrue(exactBoundary.isSuccess());

        // Invalid boundary: capacity == 1 (below enrolled count 2) must fail
        ServiceResult<Course> belowEnrolled = controller.updateCourse(
                "COMP603", "Program Design & Construction", "Dr. Alice Smith", 4, 1, "Too small");
        assertFalse(belowEnrolled.isSuccess());
        assertTrue(belowEnrolled.getMessage().contains("cannot be lower"));
    }
}
