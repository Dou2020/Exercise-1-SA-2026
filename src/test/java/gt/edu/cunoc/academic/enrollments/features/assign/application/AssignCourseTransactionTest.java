package gt.edu.cunoc.academic.enrollments.features.assign.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import gt.edu.cunoc.academic.TestcontainersConfiguration;
import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseCommand;
import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseUseCase;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseFullException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentCommand;
import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentUseCase;

/**
 * «Asignar curso» escribe en dos tablas (course y enrollment) en una sola transacción sobre PostgreSQL real. Se
 * comprueba el estado de ambas tablas con SQL directo: o cambian las dos, o no cambia ninguna.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AssignCourseTransactionTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    RegisterStudentUseCase registerStudent;
    @Autowired
    RegisterCourseUseCase registerCourse;
    @Autowired
    AssignCourseUseCase assignCourse;
    @Autowired
    JdbcClient jdbc;

    /** Espía del repositorio real: solo cambia de comportamiento en la prueba que simula una falla. */
    @MockitoSpyBean
    IEnrollmentRepository enrollments;

    @Test
    void assigningTakesOneSeatAndRecordsTheAssignmentDate() {
        long course = newCourse(2);
        long student = newStudent();

        AssignCourseResult result = assignCourse.handle(new AssignCourseCommand(student, course));

        assertThat(availableSeats(course)).isEqualTo(1);
        OffsetDateTime stored = jdbc.sql("""
                        select assigned_at from enrollment where student_id = :student and course_id = :course
                        """)
                .param("student", student)
                .param("course", course)
                .query(OffsetDateTime.class)
                .single();
        assertThat(stored.toInstant()).isEqualTo(result.assignedAt().toInstant());
    }

    @Test
    void whenTheCourseIsFullNothingIsWritten() {
        long course = newCourse(1);
        long first = newStudent();
        long second = newStudent();
        assignCourse.handle(new AssignCourseCommand(first, course));

        assertThatThrownBy(() -> assignCourse.handle(new AssignCourseCommand(second, course)))
                .isInstanceOf(CourseFullException.class);

        assertThat(availableSeats(course)).isZero();
        assertThat(enrollmentsOf(course)).isEqualTo(1);
        assertThat(enrollmentsOfStudent(second)).isZero();
    }

    @Test
    void whenRecordingTheAssignmentFailsTheSeatIsGivenBack() {
        long course = newCourse(2);
        long student = newStudent();
        // El lugar ya se descontó cuando falla el INSERT de la asignación: la transacción debe revertir ambos.
        doThrow(new IllegalStateException("falla simulada al guardar la asignación"))
                .when(enrollments).save(any());

        assertThatThrownBy(() -> assignCourse.handle(new AssignCourseCommand(student, course)))
                .isInstanceOf(IllegalStateException.class);

        assertThat(availableSeats(course)).isEqualTo(2);
        assertThat(enrollmentsOf(course)).isZero();
    }

    // ---------------------------------------------------------------- utilidades

    private long newCourse(int capacity) {
        String code = "TX-%d".formatted(SEQUENCE.incrementAndGet());
        return registerCourse.handle(new RegisterCourseCommand(code, "Curso " + code, capacity)).id();
    }

    private long newStudent() {
        String carne = "2029%05d".formatted(SEQUENCE.incrementAndGet());
        return registerStudent.handle(
                new RegisterStudentCommand(carne, "Estudiante " + carne, "t" + carne + "@ejemplo.com")).id();
    }

    private int availableSeats(long course) {
        return jdbc.sql("select available_seats from course where id = :id")
                .param("id", course).query(Integer.class).single();
    }

    private int enrollmentsOf(long course) {
        return jdbc.sql("select count(*) from enrollment where course_id = :id")
                .param("id", course).query(Integer.class).single();
    }

    private int enrollmentsOfStudent(long student) {
        return jdbc.sql("select count(*) from enrollment where student_id = :id")
                .param("id", student).query(Integer.class).single();
    }
}
