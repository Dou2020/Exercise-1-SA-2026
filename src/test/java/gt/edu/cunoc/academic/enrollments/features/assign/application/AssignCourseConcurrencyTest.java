package gt.edu.cunoc.academic.enrollments.features.assign.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseCommand;
import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseUseCase;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseFullException;
import gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application.ListStudentCoursesQuery;
import gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application.ListStudentCoursesUseCase;
import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentCommand;
import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentUseCase;

/** Diez estudiantes piden a la vez un curso con cupo 3: se aceptan exactamente 3 y nunca se supera el cupo. */
@SpringBootTest
class AssignCourseConcurrencyTest {

    private static final int STUDENTS = 10;
    private static final int CAPACITY = 3;

    @Autowired
    RegisterStudentUseCase registerStudent;
    @Autowired
    RegisterCourseUseCase registerCourse;
    @Autowired
    AssignCourseUseCase assignCourse;
    @Autowired
    ListStudentCoursesUseCase listStudentCourses;

    @Test
    void neverAssignsMoreStudentsThanTheCapacity() throws Exception {
        long course = registerCourse.handle(new RegisterCourseCommand("CONC-1", "Concurrencia", CAPACITY)).id();
        List<Long> students = new ArrayList<>();
        for (int i = 0; i < STUDENTS; i++) {
            String carne = "2027%05d".formatted(i);
            students.add(registerStudent.handle(
                    new RegisterStudentCommand(carne, "Estudiante " + i, "c" + i + "@ejemplo.com")).id());
        }

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> outcomes = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(STUDENTS)) {
            for (long student : students) {
                Callable<Boolean> attempt = () -> {
                    start.await();
                    try {
                        assignCourse.handle(new AssignCourseCommand(student, course));
                        return true;
                    } catch (CourseFullException full) {
                        return false;
                    }
                };
                outcomes.add(pool.submit(attempt));
            }
            start.countDown();
        }

        int accepted = 0;
        for (Future<Boolean> outcome : outcomes) {
            try {
                if (outcome.get()) {
                    accepted++;
                }
            } catch (ExecutionException ex) {
                throw new AssertionError("Una asignación falló con un error inesperado", ex.getCause());
            }
        }
        long assignedInDatabase = students.stream()
                .filter(student -> !listStudentCourses.handle(new ListStudentCoursesQuery(student)).isEmpty())
                .count();

        assertThat(accepted).isEqualTo(CAPACITY);
        assertThat(assignedInDatabase).isEqualTo(CAPACITY);
    }
}
