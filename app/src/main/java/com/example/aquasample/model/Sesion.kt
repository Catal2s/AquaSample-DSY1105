package com.example.aquasample.model

/**
 * Sesión iniciada contra el microservicio de usuarios.
 *
 * @property token JWT que viaja en el header Authorization.
 * @property expiraEn fecha de vencimiento tal como la envía el servidor (yyyy-MM-ddTHH:mm:ss).
 * @property venceEnMillis el mismo vencimiento como instante (del campo exp del token),
 *   para compararlo con el reloj del teléfono sin problemas de zona horaria.
 */
data class Sesion(
    val token: String,
    val expiraEn: String,
    val venceEnMillis: Long,
    val usuario: Usuario
) {
    fun vigente(ahoraMillis: Long): Boolean = ahoraMillis < venceEnMillis
}
