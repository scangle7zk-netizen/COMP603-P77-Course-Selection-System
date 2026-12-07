package org.example.coursemanagement.model;

import java.time.LocalDateTime;

/**
 * Student course enrollment record stored in SELECTIONS.
 */
public class CourseSelection {
    private final int selectionId;
    private final String studentId;
    private final String courseCode;
    private final String courseName;
    private final String teacherName;
    private final int credits;
    private final LocalDateTime selectedAt;

    public CourseSelection(int selectionId, String studentId, String courseCode, String courseName,
                           String teacherName, int credits, LocalDateTime selectedAt) {
        this.selectionId = selectionId;
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.courseName = courseName;
        this.teacherName = teacherName;
        this.credits = credits;
        this.selectedAt = selectedAt;
    }

    public int getSelectionId() {
        return selectionId;
    }

    public String getStudentId() {
        return studentId;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseName() {
        return courseName;
    }

    public String getTeacherName() {
        return teacherName;
    }

    public int getCredits() {
        return credits;
    }

    public LocalDateTime getSelectedAt() {
        return selectedAt;
    }
}
