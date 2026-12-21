package gt.edu.cunoc.academic.identity.features.login.web;

/** {@code tokenType} es siempre {@code Bearer}; {@code expiresIn} son segundos. */
public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
