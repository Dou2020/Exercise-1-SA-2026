package gt.edu.cunoc.academic.enrollments.features.assign.web;

import java.time.OffsetDateTime;

public record AssignCourseResponse(long studentId, long courseId, String courseCode, String courseName,
        OffsetDateTime assignedAt) {
}
