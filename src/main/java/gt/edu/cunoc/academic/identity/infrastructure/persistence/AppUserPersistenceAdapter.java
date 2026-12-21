package gt.edu.cunoc.academic.identity.infrastructure.persistence;

import java.util.Optional;

import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.identity.application.port.out.IUserRepository;
import gt.edu.cunoc.academic.identity.domain.AppUser;

/** Adaptador JPA del puerto de cuentas. */
@Component
class AppUserPersistenceAdapter implements IUserRepository {

    private final AppUserJpaRepository users;

    AppUserPersistenceAdapter(AppUserJpaRepository users) {
        this.users = users;
    }

    @Override
    public Optional<AppUser> findByUsername(String username) {
        return users.findByUsername(username).map(AppUserJpaMapper::toDomain);
    }

    @Override
    public boolean existsByUsername(String username) {
        return users.existsByUsername(username);
    }

    @Override
    public AppUser save(AppUser user) {
        return AppUserJpaMapper.toDomain(users.saveAndFlush(AppUserJpaMapper.toEntity(user)));
    }
}
