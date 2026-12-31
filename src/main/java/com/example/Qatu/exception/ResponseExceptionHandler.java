package com.example.Qatu.exception;

import lombok.extern.slf4j.Slf4j;

// import org.apache.hc.client5.http.auth.InvalidCredentialsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;


@RestControllerAdvice
@Slf4j
public class ResponseExceptionHandler {
    public static final String ERROR_TYPE_PROPERTY = "errorType";

    // SQLState: restricción única violada (PostgreSQL y H2)
    private static final String DUPLICADO = "23505";
    // SQLState: texto que PostgreSQL no puede guardar, como el carácter nulo
    private static final String CARACTER_NO_VALIDO = "22021";

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidationErrors(
            MethodArgumentNotValidException ex, WebRequest request) {

        Map<String, String> errores = new HashMap<>();

        ex.getBindingResult().getAllErrors().forEach(error -> {
            String campo = error instanceof FieldError fieldError
                    ? fieldError.getField()
                    : error.getObjectName();
            String mensaje = error.getDefaultMessage();
            errores.put(campo, mensaje);
        });

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Uno o más campos tienen errores de validación");

        pd.setTitle("Error de validación");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "ValidationError");
        pd.setProperty("campos", errores); // ← aquí van los errores por campo

        return pd;
    }

    @ExceptionHandler(ModelNotFoundException.class)
    public ProblemDetail handleModelNotFoundException(ModelNotFoundException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Model Not Found");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "ModelNotFound");
        return pd;
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgumentException(IllegalArgumentException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        pd.setTitle("Bad Request");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "InvalidArgument");
        return pd;
    }

    @ExceptionHandler(ArithmeticException.class)
    public ProblemDetail handleArithmeticException(ArithmeticException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_ACCEPTABLE, ex.getMessage());
        pd.setTitle("Arithmetic Error");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "MathError");
        return pd;
    }

    // Dato único repetido detectado antes de guardar
    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicateResource(DuplicateResourceException ex, WebRequest request) {
        return crearConflicto(ex.getMessage(), request);
    }

    // Respaldo: dos registros simultáneos pueden pasar la comprobación previa
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex, WebRequest request) {
        if (tieneSqlState(ex, DUPLICADO)) {
            return crearConflicto("Uno de los datos enviados ya está registrado", request);
        }
        return handleGeneralException(ex, request);
    }

    // JSON mal formado o con valores de un tipo incorrecto
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleNotReadable(HttpMessageNotReadableException ex, WebRequest request) {
        return crearSolicitudInvalida(
                "El cuerpo de la solicitud no es válido. Revisa el formato y los valores enviados",
                request);
    }

    // Parámetro de la URL con un tipo incorrecto (p. ej. ?estado=XXX)
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, WebRequest request) {
        return crearSolicitudInvalida(
                "El valor del parámetro '" + ex.getName() + "' no es válido", request);
    }

    // Ruta inexistente, método no permitido o tipo de contenido no admitido
    @ExceptionHandler({
            NoResourceFoundException.class,
            HttpRequestMethodNotSupportedException.class,
            HttpMediaTypeNotSupportedException.class })
    public ResponseEntity<ProblemDetail> handleHttpError(Exception ex, WebRequest request) {
        ErrorResponse error = (ErrorResponse) ex;
        String detalle = switch (error.getStatusCode().value()) {
            case 404 -> "La ruta solicitada no existe";
            case 405 -> "El método HTTP no está permitido en esta ruta";
            default -> "El tipo de contenido no es compatible. Envía JSON";
        };
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(error.getStatusCode(), detalle);
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "HttpError");
        return ResponseEntity.status(error.getStatusCode())
                .headers(error.getHeaders())
                .body(pd);
    }

    // Sin sesión válida. Lo envía JwtAuthenticationEntryPoint
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex, WebRequest request) {
        // JwtRequestFilter deja aquí el motivo cuando la cuenta está bloqueada
        Object motivo = request.getAttribute("msg", RequestAttributes.SCOPE_REQUEST);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                motivo != null ? motivo.toString()
                        : "Sesión no válida o vencida. Inicia sesión de nuevo");
        pd.setTitle("Unauthorized");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "AuthError");
        return pd;
    }

    // Sesión válida pero con un rol sin permiso. Lo envía JwtAccessDeniedHandler
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "No tienes permiso para acceder a este recurso");
        pd.setTitle("Forbidden");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "AccessDenied");
        return pd;
    }

    @ExceptionHandler(ForbiddenOperationException.class)
    public ProblemDetail handleForbiddenOperation(ForbiddenOperationException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("Forbidden");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "ForbiddenOperation");
        return pd;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex, WebRequest request) {
        if (tieneSqlState(ex, CARACTER_NO_VALIDO)) {
            return crearSolicitudInvalida("El texto enviado contiene caracteres no válidos", request);
        }
        // El detalle queda solo en el log: puede contener SQL, clases o datos internos
        log.error("Error no controlado en {}", request.getDescription(false), ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Ocurrió un error interno. Inténtalo de nuevo más tarde");
        pd.setTitle("Internal Server Error");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "UnexpectedError");
        return pd;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentialsException(InvalidCredentialsException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        pd.setTitle("Invalid Credentials");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "AuthError");
        return pd;
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    public ResponseEntity<ProblemDetail> handleTooManyAttempts(
            TooManyAttemptsException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.TOO_MANY_REQUESTS, ex.getMessage());
        pd.setTitle("Too Many Requests");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "TooManyAttempts");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getEspera().toSeconds() + 1))
                .body(pd);
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ProblemDetail handleServicioNoDisponible(
            ServicioNoDisponibleException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        pd.setTitle("Service Unavailable");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "ServiceUnavailable");
        return pd;
    }

    @ExceptionHandler(UserDisabledException.class)
    public ProblemDetail handleUserDisabledException(UserDisabledException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("User Disabled");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "AuthError");
        return pd;
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ProblemDetail handlePasswordMismatch(
            PasswordMismatchException ex, WebRequest request) {

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());

        pd.setTitle("Password Mismatch");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "ValidationError");
        return pd;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean tieneSqlState(Throwable ex, String estado) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && estado.equals(sql.getSQLState())) {
                return true;
            }
        }
        return false;
    }

    private ProblemDetail crearConflicto(String detalle, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detalle);
        pd.setTitle("Conflict");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "DuplicateResource");
        return pd;
    }

    private ProblemDetail crearSolicitudInvalida(String detalle, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detalle);
        pd.setTitle("Bad Request");
        pd.setType(URI.create(request.getDescription(false)));
        pd.setProperty(ERROR_TYPE_PROPERTY, "InvalidRequest");
        return pd;
    }
}
