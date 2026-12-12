package gt.edu.cunoc.academic.students.application.port.out;

import gt.edu.cunoc.academic.students.domain.Student;

public interface IStudentRepository {

    boolean existsByCarne(String carne);

    /**
     * Guarda el estudiante. Si la restricción de unicidad del carné falla (dos registros simultáneos),
     * lanza {@link gt.edu.cunoc.academic.students.application.exception.DuplicateCarneException}.
     */
    Student save(Student student);
}
