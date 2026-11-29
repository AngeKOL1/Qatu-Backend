package com.example.Qatu.exception;

import lombok.extern.slf4j.Slf4j;

// import org.apache.hc.client5.http.auth.InvalidCredentialsException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;


@RestControllerAdvice
@Slf4j
public class ResponseExceptionHandler {
    public static final String ERROR_TYPE_PROPERTY = "errorType";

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
        if (esDuplicado(ex)) {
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

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleGeneralException(Exception ex, WebRequest request) {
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
        pd.setProperty(ERROR_TYPE_PROPERTY, "AuthError");
        return pd;
    }

    @ExceptionHandler(UserDisabledException.class)
    public ProblemDetail handleUserDisabledException(UserDisabledException ex, WebRequest request) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage());
        pd.setTitle("User Disabled");
        pd.setProperty(ERROR_TYPE_PROPERTY, "AuthError");
        return pd;
    }

    @ExceptionHandler(PasswordMismatchException.class)
    public ProblemDetail handlePasswordMismatch(
            PasswordMismatchException ex, WebRequest request) {

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, ex.getMessage());

        pd.setTitle("Password Mismatch");
        pd.setProperty(ERROR_TYPE_PROPERTY, "ValidationError");
        return pd;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    // SQLState 23505 = violación de restricción única (PostgreSQL y H2)
    private boolean esDuplicado(Throwable ex) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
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
