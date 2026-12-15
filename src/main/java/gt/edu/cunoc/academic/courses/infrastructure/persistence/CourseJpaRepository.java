package gt.edu.cunoc.academic.courses.infrastructure.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourseJpaRepository extends JpaRepository<CourseJpaEntity, Long> {

    boolean existsByCode(String code);

    Optional<CourseJpaEntity> findByCode(String code);

    /**
     * Un solo UPDATE condicional que descuenta un lugar disponible. PostgreSQL bloquea la fila del curso mientras
     * dura la transacción, así que las asignaciones simultáneas al mismo curso se aplican una tras otra y la
     * condición {@code available_seats > 0} se evalúa sobre el valor ya actualizado.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update CourseJpaEntity c
               set c.availableSeats = c.availableSeats - 1
             where c.id = :id and c.availableSeats > 0
            """)
    int takeSeat(@Param("id") long id);
}
