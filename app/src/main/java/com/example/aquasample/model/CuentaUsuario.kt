package com.example.aquasample.model

/**
 * Cuenta completa de un usuario, como la entrega el microservicio de usuarios.
 * La usan el perfil y la administración (necesitan el id numérico y si está activa).
 */
data class CuentaUsuario(
    /** Id numérico: se usa en las rutas de administración (/api/usuarios/{id}). */
    val id: Long,
    /** U1, U2...: el operadorId de las muestras. */
    val codigo: String,
    val nombreUsuario: String,
    val nombreCompleto: String,
    val correo: String,
    val rol: Rol,
    /** false = bloqueada. */
    val activo: Boolean,
    val creadoEn: String = "",
    val actualizadoEn: String = ""
) {
    /** Permisos según el perfil del rol (los mismos que envía el backend). */
    val permisos: Set<Accion> get() = rol.perfil.permisos

    /** Datos de la cuenta que se guardan en la sesión. */
    fun aUsuario() = Usuario(id = codigo, nombre = nombreCompleto, usuario = nombreUsuario, rol = rol, correo = correo)
}
