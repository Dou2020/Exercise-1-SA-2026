package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application;

import java.time.OffsetDateTime;

public record CourseStudentResult(long studentId, String carne, String name, String email,
        OffsetDateTime assignedAt) {
}
