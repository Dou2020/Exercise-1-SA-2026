package gt.edu.cunoc.academic.identity.features.login.application;

import java.util.Optional;

import org.springframework.stereotype.Service;

import gt.edu.cunoc.academic.identity.application.exception.InvalidCredentialsException;
import gt.edu.cunoc.academic.identity.application.port.out.IPasswordHasher;
import gt.edu.cunoc.academic.identity.application.port.out.ITokenIssuer;
import gt.edu.cunoc.academic.identity.application.port.out.IUserRepository;
import gt.edu.cunoc.academic.identity.domain.AppUser;

/**
 * Regla: solo una cuenta existente con su contraseña recibe un token. No guarda sesión: el token lleva el rol y los
 * permisos, y la API lo valida sola en cada petición.
 */
@Service
public class LoginUseCase {

    private final IUserRepository users;
    private final IPasswordHasher passwords;
    private final ITokenIssuer tokens;

    public LoginUseCase(IUserRepository users, IPasswordHasher passwords, ITokenIssuer tokens) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
    }

    public LoginResult handle(LoginCommand command) {
        Optional<AppUser> user = users.findByUsername(command.username().trim());
        // Se compara aunque la cuenta no exista: misma respuesta y mismo tiempo en los dos casos.
        boolean valid = passwords.matches(command.password(), user.map(AppUser::passwordHash).orElse(null));
        if (user.isEmpty() || !valid) {
            throw new InvalidCredentialsException();
        }
        return LoginResult.from(tokens.issue(user.get()));
    }
}
