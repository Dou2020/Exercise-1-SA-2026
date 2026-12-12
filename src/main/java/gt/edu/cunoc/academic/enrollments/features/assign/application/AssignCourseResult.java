package gt.edu.cunoc.academic.enrollments.features.assign.application;

import java.time.OffsetDateTime;

public record AssignCourseResult(long studentId, long courseId, String courseCode, String courseName,
        OffsetDateTime assignedAt) {
}
