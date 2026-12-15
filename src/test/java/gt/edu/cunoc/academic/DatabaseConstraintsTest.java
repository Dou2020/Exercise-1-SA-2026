package gt.edu.cunoc.academic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Las restricciones que dependen de los datos viven en el esquema que crea Flyway, no solo en el código. Aquí se
 * escriben filas con SQL directo, sin pasar por los casos de uso, y PostgreSQL debe rechazar las inválidas.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseConstraintsTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    JdbcClient jdbc;

    @Test
    void theCarneIsUnique() {
        String carne = nextCarne();
        insertStudent(carne);

        assertThatThrownBy(() -> insertStudent(carne))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("uk_student_carne");
    }

    @Test
    void theCourseCodeIsUnique() {
        String code = nextCode();
        insertCourse(code, 5);

        assertThatThrownBy(() -> insertCourse(code, 5))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("uk_course_code");
    }

    @Test
    void aStudentCannotTakeTheSameCourseTwice() {
        long student = insertStudent(nextCarne());
        long course = insertCourse(nextCode(), 5);
        insertEnrollment(student, course);

        assertThatThrownBy(() -> insertEnrollment(student, course))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("uk_enrollment_student_course");
    }

    @Test
    void availableSeatsAreNeverNegative() {
        long course = insertCourse(nextCode(), 1);
        takeSeatWithoutGuard(course);

        // Sin la condición «available_seats > 0» del UPDATE de la aplicación, el CHECK sigue impidiendo el sobrecupo.
        assertThatThrownBy(() -> takeSeatWithoutGuard(course))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("ck_course_available_seats_not_negative");
        assertThat(jdbc.sql("select available_seats from course where id = :id").param("id", course)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void availableSeatsNeverExceedTheCapacity() {
        long course = insertCourse(nextCode(), 3);

        assertThatThrownBy(() -> jdbc.sql("update course set available_seats = capacity + 1 where id = :id")
                        .param("id", course).update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("ck_course_available_seats_within_capacity");
    }

    @Test
    void theCapacityIsGreaterThanZero() {
        assertThatThrownBy(() -> insertCourse(nextCode(), 0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageContaining("ck_course_capacity");
    }

    // ---------------------------------------------------------------- utilidades

    private long insertStudent(String carne) {
        return jdbc.sql("""
                        insert into student (carne, name, email, registered_at)
                        values (:carne, :name, :email, now())
                        returning id
                        """)
                .param("carne", carne)
                .param("name", "Estudiante " + carne)
                .param("email", "d" + carne + "@ejemplo.com")
                .query(Long.class).single();
    }

    private long insertCourse(String code, int capacity) {
        return jdbc.sql("""
                        insert into course (code, name, capacity, available_seats)
                        values (:code, :name, :capacity, greatest(:capacity, 0))
                        returning id
                        """)
                .param("code", code)
                .param("name", "Curso " + code)
                .param("capacity", capacity)
                .query(Long.class).single();
    }

    private void insertEnrollment(long student, long course) {
        jdbc.sql("insert into enrollment (student_id, course_id, assigned_at) values (:student, :course, now())")
                .param("student", student)
                .param("course", course)
                .update();
    }

    private void takeSeatWithoutGuard(long course) {
        jdbc.sql("update course set available_seats = available_seats - 1 where id = :id")
                .param("id", course).update();
    }

    private static String nextCarne() {
        return "2028%05d".formatted(SEQUENCE.incrementAndGet());
    }

    private static String nextCode() {
        return "DB-%d".formatted(SEQUENCE.incrementAndGet());
    }
}
