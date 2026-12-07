package org.example.coursemanagement.controller;

import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.CourseDAO;
import org.example.coursemanagement.dao.DAOFactory;
import org.example.coursemanagement.dao.SelectionDAO;
import org.example.coursemanagement.dao.TimetableDAO;
import org.example.coursemanagement.dao.UserDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.CourseSelection;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.TeacherUser;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.AuditService;
import org.example.coursemanagement.service.AuthService;
import org.example.coursemanagement.service.CourseCatalogService;
import org.example.coursemanagement.service.DataChangeListener;
import org.example.coursemanagement.service.DataChangePublisher;
import org.example.coursemanagement.service.EnrollmentService;
import org.example.coursemanagement.service.ServiceResult;
import org.example.coursemanagement.service.TimetableService;

/**
 * MVC Controller coordinating Swing views with the service layer and active session state.
 * Keeps GUI components completely free of SQL/JDBC and business rule logic.
 */
public class CourseManagementController {
    private final DataChangePublisher publisher;
    private final AuthService authService;
    private final CourseCatalogService courseService;
    private final TimetableService timetableService;
    private final EnrollmentService enrollmentService;
    private final AuditService auditService;

    private AbstractUser currentUser;

    public CourseManagementController(DAOFactory daoFactory) {
        this.publisher = new DataChangePublisher();
        UserDAO userDAO = daoFactory.createUserDAO();
        CourseDAO courseDAO = daoFactory.createCourseDAO();
        TimetableDAO timetableDAO = daoFactory.createTimetableDAO();
        SelectionDAO selectionDAO = daoFactory.createSelectionDAO();
        AuditLogDAO auditLogDAO = daoFactory.createAuditLogDAO();

        this.authService = new AuthService(userDAO, auditLogDAO, publisher);
        this.courseService = new CourseCatalogService(courseDAO, selectionDAO, auditLogDAO, publisher);
        this.timetableService = new TimetableService(timetableDAO, courseDAO, selectionDAO, auditLogDAO, publisher);
        this.enrollmentService = new EnrollmentService(courseDAO, selectionDAO, timetableDAO, auditLogDAO, publisher);
        this.auditService = new AuditService(auditLogDAO);
    }

    public static CourseManagementController createDefault() {
        return new CourseManagementController(DAOFactory.defaultFactory());
    }

    public void addDataChangeListener(DataChangeListener listener) {
        publisher.addListener(listener);
    }

    public void removeDataChangeListener(DataChangeListener listener) {
        publisher.removeListener(listener);
    }

    public AbstractUser getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public ServiceResult<AbstractUser> login(UserRole role, String userId, String password) {
        ServiceResult<AbstractUser> result = authService.login(role, userId, password);
        if (result.isSuccess()) {
            this.currentUser = result.getData();
        }
        return result;
    }

    public void logout() {
        if (currentUser != null) {
            authService.logout(currentUser);
            currentUser = null;
        }
    }

    public ServiceResult<StudentUser> registerStudent(String id, String name, String password, int maxCredits) {
        return authService.registerStudent(id, name, password, maxCredits);
    }

    public ServiceResult<TeacherUser> registerTeacher(String id, String name, String password, String department) {
        return authService.registerTeacher(id, name, password, department);
    }

    public List<Course> listAllCourses() {
        return courseService.listAllCourses();
    }

    public List<Course> searchCourses(String keyword) {
        return courseService.searchCourses(keyword);
    }

    public Optional<Course> findCourse(String courseCode) {
        return courseService.findByCode(courseCode);
    }

    public ServiceResult<Course> createCourse(String code, String name, String teacherName,
                                              int credits, int capacity, String description) {
        return courseService.createCourse(currentUser, code, name, teacherName, credits, capacity, description);
    }

    public ServiceResult<Course> updateCourse(String code, String name, String teacherName,
                                              int credits, int capacity, String description) {
        return courseService.updateCourse(currentUser, code, name, teacherName, credits, capacity, description);
    }

    public ServiceResult<Void> deleteCourse(String code) {
        return courseService.deleteCourse(currentUser, code);
    }

    public List<Timetable> listTimetables() {
        return timetableService.listTimetables();
    }

    public List<TimetableEntry> getTimetableEntries(String timetableId) {
        return timetableService.getEntries(timetableId);
    }

    public List<TimetableEntry> getMyPersonalSchedule() {
        if (currentUser == null || !currentUser.canSelectCourses()) {
            return List.of();
        }
        return timetableService.getPersonalSchedule(currentUser.getId());
    }

    public ServiceResult<Timetable> createTimetable(String timetableId, String title) {
        return timetableService.createTimetable(currentUser, timetableId, title);
    }

    public ServiceResult<TimetableEntry> addArrangement(String timetableId, String courseCode,
                                                        int weekday, int startPeriod, int endPeriod, String location) {
        return timetableService.addArrangement(currentUser, timetableId, courseCode,
                weekday, startPeriod, endPeriod, location);
    }

    public ServiceResult<TimetableEntry> updateArrangement(int entryId, String courseCode,
                                                           int weekday, int startPeriod, int endPeriod, String location) {
        return timetableService.updateArrangement(currentUser, entryId, courseCode,
                weekday, startPeriod, endPeriod, location);
    }

    public ServiceResult<Void> deleteArrangement(int entryId) {
        return timetableService.deleteArrangement(currentUser, entryId);
    }

    public List<CourseSelection> getMySelections() {
        return enrollmentService.getMySelections(currentUser);
    }

    public int getMyTotalCredits() {
        if (currentUser == null || !currentUser.canSelectCourses()) {
            return 0;
        }
        return enrollmentService.getTotalCredits(currentUser.getId());
    }

    public List<String> getCourseRoster(String courseCode) {
        return enrollmentService.getCourseRoster(currentUser, courseCode);
    }

    public ServiceResult<Void> enrollInCourse(String courseCode) {
        return enrollmentService.enroll(currentUser, courseCode);
    }

    public ServiceResult<Void> dropCourse(String courseCode) {
        return enrollmentService.drop(currentUser, courseCode);
    }

    public List<AuditEntry> getRecentAuditLogs(String keyword, int limit) {
        return auditService.getRecentLogs(currentUser, keyword, limit);
    }
}
