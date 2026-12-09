package com.aquasample.usuarios.exception;

import org.springframework.http.HttpStatus;

/** El usuario esta identificado pero su rol no tiene el permiso (responde 403). */
public class AccesoDenegadoException extends UsuariosException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.FORBIDDEN;
    }
}
