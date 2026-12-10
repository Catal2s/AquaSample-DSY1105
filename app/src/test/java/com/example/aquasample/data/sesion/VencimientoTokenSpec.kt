package com.example.aquasample.data.sesion

import com.example.aquasample.data.sesion.DatosSesionPrueba.EXP_SEGUNDOS
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import java.util.TimeZone

/** El vencimiento sale solo de expiraEn (UTC con Z), sin depender de la zona horaria del teléfono. */
class VencimientoTokenSpec : StringSpec({

    "lee expiraEn en UTC con Z como milisegundos" {
        VencimientoToken.desdeExpiraEn("2026-12-10T06:59:20Z") shouldBe EXP_SEGUNDOS * 1000
        VencimientoToken.desdeExpiraEn("1970-01-01T00:00:00Z") shouldBe 0L
        VencimientoToken.desdeExpiraEn(" 2026-12-10T06:59:20Z ") shouldBe EXP_SEGUNDOS * 1000
    }

    "da el mismo instante con cualquier zona horaria en el teléfono" {
        val original = TimeZone.getDefault()
        try {
            for (zona in listOf("UTC", "America/Santiago", "Asia/Tokyo")) {
                TimeZone.setDefault(TimeZone.getTimeZone(zona))
                VencimientoToken.desdeExpiraEn("2026-12-10T06:59:20Z") shouldBe EXP_SEGUNDOS * 1000
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    "sin la Z (hora sin zona) no se acepta: sería ambigua" {
        VencimientoToken.desdeExpiraEn("2026-12-10T06:59:20").shouldBeNull()
    }

    "otros formatos, textos sobrantes o fechas imposibles no se aceptan" {
        listOf(
            "2026-12-10T06:59:20.123Z",
            "2026-12-10T06:59:20+00:00",
            "2026-12-10T06:59:20Zabc",
            "2026-13-40T06:59:20Z",
            "2026-12-10",
            "mañana"
        ).forEach { VencimientoToken.desdeExpiraEn(it).shouldBeNull() }
    }

    "vacío o null no se puede leer" {
        VencimientoToken.desdeExpiraEn(null).shouldBeNull()
        VencimientoToken.desdeExpiraEn("  ").shouldBeNull()
    }
})
