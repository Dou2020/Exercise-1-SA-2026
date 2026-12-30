package gt.edu.cunoc.academic.shared.errors;

import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;

import gt.edu.cunoc.academic.shared.web.RequestTracingFilter;

/**
 * Único traductor de errores de la API. Todas las respuestas de error usan Problem Details (RFC 9457,
 * {@code application/problem+json}); los errores de forma agregan la extensión {@code errors: [{field, message}]}.
 * También arma los 401 y 403 de la cadena de seguridad, que se los entrega desde los filtros. Todas llevan el
 * {@code traceId} de la petición.
 * Nunca se exponen trazas de pila, mensajes de Java o SQL ni nombres de tablas.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String BEARER = "Bearer";

    /** Un error de validación de un campo, del cuerpo o de la ruta. */
    public record FieldViolation(String field, String message) {
    }

    // ---------------------------------------------------------------- errores de aplicación

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail notFound(NotFoundException ex, HttpServletRequest request) {
        return withInstance(problem(HttpStatus.NOT_FOUND, ex.getMessage()), request);
    }

    @ExceptionHandler(ConflictException.class)
    ProblemDetail conflict(ConflictException ex, HttpServletRequest request) {
        return withInstance(problem(HttpStatus.CONFLICT, ex.getMessage()), request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    ProblemDetail businessRule(BusinessRuleException ex, HttpServletRequest request) {
        return withInstance(problem(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage()), request);
    }

    @ExceptionHandler(InvalidInputException.class)
    ProblemDetail invalidInput(InvalidInputException ex, HttpServletRequest request) {
        return withInstance(problem(HttpStatus.BAD_REQUEST, ex.getMessage()), request);
    }

    // ---------------------------------------------------------------- seguridad (401 y 403)

    /** Credenciales incorrectas en el inicio de sesión. */
    @ExceptionHandler(UnauthorizedException.class)
    ResponseEntity<ProblemDetail> unauthorized(UnauthorizedException ex, HttpServletRequest request) {
        return unauthorizedResponse(BEARER, ex.getMessage(), request);
    }

    /**
     * Llega desde la cadena de seguridad: falta el token, o la firma, la vigencia o el emisor no son válidos. El
     * motivo exacto no se devuelve; con un token inválido, {@code WWW-Authenticate} lleva {@code error="invalid_token"}
     * (RFC 6750).
     */
    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ProblemDetail> unauthenticated(AuthenticationException ex, HttpServletRequest request) {
        if (ex instanceof OAuth2AuthenticationException) {
            return unauthorizedResponse(BEARER + " error=\"invalid_token\"",
                    "El token de acceso no es válido o ya venció", request);
        }
        return unauthorizedResponse(BEARER, "Se requiere un token de acceso (Authorization: Bearer)", request);
    }

    /** Token válido, pero sin el permiso o el rol que exige la operación. */
    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail forbidden(AccessDeniedException ex, HttpServletRequest request) {
        return withInstance(problem(HttpStatus.FORBIDDEN, "No tiene permiso para realizar esta operación"), request);
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception ex, HttpServletRequest request) {
        log.error("Error no controlado", ex); // la traza queda solo en el servidor
        return withInstance(problem(HttpStatus.INTERNAL_SERVER_ERROR, "Ocurrió un error inesperado"), request);
    }

    // ---------------------------------------------------------------- errores de forma (400)

    /** Bean Validation sobre el cuerpo ({@code @Valid @RequestBody}). */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
                .map(GlobalExceptionHandler::toViolation)
                .toList();
        return handleExceptionInternal(ex, validationProblem(violations), headers, status, request);
    }

    /**
     * Validación de métodos: restricciones sobre parámetros como {@code @Positive} en el {@code {id}} de la ruta.
     * Cuando aplica, también trae los errores del cuerpo del mismo método.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> violations = ex.getParameterValidationResults().stream()
                .flatMap(GlobalExceptionHandler::toViolations)
                .toList();
        return handleExceptionInternal(ex, validationProblem(violations), headers, status, request);
    }

    /** Un parámetro con tipo incorrecto, como {@code /api/students/abc} o {@code ?from=ayer}. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        String field = ex.getPropertyName() != null ? ex.getPropertyName() : "parámetro";
        ProblemDetail body = validationProblem(List.of(new FieldViolation(field, "Tiene un formato inválido")));
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /** Falta un parámetro obligatorio de la consulta, como {@code from} o {@code to}. */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = validationProblem(List.of(new FieldViolation(ex.getParameterName(), "Es obligatorio")));
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    // ---------------------------------------------------------------- formato común

    /**
     * Punto por el que pasan todas las respuestas que arma {@link ResponseEntityExceptionHandler}: fija un título en
     * español y reemplaza los mensajes por defecto de Spring por textos que no revelan detalles internos.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, @Nullable Object body,
            HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        Object resolved = body;
        if (resolved == null && ex instanceof ErrorResponse errorResponse) {
            // Varias excepciones de Spring llegan sin cuerpo: se arma aquí para poder ajustarlo
            resolved = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
        }
        if (resolved instanceof ProblemDetail problem) {
            problem.setTitle(titleFor(statusCode));
            String detail = detailFor(ex);
            if (detail != null) {
                problem.setDetail(detail);
            }
            if (problem.getInstance() == null && request instanceof ServletWebRequest servlet) {
                withInstance(problem, servlet.getRequest());
            }
        }
        return super.handleExceptionInternal(ex, resolved, headers, statusCode, request);
    }

    private static @Nullable String detailFor(Exception ex) {
        return switch (ex) {
            case HttpMessageNotReadableException e -> "El cuerpo de la solicitud no es un JSON válido o tiene tipos incorrectos";
            case HttpMediaTypeNotSupportedException e -> "El tipo de contenido no es compatible; use application/json";
            case HttpMediaTypeNotAcceptableException e -> "No se puede responder en el formato solicitado; acepte application/json";
            case HttpRequestMethodNotSupportedException e -> "El método HTTP no está permitido en esta ruta";
            case NoResourceFoundException e -> "La ruta solicitada no existe";
            default -> null;
        };
    }

    private static ResponseEntity<ProblemDetail> unauthorizedResponse(String challenge, String detail,
            HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, challenge)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(withInstance(problem(HttpStatus.UNAUTHORIZED, detail), request));
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(titleFor(status));
        return problem;
    }

    /** Dónde falló: la ruta y el {@code traceId}, con el que se encuentran las líneas de log de esta petición. */
    private static ProblemDetail withInstance(ProblemDetail problem, HttpServletRequest request) {
        problem.setInstance(URI.create(request.getRequestURI()));
        String traceId = MDC.get(RequestTracingFilter.MDC_KEY);
        if (traceId != null) {
            problem.setProperty(RequestTracingFilter.MDC_KEY, traceId);
        }
        return problem;
    }

    private static ProblemDetail validationProblem(List<FieldViolation> violations) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "La solicitud tiene campos inválidos");
        problem.setProperty("errors", violations.stream()
                .sorted(Comparator.comparing(FieldViolation::field).thenComparing(FieldViolation::message))
                .toList());
        return problem;
    }

    private static String titleFor(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "Solicitud inválida";
            case 401 -> "No autenticado";
            case 403 -> "Acceso denegado";
            case 404 -> "Recurso no encontrado";
            case 405 -> "Método no permitido";
            case 406 -> "Formato de respuesta no disponible";
            case 409 -> "Conflicto con el estado actual";
            case 415 -> "Tipo de contenido no compatible";
            case 422 -> "Regla de negocio incumplida";
            case 500 -> "Error interno";
            default -> {
                HttpStatus known = HttpStatus.resolve(status.value());
                yield known != null ? known.getReasonPhrase() : "Error";
            }
        };
    }

    private static FieldViolation toViolation(FieldError error) {
        return new FieldViolation(error.getField(), error.getDefaultMessage());
    }

    private static Stream<FieldViolation> toViolations(ParameterValidationResult result) {
        if (result instanceof ParameterErrors errors) {
            return errors.getFieldErrors().stream().map(GlobalExceptionHandler::toViolation);
        }
        String parameter = result.getMethodParameter().getParameterName();
        String field = parameter != null ? parameter : "parámetro";
        return result.getResolvableErrors().stream()
                .map(error -> new FieldViolation(field, error.getDefaultMessage()));
    }
}
