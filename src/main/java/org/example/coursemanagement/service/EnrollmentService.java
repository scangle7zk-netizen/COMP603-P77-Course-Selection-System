package org.example.coursemanagement.service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.CourseDAO;
import org.example.coursemanagement.dao.SelectionDAO;
import org.example.coursemanagement.dao.TimetableDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.CourseSelection;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.TimetableEntry;

/**
 * Business service for student course enrollment, dropping courses, credit limits, and schedule conflict checks.
 */
public class EnrollmentService {
    private final CourseDAO courseDAO;
    private final SelectionDAO selectionDAO;
    private final TimetableDAO timetableDAO;
    private final AuditLogDAO auditLogDAO;
    private final DataChangePublisher publisher;

    public EnrollmentService(CourseDAO courseDAO, SelectionDAO selectionDAO, TimetableDAO timetableDAO,
                             AuditLogDAO auditLogDAO, DataChangePublisher publisher) {
        this.courseDAO = courseDAO;
        this.selectionDAO = selectionDAO;
        this.timetableDAO = timetableDAO;
        this.auditLogDAO = auditLogDAO;
        this.publisher = publisher;
    }

    public List<CourseSelection> getMySelections(AbstractUser actor) {
        if (actor == null || !actor.canSelectCourses()) {
            return List.of();
        }
        return selectionDAO.findByStudentId(actor.getId());
    }

    public int getTotalCredits(String studentId) {
        return selectionDAO.findByStudentId(studentId).stream()
                .mapToInt(CourseSelection::getCredits)
                .sum();
    }

    public List<String> getCourseRoster(AbstractUser actor, String courseCode) {
        if (actor == null || !actor.canManageCourses() || courseCode == null || courseCode.isBlank()) {
            return List.of();
        }
        return selectionDAO.findStudentIdsByCourse(courseCode);
    }

    public ServiceResult<Void> enroll(AbstractUser actor, String courseCode) {
        if (actor == null || !actor.canSelectCourses()) {
            logDenied(actor, "ENROLL_COURSE", courseCode, "Only students can enroll in courses.");
            return ServiceResult.fail("Access denied: only students can enroll in courses.");
        }
        if (courseCode == null || courseCode.isBlank()) {
            return ServiceResult.fail("Please select a course first.");
        }
        Optional<Course> courseOpt = courseDAO.findByCode(courseCode);
        if (courseOpt.isEmpty()) {
            return ServiceResult.fail("Course '" + courseCode + "' was not found in the catalogue.");
        }
        Course course = courseOpt.get();
        String studentId = actor.getId();

        if (selectionDAO.exists(studentId, course.getCourseCode())) {
            auditLogDAO.insert(new AuditEntry("ENROLL_COURSE", actor.getRole().name(), studentId,
                    course.getCourseCode(), "REJECTED", "Already enrolled."));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail("You are already enrolled in " + course.getCourseCode() + ".");
        }

        if (course.isFull()) {
            auditLogDAO.insert(new AuditEntry("ENROLL_COURSE", actor.getRole().name(), studentId,
                    course.getCourseCode(), "REJECTED", "Course capacity reached (" + course.getCapacity() + ")."));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail("Course " + course.getCourseCode() + " is full ("
                    + course.getEnrolledCount() + "/" + course.getCapacity() + ").");
        }

        int maxCredits = (actor instanceof StudentUser student)
                ? student.getMaxCredits()
                : StudentUser.DEFAULT_MAX_CREDITS;
        int currentCredits = getTotalCredits(studentId);
        if (currentCredits + course.getCredits() > maxCredits) {
            auditLogDAO.insert(new AuditEntry("ENROLL_COURSE", actor.getRole().name(), studentId,
                    course.getCourseCode(), "REJECTED", "Exceeds max credit limit (" + maxCredits + ")."));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail("Credit limit exceeded: enrolling in " + course.getCourseCode()
                    + " (" + course.getCredits() + " credits) would raise your total to "
                    + (currentCredits + course.getCredits()) + "/" + maxCredits + ".");
        }

        String scheduleClash = detectPersonalScheduleConflict(studentId, course.getCourseCode());
        if (scheduleClash != null) {
            auditLogDAO.insert(new AuditEntry("ENROLL_COURSE", actor.getRole().name(), studentId,
                    course.getCourseCode(), "REJECTED", scheduleClash));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail(scheduleClash);
        }

        selectionDAO.insert(studentId, course.getCourseCode());
        auditLogDAO.insert(new AuditEntry("ENROLL_COURSE", actor.getRole().name(), studentId,
                course.getCourseCode(), "SUCCESS", "Enrolled in " + course.getCourseName() + "."));
        publisher.notifyListeners(DataChangeType.SELECTION_CHANGED);
        publisher.notifyListeners(DataChangeType.COURSE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Successfully enrolled in " + course.getCourseCode() + " - " + course.getCourseName() + ".");
    }

    public ServiceResult<Void> drop(AbstractUser actor, String courseCode) {
        if (actor == null || !actor.canSelectCourses()) {
            logDenied(actor, "DROP_COURSE", courseCode, "Only students can drop courses.");
            return ServiceResult.fail("Access denied: only students can drop courses.");
        }
        if (courseCode == null || courseCode.isBlank()) {
            return ServiceResult.fail("Please select an enrolled course to drop.");
        }
        String cleanCode = courseCode.trim().toUpperCase();
        boolean removed = selectionDAO.delete(actor.getId(), cleanCode);
        if (!removed) {
            return ServiceResult.fail("You are not currently enrolled in '" + cleanCode + "'.");
        }
        auditLogDAO.insert(new AuditEntry("DROP_COURSE", actor.getRole().name(), actor.getId(),
                cleanCode, "SUCCESS", "Dropped course " + cleanCode + "."));
        publisher.notifyListeners(DataChangeType.SELECTION_CHANGED);
        publisher.notifyListeners(DataChangeType.COURSE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Successfully dropped course " + cleanCode + ".");
    }

    private String detectPersonalScheduleConflict(String studentId, String candidateCourseCode) {
        List<TimetableEntry> candidateSlots = timetableDAO.findEntriesByCourses(List.of(candidateCourseCode));
        if (candidateSlots.isEmpty()) {
            return null;
        }
        List<String> enrolledCodes = selectionDAO.findByStudentId(studentId).stream()
                .map(CourseSelection::getCourseCode)
                .collect(Collectors.toList());
        List<TimetableEntry> mySlots = timetableDAO.findEntriesByCourses(enrolledCodes);

        for (TimetableEntry candidate : candidateSlots) {
            for (TimetableEntry existing : mySlots) {
                if (candidate.getTimetableId().equalsIgnoreCase(existing.getTimetableId())
                        && candidate.overlapsTime(existing)) {
                    return "Schedule conflict in " + candidate.getTimetableId() + ": " + candidateCourseCode
                            + " (" + candidate.getWeekdayName() + " " + candidate.getPeriodRange()
                            + ") overlaps with your enrolled course " + existing.getCourseCode()
                            + " (" + existing.getPeriodRange() + ").";
                }
            }
        }
        return null;
    }

    private void logDenied(AbstractUser actor, String op, String target, String details) {
        String role = actor == null ? "UNAUTHENTICATED" : actor.getRole().name();
        String id = actor == null ? "NONE" : actor.getId();
        auditLogDAO.insert(new AuditEntry(op, role, id, target == null ? "UNSPECIFIED" : target, "DENIED", details));
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
    }
}
