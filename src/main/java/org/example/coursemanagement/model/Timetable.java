package org.example.coursemanagement.model;

/**
 * Timetable header entity stored in the TIMETABLES table.
 */
public class Timetable {
    private final String timetableId;
    private final String title;

    public Timetable(String timetableId, String title) {
        if (timetableId == null || timetableId.isBlank()) {
            throw new IllegalArgumentException("Timetable ID cannot be blank.");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Timetable title cannot be blank.");
        }
        this.timetableId = timetableId.trim().toUpperCase();
        this.title = title.trim();
    }

    public String getTimetableId() {
        return timetableId;
    }

    public String getTitle() {
        return title;
    }

    @Override
    public String toString() {
        return timetableId + " - " + title;
    }
}
