package com.aquasample.usuarios.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/**
 * Base comun de todas las excepciones propias del microservicio.
 * Polimorfismo: cada subclase dice su codigo HTTP, asi el manejador de errores
 * tiene un solo metodo para todas y no necesita un if por tipo.
 */
public abstract class UsuariosException extends RuntimeException {

    protected UsuariosException(String mensaje) {
        super(mensaje);
    }

    /** Codigo HTTP con que se responde. */
    public abstract HttpStatus estadoHttp();

    /** Headers extra de la respuesta. Por defecto ninguno. */
    public HttpHeaders cabeceras() {
        return HttpHeaders.EMPTY;
    }
}
