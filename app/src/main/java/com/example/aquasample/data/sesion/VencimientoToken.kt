package com.example.aquasample.data.sesion

import com.google.gson.JsonParser
import okio.ByteString.Companion.decodeBase64
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Calcula cuándo vence un token, en milisegundos.
 *
 * `expiraEn` llega con la hora del servidor y sin zona horaria. Si el emulador está en
 * UTC y el PC en Chile, compararla con el reloj del teléfono daría 3 horas de diferencia.
 * Por eso se usa primero el campo `exp` del token, que es un instante exacto (segundos
 * desde 1970). La app no verifica la firma: eso lo hace el servidor en cada solicitud.
 */
object VencimientoToken {

    /** Duración del token según el contrato. Solo se usa si no se pudo leer nada. */
    private const val OCHO_HORAS = 8 * 60 * 60 * 1000L

    fun calcular(token: String, expiraEn: String?, ahoraMillis: Long): Long =
        desdeToken(token)
            ?: expiraEn?.let(::desdeFechaLocal)
            ?: (ahoraMillis + OCHO_HORAS)

    /** Lee `exp` de la parte central del JWT (base64url con JSON). */
    fun desdeToken(token: String): Long? {
        val partes = token.split('.')
        if (partes.size != 3) return null
        val json = partes[1].decodeBase64()?.utf8() ?: return null
        val exp = runCatching { JsonParser.parseString(json).asJsonObject.get("exp")?.asLong }.getOrNull()
        return exp?.times(1000)
    }

    /** Interpreta `expiraEn` (yyyy-MM-ddTHH:mm:ss) con la zona del teléfono. */
    fun desdeFechaLocal(expiraEn: String): Long? = try {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            .apply { isLenient = false }
            .parse(expiraEn)?.time
    } catch (e: ParseException) {
        null
    }
}
