package gt.edu.cunoc.academic.shared.web;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Da un identificador de correlación ({@code traceId}) a cada petición. Queda en el MDC, así que lo lleva cada línea de
 * log de la petición; en la cabecera {@value #HEADER} de la respuesta; y en los Problem Details. Va antes que la cadena
 * de seguridad para que también lo tengan los 401 y 403.
 *
 * <p>Al terminar registra una línea con el método, la ruta, el estado y la duración. <b>Nunca</b> registra la consulta
 * ({@code ?…}), las cabeceras ni el cuerpo: ahí viajan los tokens, las contraseñas y los datos de los estudiantes.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestTracingFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Trace-Id";
    public static final String MDC_KEY = "traceId";

    /** Un id del cliente solo se acepta si es corto y sin otros caracteres: no debe poder inyectar texto en el log. */
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{1,64}");
    private static final String HEALTH = "/actuator/health";
    private static final Logger log = LoggerFactory.getLogger(RequestTracingFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        String traceId = traceIdFrom(request.getHeader(HEADER));
        MDC.put(MDC_KEY, traceId);
        response.setHeader(HEADER, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            log.atLevel(levelFor(request, response)).log("{} {} -> {} ({} ms)", request.getMethod(),
                    request.getRequestURI(), response.getStatus(), (System.nanoTime() - start) / 1_000_000);
            MDC.remove(MDC_KEY); // el hilo se reutiliza: la siguiente petición no debe heredar este id
        }
    }

    private static String traceIdFrom(@Nullable String received) {
        if (received != null && SAFE_ID.matcher(received).matches()) {
            return received;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** Docker consulta la salud cada pocos segundos: si responde bien solo se ve en DEBUG; si falla, en INFO. */
    private static Level levelFor(HttpServletRequest request, HttpServletResponse response) {
        boolean healthy = request.getRequestURI().startsWith(HEALTH) && response.getStatus() < 400;
        return healthy ? Level.DEBUG : Level.INFO;
    }
}
