package org.example.coursemanagement.model;

/**
 * Concrete Teacher user entity with an academic department.
 */
public class TeacherUser extends AbstractUser {
    public static final String DEFAULT_DEPARTMENT = "Computer Science";

    private final String department;

    public TeacherUser(String id, String name, String passwordSalt, String passwordHash, String department) {
        super(id, name, passwordSalt, passwordHash);
        this.department = (department == null || department.isBlank())
                ? DEFAULT_DEPARTMENT
                : department.trim();
    }

    public TeacherUser(String id, String name, String passwordSalt, String passwordHash) {
        this(id, name, passwordSalt, passwordHash, DEFAULT_DEPARTMENT);
    }

    public String getDepartment() {
        return department;
    }

    @Override
    public UserRole getRole() {
        return UserRole.TEACHER;
    }

    @Override
    public String getExtraInfo() {
        return department;
    }

    @Override
    public String getDashboardTitle() {
        return "Teacher Portal - " + getName() + " (" + department + ")";
    }

    @Override
    public boolean canManageCourses() {
        return true;
    }

    @Override
    public boolean canArrangeTimetable() {
        return true;
    }

    @Override
    public boolean canSelectCourses() {
        return false;
    }
}
