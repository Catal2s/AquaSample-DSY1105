package com.example.aquasample.data

/**
 * Resultado de una llamada al microservicio de usuarios.
 * Los ViewModels no ven excepciones ni códigos HTTP sueltos: solo Exito o Fallo.
 */
sealed interface ResultadoUsuarios<out T> {

    data class Exito<T>(val valor: T) : ResultadoUsuarios<T>

    /**
     * @property status código HTTP (400, 401, 403, 404, 409...). null si el servidor no respondió.
     * @property mensajes los `mensajes[]` del backend, o un mensaje de la app si no hubo respuesta.
     * @property sesionCerrada true si el error cerró la sesión (401 o cuenta bloqueada): hay que volver al login.
     */
    data class Fallo(
        val status: Int?,
        val mensajes: List<String>,
        val sesionCerrada: Boolean = false
    ) : ResultadoUsuarios<Nothing> {

        val sinConexion: Boolean get() = status == null

        /** Todos los mensajes, uno por línea. */
        val mensaje: String get() = mensajes.joinToString("\n")

        /**
         * Errores de validación (400) separados por campo: "clave: La clave debe..." queda
         * como clave → "La clave debe...". Si un campo tiene varios, van uno por línea.
         */
        val erroresPorCampo: Map<String, String>
            get() = mensajes.mapNotNull(::separarCampo)
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, textos) -> textos.joinToString("\n") }

        /** Mensajes que no son de un campo (por ejemplo "El nombre de usuario ya existe"). */
        val mensajesGenerales: List<String>
            get() = mensajes.filter { separarCampo(it) == null }

        companion object {
            /** "campo: mensaje", con el nombre del campo sin espacios. */
            private val CAMPO = Regex("""^([A-Za-z]+): (.+)$""")

            /** "clave: La clave..." → ("clave", "La clave..."). null si el mensaje no es de un campo. */
            fun separarCampo(mensaje: String): Pair<String, String>? =
                CAMPO.matchEntire(mensaje)?.destructured?.let { (campo, texto) -> campo to texto }
        }
    }
}
