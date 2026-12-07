package org.example.coursemanagement;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Ordered snapshot updates independent of JSON and disk. Never publish before save succeeds. */
abstract class AbstractSnapshotRepository implements BusinessRepository {
    private State state;

    @Override public final List<String> courses() { return state.courses().stream().map(Course::name).toList(); }
    @Override public final List<Course> catalogue() { return state.courses(); }
    @Override public final List<User> users() { return state.users(); }
    @Override public final List<Timetable> timetables() { return state.timetables(); }
    @Override public final List<CourseSelectionService.Selection> selections() { return state.selections(); }

    @Override
    public final void append(CourseSelectionService.Selection selection) throws IOException {
        if (selection == null || selection.studentId() == null || selection.studentId().isBlank()
                || !courses().contains(selection.courseName())) {
            throw new IllegalArgumentException("无效的选课记录");
        }
        var next = new ArrayList<>(state.selections());
        next.add(selection); // Duplicates and insertion order are part of the business contract.
        publish(new State(2, state.courses(), state.users(), state.timetables(), next));
    }

    @Override
    public final void addUser(User user) throws IOException {
        BusinessRules.validateUser(user);
        BusinessRules.requireNewUser(user.role(), user.id(), state.users());
        var next = new ArrayList<>(state.users());
        next.add(user);
        publish(new State(2, state.courses(), next, state.timetables(), state.selections()));
    }

    @Override
    public final void arrange(String id, Arrangement entry) throws IOException {
        // Defensive integrity checks protect callers other than the application service too.
        BusinessRules.validateArrangement(entry, courses());
        if (state.timetables().stream().noneMatch(table -> table.id().equals(id))) {
            throw new IllegalArgumentException("课表不存在");
        }
        var tables = state.timetables().stream().map(table -> {
            if (!table.id().equals(id)) return table;
            var next = new ArrayList<>(table.entries());
            next.add(entry);
            return new Timetable(id, next);
        }).toList();
        publish(new State(2, state.courses(), state.users(), tables, state.selections()));
    }

    /** Called only with a fully decoded and validated snapshot; restoration never writes it back. */
    protected final void restore(State restored) {
        if (state != null) throw new IllegalStateException("仓储已初始化");
        state = Objects.requireNonNull(restored);
    }

    protected final void publish(State next) throws IOException {
        Objects.requireNonNull(next);
        save(next); // Dynamic dispatch to the concrete persistence implementation.
        state = next;
    }

    /** Must finish persistence or throw, without modifying the currently published snapshot. */
    protected abstract void save(State next) throws IOException;

    /** Deeply immutable aggregate; neither callers nor subclasses can mutate the current state. */
    protected record State(int version, List<Course> courses, List<User> users, List<Timetable> timetables,
                           List<CourseSelectionService.Selection> selections) {
        protected State {
            courses = List.copyOf(courses);
            users = List.copyOf(users);
            timetables = List.copyOf(timetables);
            selections = List.copyOf(selections);
        }
    }
}
