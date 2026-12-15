package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.web;

import java.time.OffsetDateTime;

public record CourseStudentResponse(long studentId, String carne, String name, String email,
        OffsetDateTime assignedAt) {
}
