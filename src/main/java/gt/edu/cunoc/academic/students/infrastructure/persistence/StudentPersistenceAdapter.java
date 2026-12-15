package gt.edu.cunoc.academic.students.infrastructure.persistence;

import java.util.Collection;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.students.application.IStudentLookup;
import gt.edu.cunoc.academic.students.application.exception.DuplicateCarneException;
import gt.edu.cunoc.academic.students.application.port.out.IStudentRepository;
import gt.edu.cunoc.academic.students.application.readmodel.StudentSummary;
import gt.edu.cunoc.academic.students.domain.Student;

/** Adaptador JPA: implementa el puerto del módulo y el contrato que usan otros módulos. */
@Component
class StudentPersistenceAdapter implements IStudentRepository, IStudentLookup {

    private final StudentJpaRepository students;

    StudentPersistenceAdapter(StudentJpaRepository students) {
        this.students = students;
    }

    @Override
    public boolean existsByCarne(String carne) {
        return students.existsByCarne(carne);
    }

    @Override
    public Student save(Student student) {
        try {
            return StudentJpaMapper.toDomain(students.saveAndFlush(StudentJpaMapper.toEntity(student)));
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateCarneException();
        }
    }

    @Override
    public boolean existsById(long studentId) {
        return students.existsById(studentId);
    }

    @Override
    public List<StudentSummary> findSummariesByIds(Collection<Long> studentIds) {
        return students.findAllById(studentIds).stream()
                .map(entity -> new StudentSummary(entity.getId(), entity.getCarne(), entity.getName(),
                        entity.getEmail()))
                .toList();
    }
}
