package com.example.aquasample.data.sesion

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Cuándo vence la sesión, en milisegundos, a partir de `expiraEn` del login.
 *
 * El servidor envía `expiraEn` en ISO-8601 UTC con Z (`2026-12-10T06:59:20Z`): es un
 * instante exacto, así que no depende de la zona horaria del teléfono ni del servidor.
 * Es la única fuente del vencimiento. La app no lee el contenido del token: lo trata como
 * un texto opaco y el servidor es quien lo valida en cada solicitud.
 */
object VencimientoToken {

    private const val FORMATO = "yyyy-MM-dd'T'HH:mm:ss'Z'"

    /** Milisegundos desde 1970 (UTC), o null si falta o no tiene el formato del contrato. */
    fun desdeExpiraEn(expiraEn: String?): Long? {
        val texto = expiraEn?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val formato = SimpleDateFormat(FORMATO, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }
        val posicion = ParsePosition(0)
        val fecha = formato.parse(texto, posicion) ?: return null
        // Debe leerse el texto completo: "2026-12-10T06:59:20Zabc" no es válido.
        return if (posicion.index == texto.length) fecha.time else null
    }
}
