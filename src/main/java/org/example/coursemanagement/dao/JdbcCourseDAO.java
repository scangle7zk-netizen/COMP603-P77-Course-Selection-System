package org.example.coursemanagement.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.model.Course;

/**
 * Apache Derby JDBC implementation of {@link CourseDAO}.
 */
public class JdbcCourseDAO extends BaseJdbcDAO implements CourseDAO {
    private static final String BASE_SELECT =
            "SELECT c.COURSE_CODE, c.COURSE_NAME, c.TEACHER_NAME, c.CREDITS, c.CAPACITY, c.DESCRIPTION, "
                    + "(SELECT COUNT(*) FROM SELECTIONS s WHERE s.COURSE_CODE = c.COURSE_CODE) AS ENROLLED_COUNT "
                    + "FROM COURSES c ";

    public JdbcCourseDAO(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    public List<Course> findAll() {
        String sql = BASE_SELECT + "ORDER BY c.COURSE_CODE";
        List<Course> courses = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                courses.add(mapCourse(rs));
            }
            return courses;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to fetch course catalogue.", ex);
        }
    }

    @Override
    public List<Course> search(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return findAll();
        }
        String pattern = "%" + keyword.trim().toLowerCase() + "%";
        String sql = BASE_SELECT
                + "WHERE LOWER(c.COURSE_CODE) LIKE ? OR LOWER(c.COURSE_NAME) LIKE ? OR LOWER(c.TEACHER_NAME) LIKE ? "
                + "ORDER BY c.COURSE_CODE";
        List<Course> courses = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setString(3, pattern);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    courses.add(mapCourse(rs));
                }
            }
            return courses;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to search courses for keyword: " + keyword, ex);
        }
    }

    @Override
    public Optional<Course> findByCode(String courseCode) {
        if (courseCode == null || courseCode.isBlank()) {
            return Optional.empty();
        }
        String sql = BASE_SELECT + "WHERE c.COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, courseCode.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapCourse(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find course by code: " + courseCode, ex);
        }
    }

    @Override
    public Optional<Course> findByName(String courseName) {
        if (courseName == null || courseName.isBlank()) {
            return Optional.empty();
        }
        String sql = BASE_SELECT + "WHERE LOWER(c.COURSE_NAME) = LOWER(?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, courseName.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapCourse(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find course by name: " + courseName, ex);
        }
    }

    @Override
    public void insert(Course course) {
        String sql = "INSERT INTO COURSES (COURSE_CODE, COURSE_NAME, TEACHER_NAME, CREDITS, CAPACITY, DESCRIPTION) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, course.getCourseCode());
            ps.setString(2, course.getCourseName());
            ps.setString(3, course.getTeacherName());
            ps.setInt(4, course.getCredits());
            ps.setInt(5, course.getCapacity());
            ps.setString(6, course.getDescription());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to insert course " + course.getCourseCode(), ex);
        }
    }

    @Override
    public void update(Course course) {
        String sql = "UPDATE COURSES SET COURSE_NAME = ?, TEACHER_NAME = ?, CREDITS = ?, CAPACITY = ?, DESCRIPTION = ? "
                + "WHERE COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, course.getCourseName());
            ps.setString(2, course.getTeacherName());
            ps.setInt(3, course.getCredits());
            ps.setInt(4, course.getCapacity());
            ps.setString(5, course.getDescription());
            ps.setString(6, course.getCourseCode());
            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new DataAccessException("Course not found for update: " + course.getCourseCode());
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to update course " + course.getCourseCode(), ex);
        }
    }

    @Override
    public boolean delete(String courseCode) {
        String sql = "DELETE FROM COURSES WHERE COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, courseCode.trim().toUpperCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to delete course " + courseCode, ex);
        }
    }

    private Course mapCourse(ResultSet rs) throws SQLException {
        return new Course(
                rs.getString("COURSE_CODE"),
                rs.getString("COURSE_NAME"),
                rs.getString("TEACHER_NAME"),
                rs.getInt("CREDITS"),
                rs.getInt("CAPACITY"),
                rs.getString("DESCRIPTION"),
                rs.getInt("ENROLLED_COUNT")
        );
    }
}
