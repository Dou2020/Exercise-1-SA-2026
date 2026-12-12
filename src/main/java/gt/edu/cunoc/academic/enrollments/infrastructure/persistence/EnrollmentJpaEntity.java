package gt.edu.cunoc.academic.enrollments.infrastructure.persistence;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Solo guarda los identificadores del estudiante y del curso: las tablas de otros módulos no se mapean aquí.
 * Las llaves foráneas y la restricción única (estudiante, curso) están en la migración V3.
 */
@Entity
@Table(name = "enrollment")
public class EnrollmentJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private long studentId;

    @Column(name = "course_id", nullable = false)
    private long courseId;

    @Column(name = "assigned_at", nullable = false)
    private OffsetDateTime assignedAt;

    protected EnrollmentJpaEntity() {
    }

    public EnrollmentJpaEntity(Long id, long studentId, long courseId, OffsetDateTime assignedAt) {
        this.id = id;
        this.studentId = studentId;
        this.courseId = courseId;
        this.assignedAt = assignedAt;
    }

    public Long getId() {
        return id;
    }

    public long getStudentId() {
        return studentId;
    }

    public long getCourseId() {
        return courseId;
    }

    public OffsetDateTime getAssignedAt() {
        return assignedAt;
    }
}
