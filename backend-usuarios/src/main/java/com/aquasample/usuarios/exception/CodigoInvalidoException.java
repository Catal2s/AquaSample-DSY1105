package com.aquasample.usuarios.exception;

/** El codigo de recuperacion no es correcto, vencio o ya se uso. Hereda el 400 de DatoInvalidoException. */
public class CodigoInvalidoException extends DatoInvalidoException {

    public CodigoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
