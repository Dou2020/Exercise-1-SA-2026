package gt.edu.cunoc.academic.courses.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.shared.errors.InvalidInputException;

class CourseTest {

    @Test
    void capacityMustBeGreaterThanZero() {
        assertThatThrownBy(() -> Course.create("IS-101", "Curso", 0))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("El cupo debe ser mayor que cero");
    }

    @Test
    void enrolledSeatsCannotExceedTheCapacity() {
        assertThatThrownBy(() -> new Course(1L, "IS-101", "Curso", 2, 3))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void availableSeatsAreCapacityMinusEnrolled() {
        assertThat(new Course(1L, "IS-101", "Curso", 5, 2).availableSeats()).isEqualTo(3);
    }
}
