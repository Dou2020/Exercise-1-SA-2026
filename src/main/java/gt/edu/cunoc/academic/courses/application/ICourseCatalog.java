package gt.edu.cunoc.academic.courses.application;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;

/**
 * Contrato que el módulo de cursos expone a otros módulos. El cupo es del curso: solo este módulo lo modifica.
 */
public interface ICourseCatalog {

    Optional<CourseSummary> findSummaryById(long courseId);

    List<CourseSummary> findSummariesByIds(Collection<Long> courseIds);

    /**
     * Ocupa un lugar del curso de forma atómica. Devuelve {@code false} si el curso ya no tiene cupo; así nunca se
     * supera el cupo aunque lleguen asignaciones al mismo tiempo. Debe llamarse dentro de una transacción.
     */
    boolean reserveSeat(long courseId);
}
