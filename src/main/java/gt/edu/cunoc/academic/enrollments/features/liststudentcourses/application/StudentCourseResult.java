package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application;

import java.time.OffsetDateTime;

public record StudentCourseResult(long courseId, String code, String name, OffsetDateTime assignedAt) {
}
