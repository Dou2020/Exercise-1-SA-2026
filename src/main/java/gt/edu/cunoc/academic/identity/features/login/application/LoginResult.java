package gt.edu.cunoc.academic.identity.features.login.application;

import gt.edu.cunoc.academic.identity.application.port.out.IssuedToken;

/** Token de acceso y sus segundos de vigencia. */
public record LoginResult(String accessToken, long expiresInSeconds) {

    static LoginResult from(IssuedToken token) {
        return new LoginResult(token.value(), token.validFor().toSeconds());
    }

    /** Sin el token en {@code toString}. */
    @Override
    public String toString() {
        return "LoginResult[expiresInSeconds=" + expiresInSeconds + "]";
    }
}
