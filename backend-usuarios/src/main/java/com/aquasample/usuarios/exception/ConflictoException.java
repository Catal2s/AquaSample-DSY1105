package com.aquasample.usuarios.exception;

import org.springframework.http.HttpStatus;

/** La operacion choca con el estado actual: dato repetido o regla del administrador (responde 409). */
public class ConflictoException extends UsuariosException {

    public ConflictoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.CONFLICT;
    }
}
