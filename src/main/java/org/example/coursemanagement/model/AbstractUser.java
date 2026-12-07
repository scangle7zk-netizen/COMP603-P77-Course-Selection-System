package org.example.coursemanagement.model;

import java.util.Objects;

/**
 * Abstract base domain entity for all system users.
 * Demonstrates OOP Abstraction, Encapsulation, Inheritance, and Polymorphism.
 */
public abstract class AbstractUser {
    private final String id;
    private final String name;
    private final String passwordSalt;
    private final String passwordHash;

    protected AbstractUser(String id, String name, String passwordSalt, String passwordHash) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("User ID cannot be empty.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("User name cannot be empty.");
        }
        this.id = id.trim();
        this.name = name.trim();
        this.passwordSalt = Objects.requireNonNull(passwordSalt, "passwordSalt");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getPasswordSalt() {
        return passwordSalt;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public abstract UserRole getRole();

    public abstract String getExtraInfo();

    public abstract String getDashboardTitle();

    public abstract boolean canManageCourses();

    public abstract boolean canArrangeTimetable();

    public abstract boolean canSelectCourses();

    public String getDisplaySummary() {
        return getRole().getDisplayName() + " | " + id + " (" + name + ")";
    }
}
