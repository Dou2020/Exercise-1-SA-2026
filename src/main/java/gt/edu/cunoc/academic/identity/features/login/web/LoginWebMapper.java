package gt.edu.cunoc.academic.identity.features.login.web;

import gt.edu.cunoc.academic.identity.features.login.application.LoginCommand;
import gt.edu.cunoc.academic.identity.features.login.application.LoginResult;

final class LoginWebMapper {

    private static final String BEARER = "Bearer";

    private LoginWebMapper() {
    }

    static LoginCommand toCommand(LoginRequest request) {
        return new LoginCommand(request.username(), request.password());
    }

    static LoginResponse toResponse(LoginResult result) {
        return new LoginResponse(result.accessToken(), BEARER, result.expiresInSeconds());
    }
}
