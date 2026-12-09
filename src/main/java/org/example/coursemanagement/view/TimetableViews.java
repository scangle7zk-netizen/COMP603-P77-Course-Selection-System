package org.example.coursemanagement.view;

import org.example.coursemanagement.model.TimetableEntry;

final class TimetableViews {
    private TimetableViews() {
    }

    static ViewSupport.Rows<TimetableEntry> entryRows() {
        return new ViewSupport.Rows<>(entry -> new Object[]{
                entry.getTimetableId(), entry.getCourseCode(), entry.getCourseName(), entry.getWeekdayName(),
                entry.getStartPeriod(), entry.getEndPeriod(), entry.getLocation()},
                "Timetable", "Code", "Course", "Day", "Starts", "Ends", "Room");
    }
}
