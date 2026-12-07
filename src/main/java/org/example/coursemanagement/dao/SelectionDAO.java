package org.example.coursemanagement.dao;

import java.util.List;
import org.example.coursemanagement.model.CourseSelection;

/**
 * Data Access Object interface for student course selections.
 */
public interface SelectionDAO {
    List<CourseSelection> findByStudentId(String studentId);

    List<String> findStudentIdsByCourse(String courseCode);

    boolean exists(String studentId, String courseCode);

    int countByCourseCode(String courseCode);

    void insert(String studentId, String courseCode);

    boolean delete(String studentId, String courseCode);
}
