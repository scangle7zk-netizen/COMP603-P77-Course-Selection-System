package org.example.coursemanagement.dao;

import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.model.Course;

/**
 * Data Access Object interface for courses and enrollment counts.
 */
public interface CourseDAO {
    List<Course> findAll();

    List<Course> search(String keyword);

    Optional<Course> findByCode(String courseCode);

    Optional<Course> findByName(String courseName);

    void insert(Course course);

    void update(Course course);

    boolean delete(String courseCode);
}
