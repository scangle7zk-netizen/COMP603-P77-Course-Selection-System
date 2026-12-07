package org.example.coursemanagement.model;

/**
 * Course entity stored in the COURSES table, enriched with current enrollment count.
 */
public class Course {
    private final String courseCode;
    private String courseName;
    private String teacherName;
    private int credits;
    private int capacity;
    private String description;
    private int enrolledCount;

    public Course(String courseCode, String courseName, String teacherName,
                  int credits, int capacity, String description, int enrolledCount) {
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be blank.");
        }
        if (courseName == null || courseName.isBlank()) {
            throw new IllegalArgumentException("Course name cannot be blank.");
        }
        if (teacherName == null || teacherName.isBlank()) {
            throw new IllegalArgumentException("Teacher name cannot be blank.");
        }
        if (credits < 1 || credits > 12) {
            throw new IllegalArgumentException("Credits must be between 1 and 12.");
        }
        if (capacity < 1 || capacity > 500) {
            throw new IllegalArgumentException("Capacity must be between 1 and 500.");
        }
        this.courseCode = courseCode.trim().toUpperCase();
        this.courseName = courseName.trim();
        this.teacherName = teacherName.trim();
        this.credits = credits;
        this.capacity = capacity;
        this.description = description == null ? "" : description.trim();
        this.enrolledCount = Math.max(0, enrolledCount);
    }

    public Course(String courseCode, String courseName, String teacherName,
                  int credits, int capacity, String description) {
        this(courseCode, courseName, teacherName, credits, capacity, description, 0);
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public void setCourseName(String courseName) {
        if (courseName == null || courseName.isBlank()) {
            throw new IllegalArgumentException("Course name cannot be blank.");
        }
        this.courseName = courseName.trim();
    }

    public String getTeacherName() {
        return teacherName;
    }

    public void setTeacherName(String teacherName) {
        if (teacherName == null || teacherName.isBlank()) {
            throw new IllegalArgumentException("Teacher name cannot be blank.");
        }
        this.teacherName = teacherName.trim();
    }

    public int getCredits() {
        return credits;
    }

    public void setCredits(int credits) {
        if (credits < 1 || credits > 12) {
            throw new IllegalArgumentException("Credits must be between 1 and 12.");
        }
        this.credits = credits;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        if (capacity < 1 || capacity > 500) {
            throw new IllegalArgumentException("Capacity must be between 1 and 500.");
        }
        this.capacity = capacity;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description.trim();
    }

    public int getEnrolledCount() {
        return enrolledCount;
    }

    public void setEnrolledCount(int enrolledCount) {
        this.enrolledCount = Math.max(0, enrolledCount);
    }

    public int getRemainingSeats() {
        return Math.max(0, capacity - enrolledCount);
    }

    public boolean isFull() {
        return enrolledCount >= capacity;
    }

    @Override
    public String toString() {
        return courseCode + " - " + courseName;
    }
}
