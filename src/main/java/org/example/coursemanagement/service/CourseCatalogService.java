package org.example.coursemanagement.service;

import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.CourseDAO;
import org.example.coursemanagement.dao.SelectionDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.Course;

/**
 * Business service for course catalogue management (CRUD with role authorization and integrity checks).
 */
public class CourseCatalogService {
    private final CourseDAO courseDAO;
    private final SelectionDAO selectionDAO;
    private final AuditLogDAO auditLogDAO;
    private final DataChangePublisher publisher;

    public CourseCatalogService(CourseDAO courseDAO, SelectionDAO selectionDAO,
                                AuditLogDAO auditLogDAO, DataChangePublisher publisher) {
        this.courseDAO = courseDAO;
        this.selectionDAO = selectionDAO;
        this.auditLogDAO = auditLogDAO;
        this.publisher = publisher;
    }

    public List<Course> listAllCourses() {
        return courseDAO.findAll();
    }

    public List<Course> searchCourses(String keyword) {
        return courseDAO.search(keyword);
    }

    public Optional<Course> findByCode(String courseCode) {
        return courseDAO.findByCode(courseCode);
    }

    public ServiceResult<Course> createCourse(AbstractUser actor, String code, String name,
                                              String teacherName, int credits, int capacity, String description) {
        if (actor == null || !actor.canManageCourses()) {
            logDenied(actor, "CREATE_COURSE", code, "Only teachers can create courses.");
            return ServiceResult.fail("Access denied: only teachers can create courses.");
        }
        String cleanCode = code == null ? "" : code.trim().toUpperCase();
        if (cleanCode.isEmpty() || !cleanCode.matches("[A-Z0-9_-]{2,20}")) {
            return ServiceResult.fail("Course code must be 2-20 alphanumeric characters (e.g., COMP603).");
        }
        if (name == null || name.isBlank()) {
            return ServiceResult.fail("Course name cannot be empty.");
        }
        if (teacherName == null || teacherName.isBlank()) {
            return ServiceResult.fail("Teacher name cannot be empty.");
        }
        if (credits < 1 || credits > 12) {
            return ServiceResult.fail("Credits must be between 1 and 12.");
        }
        if (capacity < 1 || capacity > 500) {
            return ServiceResult.fail("Capacity must be between 1 and 500.");
        }
        if (courseDAO.findByCode(cleanCode).isPresent()) {
            return ServiceResult.fail("Course code '" + cleanCode + "' already exists.");
        }
        if (courseDAO.findByName(name.trim()).isPresent()) {
            return ServiceResult.fail("A course named '" + name.trim() + "' already exists.");
        }

        Course course = new Course(cleanCode, name.trim(), teacherName.trim(), credits, capacity, description);
        courseDAO.insert(course);
        auditLogDAO.insert(new AuditEntry("CREATE_COURSE", actor.getRole().name(), actor.getId(),
                cleanCode, "SUCCESS", "Created course " + course.getCourseName() + " (cap=" + capacity + ")."));
        publisher.notifyListeners(DataChangeType.COURSE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Course '" + cleanCode + "' created successfully.", course);
    }

    public ServiceResult<Course> updateCourse(AbstractUser actor, String code, String name,
                                              String teacherName, int credits, int capacity, String description) {
        if (actor == null || !actor.canManageCourses()) {
            logDenied(actor, "UPDATE_COURSE", code, "Only teachers can edit courses.");
            return ServiceResult.fail("Access denied: only teachers can edit courses.");
        }
        Optional<Course> existingOpt = courseDAO.findByCode(code);
        if (existingOpt.isEmpty()) {
            return ServiceResult.fail("Course '" + code + "' does not exist.");
        }
        Course existing = existingOpt.get();
        if (name == null || name.isBlank() || teacherName == null || teacherName.isBlank()) {
            return ServiceResult.fail("Course name and teacher name cannot be empty.");
        }
        if (credits < 1 || credits > 12) {
            return ServiceResult.fail("Credits must be between 1 and 12.");
        }
        if (capacity < 1 || capacity > 500) {
            return ServiceResult.fail("Capacity must be between 1 and 500.");
        }
        int enrolled = selectionDAO.countByCourseCode(existing.getCourseCode());
        if (capacity < enrolled) {
            return ServiceResult.fail("Capacity (" + capacity + ") cannot be lower than current enrolled students ("
                    + enrolled + ").");
        }
        Optional<Course> sameName = courseDAO.findByName(name.trim());
        if (sameName.isPresent() && !sameName.get().getCourseCode().equals(existing.getCourseCode())) {
            return ServiceResult.fail("Another course already uses the name '" + name.trim() + "'.");
        }

        Course updated = new Course(existing.getCourseCode(), name.trim(), teacherName.trim(),
                credits, capacity, description, enrolled);
        courseDAO.update(updated);
        auditLogDAO.insert(new AuditEntry("UPDATE_COURSE", actor.getRole().name(), actor.getId(),
                updated.getCourseCode(), "SUCCESS", "Updated course details (cap=" + capacity + ")."));
        publisher.notifyListeners(DataChangeType.COURSE_CHANGED);
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Course '" + updated.getCourseCode() + "' updated successfully.", updated);
    }

    public ServiceResult<Void> deleteCourse(AbstractUser actor, String code) {
        if (actor == null || !actor.canManageCourses()) {
            logDenied(actor, "DELETE_COURSE", code, "Only teachers can delete courses.");
            return ServiceResult.fail("Access denied: only teachers can delete courses.");
        }
        Optional<Course> existingOpt = courseDAO.findByCode(code);
        if (existingOpt.isEmpty()) {
            return ServiceResult.fail("Course '" + code + "' does not exist.");
        }
        String cleanCode = existingOpt.get().getCourseCode();
        int enrolled = selectionDAO.countByCourseCode(cleanCode);
        if (enrolled > 0) {
            auditLogDAO.insert(new AuditEntry("DELETE_COURSE", actor.getRole().name(), actor.getId(),
                    cleanCode, "REJECTED", "Cannot delete course with " + enrolled + " enrolled student(s)."));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail("Cannot delete '" + cleanCode + "': " + enrolled
                    + " student(s) are currently enrolled.");
        }
        courseDAO.delete(cleanCode);
        auditLogDAO.insert(new AuditEntry("DELETE_COURSE", actor.getRole().name(), actor.getId(),
                cleanCode, "SUCCESS", "Deleted course from catalogue."));
        publisher.notifyListeners(DataChangeType.COURSE_CHANGED);
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Course '" + cleanCode + "' deleted successfully.");
    }

    private void logDenied(AbstractUser actor, String op, String target, String details) {
        String role = actor == null ? "UNAUTHENTICATED" : actor.getRole().name();
        String id = actor == null ? "NONE" : actor.getId();
        auditLogDAO.insert(new AuditEntry(op, role, id, target == null ? "UNSPECIFIED" : target, "DENIED", details));
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
    }
}
