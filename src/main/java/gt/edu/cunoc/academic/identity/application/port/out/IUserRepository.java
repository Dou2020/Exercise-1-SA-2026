package gt.edu.cunoc.academic.identity.application.port.out;

import java.util.Optional;

import gt.edu.cunoc.academic.identity.domain.AppUser;

public interface IUserRepository {

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    AppUser save(AppUser user);
}
