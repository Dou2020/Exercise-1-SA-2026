package gt.edu.cunoc.academic.identity.features.seedstaff.application;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.identity.application.port.out.IPasswordHasher;
import gt.edu.cunoc.academic.identity.application.port.out.IUserRepository;
import gt.edu.cunoc.academic.identity.domain.AppUser;
import gt.edu.cunoc.academic.identity.domain.Role;

/**
 * Regla: crea las cuentas del personal que falten, con la contraseña en BCrypt. Nunca cambia una cuenta que ya existe,
 * así que cambiar la contraseña en .env no la sobrescribe.
 */
@Service
public class SeedStaffUseCase {

    private final IUserRepository users;
    private final IPasswordHasher passwords;

    public SeedStaffUseCase(IUserRepository users, IPasswordHasher passwords) {
        this.users = users;
        this.passwords = passwords;
    }

    @Transactional
    public SeedStaffResult handle(SeedStaffCommand command) {
        List<Role> created = new ArrayList<>();
        for (SeedStaffCommand.StaffAccount account : command.accounts()) {
            String username = account.username().trim();
            if (users.existsByUsername(username)) {
                continue;
            }
            users.save(AppUser.create(username, passwords.hash(account.password()), account.role()));
            created.add(account.role());
        }
        return new SeedStaffResult(List.copyOf(created));
    }
}
