package com.example.aquasample.data.remote.usuarios

/*
 * DTOs del microservicio de usuarios. Tienen los mismos nombres y campos que el backend
 * (backend-usuarios/.../dto) y que docs/API_USUARIOS.md.
 * Las respuestas tienen campos opcionales porque Gson puede dejar null aunque Kotlin no lo permita.
 */

// ---------- Solicitudes ----------

/** POST /api/auth/login. `usuario` puede ser el nombre de usuario o el correo. */
data class LoginRequest(val usuario: String, val clave: String)

/** POST /api/auth/registro. La cuenta siempre queda como OPERADOR. */
data class RegistroRequest(
    val nombreUsuario: String,
    val nombreCompleto: String,
    val correo: String,
    val clave: String
)

/** POST /api/auth/recuperar */
data class RecuperarRequest(val correo: String)

/** POST /api/auth/restablecer */
data class RestablecerRequest(val correo: String, val codigo: String, val nuevaClave: String)

/** PUT /api/usuarios/me */
data class PerfilRequest(val nombreCompleto: String, val correo: String)

/** POST /api/usuarios/me/clave */
data class CambioClaveRequest(val claveActual: String, val nuevaClave: String)

/** PATCH /api/usuarios/{id}/rol. `rol` es OPERADOR, SUPERVISOR, ANALISTA o ADMINISTRADOR. */
data class CambioRolRequest(val rol: String)

/** PATCH /api/usuarios/{id}/activo. false bloquea la cuenta. */
data class CambioActivoRequest(val activo: Boolean)

// ---------- Respuestas ----------

/** Objeto Usuario. Nunca trae la clave. */
data class UsuarioResponse(
    /** Id numérico: se usa en las rutas de administración. */
    val id: Long? = null,
    /** U1, U2...: es el operadorId de las muestras. */
    val codigo: String? = null,
    val nombreUsuario: String? = null,
    val nombreCompleto: String? = null,
    val correo: String? = null,
    val rol: String? = null,
    val rolNombre: String? = null,
    val activo: Boolean? = null,
    val permisos: List<String>? = null,
    val pantallaInicial: String? = null,
    val creadoEn: String? = null,
    val actualizadoEn: String? = null
)

/** Respuesta del login. `expiraEn` es el vencimiento del token en UTC con Z (2026-12-10T06:59:20Z). */
data class LoginResponse(
    val token: String? = null,
    val tipo: String? = null,
    val expiraEn: String? = null,
    val usuario: UsuarioResponse? = null
)

/** GET /api/usuarios/nombres: solo el código y el nombre, sin datos de la cuenta. */
data class NombreUsuarioResponse(
    /** U1, U2...: es el operadorId de las muestras. */
    val codigo: String? = null,
    val nombreCompleto: String? = null
)

/** Respuesta de recuperar. `codigo` solo viene en modo demostración. */
data class RecuperarResponse(
    val mensaje: String? = null,
    val minutosVigencia: Int? = null,
    val codigo: String? = null
)

/** Respuesta con solo un mensaje (restablecer y cambiar clave). */
data class MensajeResponse(val mensaje: String? = null)

/** GET /api/roles */
data class RolResponse(
    val rol: String? = null,
    val nombre: String? = null,
    val descripcion: String? = null,
    val pantallaInicial: String? = null,
    val permisos: List<String>? = null
)

/**
 * Formato de error, igual en los dos microservicios. En los errores 400 de validación
 * cada mensaje parte con el nombre del campo: "clave: La clave debe tener ...".
 */
data class ErrorResponse(
    val status: Int? = null,
    val error: String? = null,
    val mensajes: List<String>? = null,
    val fecha: String? = null
)
