package org.example.coursemanagement.service;

import java.util.Optional;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.UserDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.TeacherUser;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.util.PasswordHasher;

/**
 * Handles user registration, authentication, and logout audit logging.
 */
public class AuthService {
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserDAO userDAO;
    private final AuditLogDAO auditLogDAO;
    private final DataChangePublisher publisher;

    public AuthService(UserDAO userDAO, AuditLogDAO auditLogDAO, DataChangePublisher publisher) {
        this.userDAO = userDAO;
        this.auditLogDAO = auditLogDAO;
        this.publisher = publisher;
    }

    public ServiceResult<AbstractUser> login(UserRole role, String userId, String password) {
        if (role == null || userId == null || userId.isBlank() || password == null || password.isBlank()) {
            return ServiceResult.fail("Please select a role and enter both User ID and Password.");
        }
        String cleanId = userId.trim();
        Optional<AbstractUser> found = userDAO.findByRoleAndId(role, cleanId);
        if (found.isEmpty()) {
            log("LOGIN", role.name(), cleanId, cleanId, "REJECTED", "Account not found.");
            return ServiceResult.fail("Invalid role, User ID, or password.");
        }
        AbstractUser user = found.get();
        if (!PasswordHasher.matches(password, user.getPasswordSalt(), user.getPasswordHash())) {
            log("LOGIN", role.name(), cleanId, cleanId, "REJECTED", "Incorrect password.");
            return ServiceResult.fail("Invalid role, User ID, or password.");
        }
        log("LOGIN", user.getRole().name(), user.getId(), user.getId(), "SUCCESS",
                "User signed in (" + user.getName() + ").");
        return ServiceResult.ok("Welcome back, " + user.getName() + "!", user);
    }

    public ServiceResult<StudentUser> registerStudent(String studentId, String name, String password, int maxCredits) {
        String validation = validateRegistration(studentId, name, password);
        if (validation != null) {
            return ServiceResult.fail(validation);
        }
        if (maxCredits < 3 || maxCredits > 30) {
            return ServiceResult.fail("Maximum credits must be between 3 and 30.");
        }
        String cleanId = studentId.trim();
        if (userDAO.findByRoleAndId(UserRole.STUDENT, cleanId).isPresent()) {
            log("REGISTER_STUDENT", "UNAUTHENTICATED", cleanId, cleanId, "REJECTED", "Duplicate student ID.");
            return ServiceResult.fail("Student ID '" + cleanId + "' is already registered.");
        }
        PasswordHasher.HashPair hashPair = PasswordHasher.hashPassword(password);
        StudentUser student = new StudentUser(cleanId, name.trim(), hashPair.salt(), hashPair.hash(), maxCredits);
        userDAO.insert(student);
        log("REGISTER_STUDENT", "STUDENT", cleanId, cleanId, "SUCCESS",
                "Registered student " + student.getName() + " (max credits: " + maxCredits + ").");
        publisher.notifyListeners(DataChangeType.USER_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Student account '" + cleanId + "' registered successfully. You may now sign in.", student);
    }

    public ServiceResult<TeacherUser> registerTeacher(String teacherId, String name, String password, String department) {
        String validation = validateRegistration(teacherId, name, password);
        if (validation != null) {
            return ServiceResult.fail(validation);
        }
        String cleanId = teacherId.trim();
        if (userDAO.findByRoleAndId(UserRole.TEACHER, cleanId).isPresent()) {
            log("REGISTER_TEACHER", "UNAUTHENTICATED", cleanId, cleanId, "REJECTED", "Duplicate teacher ID.");
            return ServiceResult.fail("Teacher ID '" + cleanId + "' is already registered.");
        }
        PasswordHasher.HashPair hashPair = PasswordHasher.hashPassword(password);
        String dept = (department == null || department.isBlank()) ? TeacherUser.DEFAULT_DEPARTMENT : department.trim();
        TeacherUser teacher = new TeacherUser(cleanId, name.trim(), hashPair.salt(), hashPair.hash(), dept);
        userDAO.insert(teacher);
        log("REGISTER_TEACHER", "TEACHER", cleanId, cleanId, "SUCCESS",
                "Registered teacher " + teacher.getName() + " (" + dept + ").");
        publisher.notifyListeners(DataChangeType.USER_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Teacher account '" + cleanId + "' registered successfully. You may now sign in.", teacher);
    }

    public void logout(AbstractUser user) {
        if (user != null) {
            log("LOGOUT", user.getRole().name(), user.getId(), user.getId(), "SUCCESS", "User signed out.");
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        }
    }

    private String validateRegistration(String id, String name, String password) {
        if (id == null || id.isBlank()) {
            return "User ID cannot be empty.";
        }
        if (id.trim().length() > 50 || !id.trim().matches("[A-Za-z0-9_-]+")) {
            return "User ID must contain only letters, digits, underscores, or hyphens.";
        }
        if (name == null || name.isBlank()) {
            return "Full name cannot be empty.";
        }
        if (password == null || password.isBlank() || password.length() < MIN_PASSWORD_LENGTH) {
            return "Password must be at least " + MIN_PASSWORD_LENGTH + " characters long.";
        }
        return null;
    }

    private void log(String op, String role, String actorId, String target, String result, String details) {
        auditLogDAO.insert(new AuditEntry(op, role, actorId, target, result, details));
    }
}
