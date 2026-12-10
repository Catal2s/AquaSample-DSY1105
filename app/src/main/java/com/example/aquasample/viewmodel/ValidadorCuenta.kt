package com.example.aquasample.viewmodel

/**
 * Validaciones de las pantallas de cuentas, con las mismas reglas del backend de usuarios
 * (docs/API_USUARIOS.md, "Validaciones de los campos"). Así el error se ve antes de enviar.
 *
 * No depende de Compose ni de Android: cada función recibe texto y devuelve el mensaje
 * de error, o null si el valor es válido. Lo usan todos los ViewModels de cuentas.
 */
object ValidadorCuenta {

    private val NOMBRE_USUARIO = Regex("^[A-Za-z0-9._-]+$")
    private val CORREO = Regex("^.+@.+\\..+$")
    private val CODIGO = Regex("^\\d{6}$")

    fun nombreUsuario(valor: String): String? {
        val v = valor.trim()
        return when {
            v.isEmpty() -> "El nombre de usuario es obligatorio"
            v.length !in 3..30 -> "El nombre de usuario debe tener entre 3 y 30 caracteres"
            !NOMBRE_USUARIO.matches(v) ->
                "El nombre de usuario solo puede tener letras, números, punto, guion y guion bajo, sin espacios"
            else -> null
        }
    }

    fun nombreCompleto(valor: String): String? {
        val v = valor.trim()
        return when {
            v.isEmpty() -> "El nombre completo es obligatorio"
            v.length !in 3..80 -> "El nombre completo debe tener entre 3 y 80 caracteres"
            else -> null
        }
    }

    fun correo(valor: String): String? {
        val v = valor.trim()
        return when {
            v.isEmpty() -> "El correo es obligatorio"
            v.length > 120 -> "El correo no puede superar 120 caracteres"
            !CORREO.matches(v) -> "El correo no tiene un formato válido"
            else -> null
        }
    }

    /** Regla de una clave nueva (registro, restablecer y cambiar clave). El login no la usa. */
    fun claveNueva(valor: String): String? = when {
        valor.isEmpty() -> "La clave es obligatoria"
        valor.length !in 8..64 -> "La clave debe tener entre 8 y 64 caracteres"
        valor.none { it.isLetter() } -> "La clave debe tener al menos una letra"
        valor.none { it in '0'..'9' } -> "La clave debe tener al menos un número"
        else -> null
    }

    /** La confirmación solo se valida en la app (el backend no la recibe). */
    fun confirmacion(clave: String, confirmacion: String): String? = when {
        confirmacion.isEmpty() -> "Repite la clave"
        confirmacion != clave -> "Las claves no coinciden"
        else -> null
    }

    fun codigo(valor: String): String? =
        if (CODIGO.matches(valor.trim())) null else "El código debe tener 6 dígitos"

    /** Campo que solo no puede ir vacío (login y clave actual). */
    fun obligatorio(valor: String, mensaje: String): String? = if (valor.isBlank()) mensaje else null
}
