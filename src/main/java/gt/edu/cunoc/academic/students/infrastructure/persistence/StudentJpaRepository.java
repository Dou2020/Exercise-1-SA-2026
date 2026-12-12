package gt.edu.cunoc.academic.students.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentJpaRepository extends JpaRepository<StudentJpaEntity, Long> {

    boolean existsByCarne(String carne);
}
