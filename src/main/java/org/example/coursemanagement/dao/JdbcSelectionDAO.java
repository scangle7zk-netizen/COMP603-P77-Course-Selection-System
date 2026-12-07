package org.example.coursemanagement.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.example.coursemanagement.model.CourseSelection;

/**
 * Apache Derby JDBC implementation of {@link SelectionDAO}.
 */
public class JdbcSelectionDAO extends BaseJdbcDAO implements SelectionDAO {
    public JdbcSelectionDAO(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    public List<CourseSelection> findByStudentId(String studentId) {
        String sql = "SELECT s.SELECTION_ID, s.STUDENT_ID, s.COURSE_CODE, c.COURSE_NAME, "
                + "c.TEACHER_NAME, c.CREDITS, s.SELECTED_AT "
                + "FROM SELECTIONS s "
                + "JOIN COURSES c ON s.COURSE_CODE = c.COURSE_CODE "
                + "WHERE s.STUDENT_ID = ? "
                + "ORDER BY s.SELECTED_AT DESC, s.SELECTION_ID DESC";
        List<CourseSelection> list = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, studentId.trim());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp("SELECTED_AT");
                    LocalDateTime selectedAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();
                    list.add(new CourseSelection(
                            rs.getInt("SELECTION_ID"),
                            rs.getString("STUDENT_ID"),
                            rs.getString("COURSE_CODE"),
                            rs.getString("COURSE_NAME"),
                            rs.getString("TEACHER_NAME"),
                            rs.getInt("CREDITS"),
                            selectedAt
                    ));
                }
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to fetch course selections for student " + studentId, ex);
        }
    }

    @Override
    public List<String> findStudentIdsByCourse(String courseCode) {
        String sql = "SELECT STUDENT_ID FROM SELECTIONS WHERE COURSE_CODE = ? ORDER BY STUDENT_ID";
        List<String> students = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, courseCode.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    students.add(rs.getString("STUDENT_ID"));
                }
            }
            return students;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to fetch roster for course " + courseCode, ex);
        }
    }

    @Override
    public boolean exists(String studentId, String courseCode) {
        String sql = "SELECT 1 FROM SELECTIONS WHERE STUDENT_ID = ? AND COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, studentId.trim());
            ps.setString(2, courseCode.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to check selection existence.", ex);
        }
    }

    @Override
    public int countByCourseCode(String courseCode) {
        String sql = "SELECT COUNT(*) FROM SELECTIONS WHERE COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, courseCode.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to count enrollments for course " + courseCode, ex);
        }
    }

    @Override
    public void insert(String studentId, String courseCode) {
        String sql = "INSERT INTO SELECTIONS (STUDENT_ID, COURSE_CODE) VALUES (?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, studentId.trim());
            ps.setString(2, courseCode.trim().toUpperCase());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to enroll student " + studentId + " in " + courseCode, ex);
        }
    }

    @Override
    public boolean delete(String studentId, String courseCode) {
        String sql = "DELETE FROM SELECTIONS WHERE STUDENT_ID = ? AND COURSE_CODE = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, studentId.trim());
            ps.setString(2, courseCode.trim().toUpperCase());
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to drop course " + courseCode + " for student " + studentId, ex);
        }
    }
}
