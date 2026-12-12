package gt.edu.cunoc.academic.courses.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseJpaRepository extends JpaRepository<CourseJpaEntity, Long> {

    boolean existsByCode(String code);

    /** Un solo UPDATE condicional: la base de datos serializa las reservas sobre la misma fila. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update CourseJpaEntity c
               set c.enrolledCount = c.enrolledCount + 1
             where c.id = :id and c.enrolledCount < c.capacity
            """)
    int reserveSeat(@Param("id") long id);
}
