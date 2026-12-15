-- «Estudiantes asignados» filtra por curso y por rango de fecha de asignación.
CREATE INDEX ix_enrollment_course_assigned_at ON enrollment (course_id, assigned_at);
