package gt.edu.cunoc.academic.students.infrastructure.persistence;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "student")
public class StudentJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 9)
    private String carne;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(name = "registered_at", nullable = false)
    private OffsetDateTime registeredAt;

    protected StudentJpaEntity() {
    }

    public StudentJpaEntity(Long id, String carne, String name, String email, OffsetDateTime registeredAt) {
        this.id = id;
        this.carne = carne;
        this.name = name;
        this.email = email;
        this.registeredAt = registeredAt;
    }

    public Long getId() {
        return id;
    }

    public String getCarne() {
        return carne;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public OffsetDateTime getRegisteredAt() {
        return registeredAt;
    }
}
