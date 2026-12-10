package com.aquasample.usuarios.exception;

import org.springframework.http.HttpStatus;

/**
 * Usuario o clave incorrectos en el login (responde 401).
 * El mensaje es el mismo en ambos casos para no revelar que cuentas existen.
 */
public class CredencialesInvalidasException extends UsuariosException {

    public CredencialesInvalidasException() {
        super("Usuario o clave incorrectos");
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.UNAUTHORIZED;
    }
}
