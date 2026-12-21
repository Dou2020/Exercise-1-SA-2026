package gt.edu.cunoc.academic.identity.application.port.out;

import java.time.Duration;

/** Token emitido y su vigencia desde el momento de emitirlo. */
public record IssuedToken(String value, Duration validFor) {

    /** Sin el token en {@code toString}: un log accidental no lo expone. */
    @Override
    public String toString() {
        return "IssuedToken[validFor=" + validFor + "]";
    }
}
