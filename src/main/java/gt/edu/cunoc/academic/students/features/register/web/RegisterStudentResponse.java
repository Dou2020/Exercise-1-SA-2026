package gt.edu.cunoc.academic.students.features.register.web;

import java.time.OffsetDateTime;

public record RegisterStudentResponse(long id, String carne, String name, String email, OffsetDateTime registeredAt) {
}
