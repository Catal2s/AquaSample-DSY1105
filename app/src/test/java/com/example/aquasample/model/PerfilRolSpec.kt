package com.example.aquasample.model

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe

/**
 * Permisos de cada perfil. Deben ser los mismos del backend de usuarios
 * (tabla de roles en docs/API_USUARIOS.md).
 */
class PerfilRolSpec : StringSpec({

    "el operador registra y consulta, pero no revisa, no elimina ni exporta" {
        val perfil = Rol.OPERADOR.perfil
        perfil.permisos shouldBe setOf(
            Accion.REGISTRAR_MUESTRA, Accion.CONSULTAR_HISTORIAL, Accion.EDITAR_PERFIL
        )
        perfil.puede(Accion.REVISAR_MUESTRA).shouldBeFalse()
        perfil.puede(Accion.ELIMINAR_MUESTRA).shouldBeFalse()
        perfil.pantallaInicial shouldBe "inicio"
        perfil.soloSusMuestras.shouldBeTrue()
    }

    "el supervisor revisa, elimina y exporta, pero no registra" {
        val perfil = Rol.SUPERVISOR.perfil
        perfil.permisos shouldBe setOf(
            Accion.REVISAR_MUESTRA, Accion.ELIMINAR_MUESTRA, Accion.CONSULTAR_HISTORIAL,
            Accion.EXPORTAR, Accion.EDITAR_PERFIL
        )
        perfil.puede(Accion.REGISTRAR_MUESTRA).shouldBeFalse()
        perfil.pantallaInicial shouldBe "bandeja"
        perfil.soloSusMuestras.shouldBeFalse()
    }

    "el analista solo consulta y exporta" {
        val perfil = Rol.ANALISTA.perfil
        perfil.permisos shouldBe setOf(Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR, Accion.EDITAR_PERFIL)
        perfil.pantallaInicial shouldBe "dashboard"
        perfil.soloSusMuestras.shouldBeFalse()
    }

    "el administrador gestiona usuarios, pero no registra ni revisa muestras" {
        val perfil = Rol.ADMINISTRADOR.perfil
        perfil.permisos shouldBe setOf(
            Accion.GESTIONAR_USUARIOS, Accion.CONSULTAR_HISTORIAL, Accion.EXPORTAR, Accion.EDITAR_PERFIL
        )
        perfil.puede(Accion.REGISTRAR_MUESTRA).shouldBeFalse()
        perfil.puede(Accion.REVISAR_MUESTRA).shouldBeFalse()
        perfil.pantallaInicial shouldBe "administracion"
    }

    "todos heredan el permiso común de editar su perfil" {
        Rol.entries.forEach { it.perfil.puede(Accion.EDITAR_PERFIL).shouldBeTrue() }
    }

    "solo el administrador puede gestionar usuarios" {
        Rol.entries.filter { it.perfil.puede(Accion.GESTIONAR_USUARIOS) } shouldBe listOf(Rol.ADMINISTRADOR)
    }

    "cada rol tiene un perfil distinto con descripción" {
        Rol.entries.map { it.perfil }.toSet().size shouldBe 4
        Rol.entries.forEach { it.perfil.descripcion.isNotBlank().shouldBeTrue() }
    }

    "el rol se lee desde el texto del backend" {
        Rol.desde("SUPERVISOR") shouldBe Rol.SUPERVISOR
        Rol.desde(" administrador ") shouldBe Rol.ADMINISTRADOR
        Rol.desde("JEFE").shouldBeNull()
        Rol.desde(null).shouldBeNull()
    }
})
