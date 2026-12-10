package com.aquasample.usuarios.security;

import com.aquasample.usuarios.model.Rol;

/** Lo que viene dentro de un token valido: quien hizo la solicitud. */
public record SesionUsuario(Long id, String codigo, String nombreUsuario, Rol rol) {
}
