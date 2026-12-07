package org.example.coursemanagement.model;

/**
 * Concrete Student user entity with a configurable maximum credit limit.
 */
public class StudentUser extends AbstractUser {
    public static final int DEFAULT_MAX_CREDITS = 15;

    private final int maxCredits;

    public StudentUser(String id, String name, String passwordSalt, String passwordHash, int maxCredits) {
        super(id, name, passwordSalt, passwordHash);
        if (maxCredits <= 0) {
            throw new IllegalArgumentException("Maximum credits must be positive.");
        }
        this.maxCredits = maxCredits;
    }

    public StudentUser(String id, String name, String passwordSalt, String passwordHash) {
        this(id, name, passwordSalt, passwordHash, DEFAULT_MAX_CREDITS);
    }

    public int getMaxCredits() {
        return maxCredits;
    }

    @Override
    public UserRole getRole() {
        return UserRole.STUDENT;
    }

    @Override
    public String getExtraInfo() {
        return String.valueOf(maxCredits);
    }

    @Override
    public String getDashboardTitle() {
        return "Student Portal - " + getName() + " (" + getId() + ")";
    }

    @Override
    public boolean canManageCourses() {
        return false;
    }

    @Override
    public boolean canArrangeTimetable() {
        return false;
    }

    @Override
    public boolean canSelectCourses() {
        return true;
    }
}
