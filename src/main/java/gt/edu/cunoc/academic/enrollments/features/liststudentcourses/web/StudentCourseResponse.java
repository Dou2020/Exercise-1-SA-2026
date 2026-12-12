package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.web;

import java.time.OffsetDateTime;

public record StudentCourseResponse(long courseId, String code, String name, OffsetDateTime assignedAt) {
}
