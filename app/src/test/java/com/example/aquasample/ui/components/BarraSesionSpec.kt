package com.example.aquasample.ui.components

import com.example.aquasample.model.Rol
import com.example.aquasample.model.Usuario
import com.example.aquasample.ui.navigation.Rutas
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.shouldBe

/** Lo que muestra la barra superior: título, flecha de volver y la sesión (usuario y rol). */
class BarraSesionSpec : StringSpec({

    val analista = Usuario(id = "U4", nombre = "Analista Demo", usuario = "analista1", rol = Rol.ANALISTA)

    "muestra el nombre y la etiqueta del rol" {
        ReglasBarraSesion.textoUsuario(analista) shouldBe "Analista Demo · Analista de datos"
        ReglasBarraSesion.textoUsuario(analista.copy(rol = Rol.SUPERVISOR, nombre = "Supervisor Demo")) shouldBe
            "Supervisor Demo · Supervisor técnico"
    }

    "sin nombre completo usa el nombre de usuario, y si tampoco hay, el código" {
        ReglasBarraSesion.textoUsuario(analista.copy(nombre = " ")) shouldBe "analista1 · Analista de datos"
        ReglasBarraSesion.textoUsuario(analista.copy(nombre = "", usuario = "")) shouldBe "U4 · Analista de datos"
    }

    "la sesión se ve en Inicio, Bandeja, Historial y Dashboard para cualquier rol" {
        Rol.entries.forEach { rol ->
            val usuario = analista.copy(rol = rol)
            val inicio = Rutas.inicioDe(rol)
            listOf(Rutas.INICIO, Rutas.BANDEJA, Rutas.HISTORIAL, Rutas.DASHBOARD).forEach { ruta ->
                ReglasBarraSesion.muestraSesion(ruta, inicio, usuario).shouldBeTrue()
            }
        }
    }

    "el analista puede cerrar sesión desde Historial" {
        ReglasBarraSesion.muestraSesion(Rutas.HISTORIAL, Rutas.inicioDe(Rol.ANALISTA), analista).shouldBeTrue()
    }

    "también en la pantalla de inicio del rol aunque no sea una de las principales" {
        ReglasBarraSesion.muestraSesion(Rutas.ADMINISTRACION, Rutas.ADMINISTRACION, analista.copy(rol = Rol.ADMINISTRADOR))
            .shouldBeTrue()
    }

    "no se ve en el login, en el flujo de una muestra ni sin usuario" {
        ReglasBarraSesion.muestraSesion(Rutas.LOGIN, Rutas.LOGIN, analista).shouldBeFalse()
        listOf(Rutas.NUEVA_MUESTRA, Rutas.CONTEO, Rutas.RESUMEN, Rutas.DETALLE).forEach { ruta ->
            ReglasBarraSesion.muestraSesion(ruta, Rutas.INICIO, analista).shouldBeFalse()
        }
        ReglasBarraSesion.muestraSesion(Rutas.HISTORIAL, Rutas.INICIO, null).shouldBeFalse()
    }

    "flecha de volver solo en las pantallas que se abren desde otra" {
        listOf(Rutas.CONTEO, Rutas.RESUMEN, Rutas.DETALLE, Rutas.PERFIL).forEach {
            ReglasBarraSesion.conVolver(it).shouldBeTrue()
        }
        (ReglasBarraSesion.PRINCIPALES + Rutas.LOGIN + Rutas.NUEVA_MUESTRA).forEach {
            ReglasBarraSesion.conVolver(it).shouldBeFalse()
        }
    }

    "cada pantalla tiene su título" {
        ReglasBarraSesion.titulo(Rutas.HISTORIAL) shouldBe "Historial"
        ReglasBarraSesion.titulo(Rutas.BANDEJA) shouldBe "Bandeja de revisión"
        ReglasBarraSesion.titulo(Rutas.DETALLE) shouldBe "Detalle de muestra"
        ReglasBarraSesion.titulo(Rutas.PERFIL) shouldBe "Mi perfil"
        ReglasBarraSesion.titulo(Rutas.INICIO) shouldBe "AquaSample"
    }
})
