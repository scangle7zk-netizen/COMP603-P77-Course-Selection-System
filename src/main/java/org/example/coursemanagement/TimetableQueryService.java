package org.example.coursemanagement;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Reads current shared timetable state and teacher display names from the catalogue. */
final class TimetableQueryService {
    private final BusinessRepository repository;

    public TimetableQueryService(BusinessRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Optional<Timetable> query(String timetableId) {
        return repository.timetables().stream().filter(table -> table.id().equals(timetableId))
                .findFirst().map(table -> new Timetable(table.id(), table.entries().stream().map(entry -> {
                    var teacher = repository.catalogue().stream()
                            .filter(course -> course.name().equals(entry.courseName())).findFirst().orElseThrow().teacher();
                    return new Entry(entry.courseName(), teacher, "星期" + "一二三四五六日".charAt(entry.weekday() - 1),
                            "第" + entry.startPeriod() + "-" + entry.endPeriod() + "节", entry.location());
                }).toList()));
    }

    public record Timetable(String timetableId, List<Entry> entries) { }
    public record Entry(String courseName, String teacher, String weekday, String periods, String location) { }
}
