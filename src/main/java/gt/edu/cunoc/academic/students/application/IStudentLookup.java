package gt.edu.cunoc.academic.students.application;

/**
 * Contrato que el módulo de estudiantes expone a otros módulos. Solo responde si el estudiante existe: nadie fuera
 * de este módulo usa su entidad JPA, su dominio ni su repositorio.
 */
public interface IStudentLookup {

    boolean existsById(long studentId);
}
