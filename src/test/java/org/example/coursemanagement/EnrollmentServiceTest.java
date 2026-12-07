package org.example.coursemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DAOFactory;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.ServiceResult;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * JUnit 4 tests for student course selection, capacity boundaries, credit limits, and schedule conflicts.
 */
public class EnrollmentServiceTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private DatabaseManager dbManager;
    private CourseManagementController controller;

    @Before
    public void setUp() throws Exception {
        File dbDir = new File(tempFolder.newFolder("derby-enroll-test"), "test_db");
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
    public void enrollsAndDropsCourseReleasingSeat() {
        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());

        ServiceResult<Void> enroll = controller.enrollInCourse("COMP610");
        assertTrue(enroll.isSuccess());
        assertEquals(1, controller.findCourse("COMP610").orElseThrow().getEnrolledCount());

        // Duplicate enrollment must be rejected
        ServiceResult<Void> duplicate = controller.enrollInCourse("COMP610");
        assertFalse(duplicate.isSuccess());
        assertTrue(duplicate.getMessage().contains("already enrolled"));

        // Drop course must release the seat
        ServiceResult<Void> drop = controller.dropCourse("COMP610");
        assertTrue(drop.isSuccess());
        assertEquals(0, controller.findCourse("COMP610").orElseThrow().getEnrolledCount());
    }

    @Test
    public void rejectsEnrollmentWhenCourseReachesExactCapacity() {
        // COMP507 has seeded capacity = 2
        assertTrue(controller.registerStudent("S003", "Third Student", "student123", 15).isSuccess());

        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());
        assertTrue(controller.enrollInCourse("COMP507").isSuccess());
        controller.logout();

        assertTrue(controller.login(UserRole.STUDENT, "S002", "student123").isSuccess());
        assertTrue(controller.enrollInCourse("COMP507").isSuccess());
        controller.logout();

        // 3rd student exceeds exact capacity boundary (2/2) -> must be rejected
        assertTrue(controller.login(UserRole.STUDENT, "S003", "student123").isSuccess());
        ServiceResult<Void> overflow = controller.enrollInCourse("COMP507");
        assertFalse(overflow.isSuccess());
        assertTrue(overflow.getMessage().contains("full"));
    }

    @Test
    public void rejectsEnrollmentExceedingStudentMaxCredits() {
        // Register student with strict 6-credit limit
        assertTrue(controller.registerStudent("S004", "Low Credit Student", "student123", 6).isSuccess());
        assertTrue(controller.login(UserRole.STUDENT, "S004", "student123").isSuccess());

        // COMP602 (3 credits) + COMP507 (3 credits) = 6 credits -> exact boundary succeeds
        assertTrue(controller.enrollInCourse("COMP602").isSuccess());
        assertTrue(controller.enrollInCourse("COMP507").isSuccess());
        assertEquals(6, controller.getMyTotalCredits());

        // Adding COMP603 (4 credits) would raise total to 10/6 -> rejected
        ServiceResult<Void> overLimit = controller.enrollInCourse("COMP603");
        assertFalse(overLimit.isSuccess());
        assertTrue(overLimit.getMessage().contains("Credit limit exceeded"));
    }

    @Test
    public void rejectsOverlappingSlotInSameTimetable() {
        // Teacher creates COMP688 and schedules it on Monday P1-P2 in TT-2026-S1 (same slot as COMP603)
        assertTrue(controller.login(UserRole.TEACHER, "T001", "teacher123").isSuccess());
        assertTrue(controller.createCourse("COMP688", "Parallel Systems", "Dr. Lee", 3, 20, "Desc").isSuccess());
        assertTrue(controller.addArrangement("TT-2026-S1", "COMP688", 1, 1, 2, "WT-999").isSuccess());
        controller.logout();

        // S001 is already enrolled in COMP603 (Mon P1-P2 in TT-2026-S1) -> must reject clash
        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());
        ServiceResult<Void> clash = controller.enrollInCourse("COMP688");
        assertFalse(clash.isSuccess());
        assertTrue(clash.getMessage().contains("Schedule conflict"));
    }

    @Test
    public void allowsSameSlotAcrossDifferentTimetables() {
        // Teacher creates COMP699 and schedules it on Monday P1-P2 in TT-2026-S2 (a different semester timetable)
        assertTrue(controller.login(UserRole.TEACHER, "T001", "teacher123").isSuccess());
        assertTrue(controller.createCourse("COMP699", "AI Engineering", "Dr. Ada", 3, 25, "Semester 2 course").isSuccess());
        assertTrue(controller.addArrangement("TT-2026-S2", "COMP699", 1, 1, 2, "WZ-301").isSuccess());
        controller.logout();

        // S001 is enrolled in COMP603 (Mon P1-P2 in TT-2026-S1); enrolling in TT-2026-S2 course must NOT falsely clash
        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());
        ServiceResult<Void> result = controller.enrollInCourse("COMP699");
        assertTrue("Courses in different timetables should not conflict: " + result.getMessage(), result.isSuccess());
    }
}
