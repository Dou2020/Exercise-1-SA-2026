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

    /** Busca por código sin distinguir mayúsculas ni espacios alrededor. */
    Optional<CourseSummary> findSummaryByCode(String code);

    List<CourseSummary> findSummariesByIds(Collection<Long> courseIds);

    /**
     * Descuenta un lugar disponible del curso de forma atómica. Devuelve {@code false}, sin cambiar nada, si el curso
     * ya no tiene cupo; así nunca queda negativo aunque lleguen asignaciones al mismo tiempo. Debe llamarse dentro de
     * la transacción que registra la asignación, para que ambas escrituras se confirmen o se reviertan juntas.
     */
    boolean reserveSeat(long courseId);
}
