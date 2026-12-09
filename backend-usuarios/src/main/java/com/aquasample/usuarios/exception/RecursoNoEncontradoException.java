package com.aquasample.usuarios.exception;

import org.springframework.http.HttpStatus;

/** No existe el usuario pedido (responde 404). */
public class RecursoNoEncontradoException extends UsuariosException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public HttpStatus estadoHttp() {
        return HttpStatus.NOT_FOUND;
    }
}
