package com.aquasample.usuarios.util;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Un solo criterio para las fechas del servicio: se guardan y se envian en UTC.
 *
 * La base guarda LocalDateTime (sin zona) con la hora UTC, y la API responde
 * ISO-8601 con Z (2026-12-10T06:59:20Z). Asi la app no depende de la zona
 * horaria del servidor ni del telefono.
 */
public final class Fechas {

    public static final ZoneOffset ZONA = ZoneOffset.UTC;

    /** Formato JSON de expiraEn, creadoEn y actualizadoEn (sin fracciones de segundo). */
    public static final String FORMATO_JSON = "yyyy-MM-dd'T'HH:mm:ssX";

    private Fechas() {
    }

    /** Hora actual en UTC, para guardar en la base. */
    public static LocalDateTime ahora(Clock reloj) {
        return LocalDateTime.ofInstant(reloj.instant(), ZONA);
    }

    /** Fecha guardada (UTC) como instante, para la respuesta JSON. */
    public static Instant instante(LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZONA);
    }
}
