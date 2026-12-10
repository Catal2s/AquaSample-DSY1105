package com.aquasample.usuarios.exception;

import com.aquasample.usuarios.dto.ErrorResponse;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/** Convierte las excepciones en respuestas JSON con el codigo HTTP correcto (mismo formato que el microservicio de muestras). */
@RestControllerAdvice
public class ManejadorErrores {

    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErrores.class);

    /** Todas las excepciones propias: cada una sabe su codigo HTTP (polimorfismo). */
    @ExceptionHandler(UsuariosException.class)
    public ResponseEntity<ErrorResponse> propia(UsuariosException e) {
        return respuesta(e.estadoHttp(), e.cabeceras(), List.of(e.getMessage()));
    }

    /** Errores de las anotaciones @NotBlank, @Email, @Pattern, @ClaveSegura, etc. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validacion(MethodArgumentNotValidException e) {
        List<String> mensajes = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .sorted()
                .toList();
        return respuesta(HttpStatus.BAD_REQUEST, HttpHeaders.EMPTY, mensajes);
    }

    /** Por ejemplo ?rol=JEFE o ?activo=quizas. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> parametroInvalido(MethodArgumentTypeMismatchException e) {
        return respuesta(HttpStatus.BAD_REQUEST, "El parametro " + e.getName() + " tiene un valor invalido");
    }

    /** JSON mal escrito, cuerpo vacio o un valor que no existe en el enum (por ejemplo "rol": "JEFE"). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> cuerpoInvalido(HttpMessageNotReadableException e) {
        return respuesta(HttpStatus.BAD_REQUEST, "El cuerpo de la solicitud no es valido: revisa el JSON y los valores permitidos");
    }

    /**
     * Respaldo por si dos solicitudes crean el mismo usuario o correo al mismo tiempo (409).
     * Cualquier otra restriccion de la base que falle es un error nuestro: se registra y responde 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> datoRepetido(DataIntegrityViolationException e) {
        if (e.getCause() instanceof ConstraintViolationException violacion
                && violacion.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
            return respuesta(HttpStatus.CONFLICT, "El nombre de usuario o el correo ya estan registrados");
        }
        LOG.error("Restriccion de la base no cumplida", e);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> rutaNoExiste(NoResourceFoundException e) {
        return respuesta(HttpStatus.NOT_FOUND, "La ruta no existe");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> metodoNoPermitido(HttpRequestMethodNotSupportedException e) {
        return respuesta(HttpStatus.METHOD_NOT_ALLOWED, e.getHeaders(),
                List.of("El metodo " + e.getMethod() + " no esta permitido en esta ruta"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> tipoNoSoportado(HttpMediaTypeNotSupportedException e) {
        return respuesta(HttpStatus.UNSUPPORTED_MEDIA_TYPE, e.getHeaders(),
                List.of("El Content-Type enviado no esta soportado: usa application/json"));
    }

    /**
     * Todo lo demas. Si Spring ya sabe el codigo se respeta;
     * si no, es un error nuestro: se registra en el log y responde 500 sin mostrar detalles.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> inesperado(Exception e) {
        if (e instanceof org.springframework.web.ErrorResponse conocido) {
            return respuesta(conocido.getStatusCode(), conocido.getHeaders(),
                    List.of("No se pudo procesar la solicitud"));
        }
        LOG.error("Error inesperado", e);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");
    }

    private ResponseEntity<ErrorResponse> respuesta(HttpStatus status, String mensaje) {
        return respuesta(status, HttpHeaders.EMPTY, List.of(mensaje));
    }

    private ResponseEntity<ErrorResponse> respuesta(HttpStatusCode codigo, HttpHeaders headers, List<String> mensajes) {
        HttpStatus status = HttpStatus.resolve(codigo.value());
        String error = status == null ? "Error" : status.getReasonPhrase();
        return ResponseEntity.status(codigo)
                .headers(headers)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ErrorResponse.de(codigo.value(), error, mensajes));
    }
}
