package com.aquasample.usuarios.exception;

/** La cuenta esta bloqueada (activo = false). Hereda el 403 de AccesoDenegadoException. */
public class CuentaBloqueadaException extends AccesoDenegadoException {

    public CuentaBloqueadaException() {
        super("Tu cuenta esta bloqueada. Contacta a un administrador");
    }
}
