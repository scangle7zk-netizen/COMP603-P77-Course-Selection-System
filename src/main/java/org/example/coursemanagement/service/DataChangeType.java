package org.example.coursemanagement.service;

/**
 * Categories of domain state mutations broadcast via the Observer pattern.
 */
public enum DataChangeType {
    USER_CHANGED,
    COURSE_CHANGED,
    TIMETABLE_CHANGED,
    SELECTION_CHANGED,
    AUDIT_CHANGED
}
