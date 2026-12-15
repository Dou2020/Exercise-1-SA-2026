package gt.edu.cunoc.academic.students.application;

import java.util.Collection;
import java.util.List;

import gt.edu.cunoc.academic.students.application.readmodel.StudentSummary;

/**
 * Contrato que el módulo de estudiantes expone a otros módulos. Nadie fuera de este módulo usa su entidad JPA, su
 * dominio ni su repositorio.
 */
public interface IStudentLookup {

    boolean existsById(long studentId);

    /** Datos públicos de los estudiantes pedidos; los id que no existen no aparecen. */
    List<StudentSummary> findSummariesByIds(Collection<Long> studentIds);
}
