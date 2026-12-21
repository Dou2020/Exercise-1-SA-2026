package gt.edu.cunoc.academic.identity.application.port.out;

import gt.edu.cunoc.academic.identity.domain.AppUser;

/** El caso de uso pide «un token para esta cuenta»; el formato (JWT firmado) es del adaptador. */
public interface ITokenIssuer {

    IssuedToken issue(AppUser user);
}
