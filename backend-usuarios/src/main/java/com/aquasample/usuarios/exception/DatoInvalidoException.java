package com.aquasample.usuarios.exception;

import org.springframework.http.HttpStatus;

/** Un dato enviado no es valido (responde 400). */
public class DatoInvalidoException extends UsuariosException {

    public DatoInvalidoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.BAD_REQUEST;
    }
}
