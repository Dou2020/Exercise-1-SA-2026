package gt.edu.cunoc.academic.identity.infrastructure.persistence;

import gt.edu.cunoc.academic.identity.domain.AppUser;
import gt.edu.cunoc.academic.identity.domain.Role;

final class AppUserJpaMapper {

    private AppUserJpaMapper() {
    }

    static AppUserJpaEntity toEntity(AppUser user) {
        return new AppUserJpaEntity(user.id(), user.username(), user.passwordHash(), user.role().name());
    }

    static AppUser toDomain(AppUserJpaEntity entity) {
        return new AppUser(entity.getId(), entity.getUsername(), entity.getPasswordHash(),
                Role.valueOf(entity.getRole()));
    }
}
