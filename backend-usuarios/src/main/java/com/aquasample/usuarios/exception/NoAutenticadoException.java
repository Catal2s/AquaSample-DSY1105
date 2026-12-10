package com.aquasample.usuarios.exception;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

/** Falta el token, es invalido, vencio o su cuenta ya no existe (responde 401). */
public class NoAutenticadoException extends UsuariosException {

    public NoAutenticadoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.UNAUTHORIZED;
    }

    /** El estandar HTTP pide indicar que esquema de autenticacion se espera. */
    @Override
    public HttpHeaders cabeceras() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return headers;
    }
}
