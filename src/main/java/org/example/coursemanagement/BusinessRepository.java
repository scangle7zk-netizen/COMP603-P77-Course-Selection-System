package org.example.coursemanagement;

import java.io.IOException;
import java.util.List;

/** One snapshot shared by users, catalogue, timetables and selections. */
public interface BusinessRepository extends CourseSelectionRepository {
    List<User> users();
    List<Course> catalogue();
    List<Timetable> timetables();
    void addUser(User user) throws IOException;
    void arrange(String timetableId, Arrangement entry) throws IOException;

    record User(String role, String id, String name, String passwordSalt, String passwordHash) { }
    record Course(String name, String teacher) { }
    record Arrangement(String courseName, int weekday, int startPeriod, int endPeriod, String location) { }
    record Timetable(String id, List<Arrangement> entries) {
        public Timetable { entries = List.copyOf(entries); }
    }
}
