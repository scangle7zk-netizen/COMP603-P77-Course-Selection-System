package org.example.coursemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DAOFactory;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.model.TimetableEntry;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.ServiceResult;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * JUnit 4 tests for timetable arrangement validation, conflict detection, and CRUD persistence.
 */
public class TimetableServiceTest {
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    private DatabaseManager dbManager;
    private CourseManagementController controller;

    @Before
    public void setUp() throws Exception {
        File dbDir = new File(tempFolder.newFolder("derby-tt-test"), "test_db");
        dbManager = DatabaseManager.getInstance();
        dbManager.configureForTesting(dbDir.toPath());
        dbManager.initialize();
        controller = new CourseManagementController(new DAOFactory(dbManager));
        assertTrue(controller.login(UserRole.TEACHER, "T001", "teacher123").isSuccess());
    }

    @After
    public void tearDown() {
        dbManager.shutdownSafely();
    }

    @Test
    public void rejectsRoomConflictOnBoundaryOverlap() {
        // COMP603 is pre-scheduled in TT-2026-S1 on Monday (1) P1-P2 in room WZ-301
        // Boundary: P2-P3 in WZ-301 touches P2 -> must be rejected as room conflict
        ServiceResult<TimetableEntry> overlap = controller.addArrangement(
                "TT-2026-S1", "COMP610", 1, 2, 3, "WZ-301");
        assertFalse(overlap.isSuccess());
        assertTrue(overlap.getMessage().contains("Room conflict"));

        // Adjacent non-overlapping slot P3-P4 in WZ-301 must succeed
        ServiceResult<TimetableEntry> adjacent = controller.addArrangement(
                "TT-2026-S1", "COMP610", 1, 3, 4, "WZ-301");
        assertTrue(adjacent.isSuccess());
    }

    @Test
    public void rejectsInvalidWeekdayAndPeriodRange() {
        ServiceResult<TimetableEntry> badDay = controller.addArrangement(
                "TT-2026-S1", "COMP610", 8, 1, 2, "WZ-100");
        assertFalse(badDay.isSuccess());

        ServiceResult<TimetableEntry> reversedPeriods = controller.addArrangement(
                "TT-2026-S1", "COMP610", 2, 5, 3, "WZ-100");
        assertFalse(reversedPeriods.isSuccess());
    }

    @Test
    public void rejectsAddingOverlappingSlotForSharedStudentsInDifferentRooms() {
        enrollDemoStudentInComp610();

        var conflict = controller.addArrangement("TT-2026-S1", "COMP610", 1, 2, 3, "WZ-100");
        assertFalse(conflict.isSuccess());
        assertTrue(conflict.getMessage().contains("Student timetable conflict"));
        assertEquals(5, controller.getTimetableEntries("TT-2026-S1").size());

        var otherTimetable = controller.addArrangement("TT-2026-S2", "COMP610", 1, 2, 3, "WZ-100");
        assertTrue(otherTimetable.getMessage(), otherTimetable.isSuccess());
        var noSharedStudents = controller.addArrangement("TT-2026-S1", "COMP604", 1, 2, 3, "WZ-100");
        assertTrue(noSharedStudents.getMessage(), noSharedStudents.isSuccess());
    }

    @Test
    public void rejectsMovingSlotIntoConflictAndKeepsTheOriginalSlot() {
        enrollDemoStudentInComp610();
        TimetableEntry original = controller.getTimetableEntries("TT-2026-S1").stream()
                .filter(entry -> entry.getCourseCode().equals("COMP610"))
                .findFirst().orElseThrow();

        var conflict = controller.updateArrangement(original.getEntryId(), "COMP610", 1, 1, 2, "WZ-100");
        assertFalse(conflict.isSuccess());
        assertTrue(conflict.getMessage().contains("Student timetable conflict"));

        TimetableEntry persisted = controller.getTimetableEntries("TT-2026-S1").stream()
                .filter(entry -> entry.getEntryId() == original.getEntryId())
                .findFirst().orElseThrow();
        assertEquals(original.getWeekday(), persisted.getWeekday());
        assertEquals(original.getPeriodRange(), persisted.getPeriodRange());
        assertEquals(original.getLocation(), persisted.getLocation());
    }

    @Test
    public void updatesAndDeletesTimetableEntry() {
        ServiceResult<TimetableEntry> created = controller.addArrangement(
                "TT-2026-S2", "COMP603", 2, 1, 2, "LAB-101");
        assertTrue(created.isSuccess());
        int entryId = created.getData().getEntryId();

        ServiceResult<TimetableEntry> updated = controller.updateArrangement(
                entryId, "COMP603", 2, 3, 4, "LAB-202");
        assertTrue(updated.isSuccess());
        assertEquals("LAB-202", updated.getData().getLocation());
        assertEquals("P3-P4", updated.getData().getPeriodRange());

        ServiceResult<Void> deleted = controller.deleteArrangement(entryId);
        assertTrue(deleted.isSuccess());
        assertTrue(controller.getTimetableEntries("TT-2026-S2").isEmpty());
    }

    private void enrollDemoStudentInComp610() {
        controller.logout();
        assertTrue(controller.login(UserRole.STUDENT, "S001", "student123").isSuccess());
        var enrolled = controller.enrollInCourse("COMP610");
        assertTrue(enrolled.getMessage(), enrolled.isSuccess());
        controller.logout();
        assertTrue(controller.login(UserRole.TEACHER, "T001", "teacher123").isSuccess());
    }
}
