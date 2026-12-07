package org.example.coursemanagement.model;

/**
 * Supported user roles in the Course Selection System.
 */
public enum UserRole {
    STUDENT("Student"),
    TEACHER("Teacher");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static UserRole fromString(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("User role cannot be blank.");
        }
        return UserRole.valueOf(value.trim().toUpperCase());
    }
}
