package gt.edu.cunoc.academic.courses.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.exception.DuplicateCourseCodeException;
import gt.edu.cunoc.academic.courses.application.port.out.ICourseRepository;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.courses.domain.Course;

/** Adaptador JPA: implementa el puerto del módulo y el contrato que usan otros módulos. */
@Component
class CoursePersistenceAdapter implements ICourseRepository, ICourseCatalog {

    private final CourseJpaRepository courses;

    CoursePersistenceAdapter(CourseJpaRepository courses) {
        this.courses = courses;
    }

    @Override
    public boolean existsByCode(String code) {
        return courses.existsByCode(code);
    }

    @Override
    public Course save(Course course) {
        try {
            return CourseJpaMapper.toDomain(courses.saveAndFlush(CourseJpaMapper.toEntity(course)));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateCourseCodeException();
        }
    }

    @Override
    public Optional<CourseSummary> findSummaryById(long courseId) {
        return courses.findById(courseId).map(CourseJpaMapper::toSummary);
    }

    @Override
    public Optional<CourseSummary> findSummaryByCode(String code) {
        return courses.findByCode(Course.normalizeCode(code)).map(CourseJpaMapper::toSummary);
    }

    @Override
    public List<CourseSummary> findSummariesByIds(Collection<Long> courseIds) {
        return courses.findAllById(courseIds).stream().map(CourseJpaMapper::toSummary).toList();
    }

    @Override
    public boolean reserveSeat(long courseId) {
        try {
            return courses.takeSeat(courseId) == 1;
        } catch (DataIntegrityViolationException ex) {
            // Respaldo: la restricción CHECK (available_seats >= 0) también impide quedar con cupo negativo.
            return false;
        }
    }
}
