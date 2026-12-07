package org.example.coursemanagement.model;

/**
 * Scheduled class slot stored in TIMETABLE_ENTRIES and joined with course metadata.
 */
public class TimetableEntry {
    private static final String[] DAY_NAMES = {
            "", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
    };

    private final int entryId;
    private final String timetableId;
    private final String courseCode;
    private final String courseName;
    private final String teacherName;
    private final int weekday;
    private final int startPeriod;
    private final int endPeriod;
    private final String location;

    public TimetableEntry(int entryId, String timetableId, String courseCode, String courseName,
                          String teacherName, int weekday, int startPeriod, int endPeriod, String location) {
        if (timetableId == null || timetableId.isBlank()) {
            throw new IllegalArgumentException("Timetable ID cannot be blank.");
        }
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be blank.");
        }
        if (weekday < 1 || weekday > 7) {
            throw new IllegalArgumentException("Weekday must be between 1 (Monday) and 7 (Sunday).");
        }
        if (startPeriod < 1 || startPeriod > 12 || endPeriod < startPeriod || endPeriod > 12) {
            throw new IllegalArgumentException("Periods must be within 1..12 with startPeriod <= endPeriod.");
        }
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location cannot be blank.");
        }
        this.entryId = entryId;
        this.timetableId = timetableId.trim().toUpperCase();
        this.courseCode = courseCode.trim().toUpperCase();
        this.courseName = courseName == null ? this.courseCode : courseName.trim();
        this.teacherName = teacherName == null ? "" : teacherName.trim();
        this.weekday = weekday;
        this.startPeriod = startPeriod;
        this.endPeriod = endPeriod;
        this.location = location.trim();
    }

    public TimetableEntry(String timetableId, String courseCode, int weekday,
                          int startPeriod, int endPeriod, String location) {
        this(0, timetableId, courseCode, courseCode, "", weekday, startPeriod, endPeriod, location);
    }

    public int getEntryId() {
        return entryId;
    }

    public String getTimetableId() {
        return timetableId;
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

    public int getWeekday() {
        return weekday;
    }

    public String getWeekdayName() {
        return DAY_NAMES[weekday];
    }

    public int getStartPeriod() {
        return startPeriod;
    }

    public int getEndPeriod() {
        return endPeriod;
    }

    public String getPeriodRange() {
        return startPeriod == endPeriod ? "P" + startPeriod : "P" + startPeriod + "-P" + endPeriod;
    }

    public String getLocation() {
        return location;
    }

    /**
     * Checks whether this slot overlaps in time with another slot on the same weekday.
     */
    public boolean overlapsTime(TimetableEntry other) {
        return other != null
                && this.weekday == other.weekday
                && this.startPeriod <= other.endPeriod
                && other.startPeriod <= this.endPeriod;
    }
}
