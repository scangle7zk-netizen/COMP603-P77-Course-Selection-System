package org.example.coursemanagement.dao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;

/**
 * Data Access Object interface for timetables and scheduled class entries.
 */
public interface TimetableDAO {
    List<Timetable> findAllTimetables();

    Optional<Timetable> findTimetableById(String timetableId);

    void insertTimetable(Timetable timetable);

    List<TimetableEntry> findEntriesByTimetable(String timetableId);

    List<TimetableEntry> findEntriesByCourses(Collection<String> courseCodes);

    Optional<TimetableEntry> findEntryById(int entryId);

    int insertEntry(TimetableEntry entry);

    void updateEntry(TimetableEntry entry);

    boolean deleteEntry(int entryId);
}
