package com.example.aquasample.data

import com.example.aquasample.data.local.MuestraDao
import com.example.aquasample.model.EstadoRevision
import com.example.aquasample.model.Rol
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

/**
 * Comprueba que cada cambio local programa el reintento con WorkManager,
 * sin necesitar Android ni un teléfono.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MuestraRepositoryProgramadorTest : StringSpec({

    fun repositorio(programar: () -> Unit): MuestraRepository =
        MuestraRepository(
            dao = mockk<MuestraDao>(relaxed = true),
            alcance = CoroutineScope(UnconfinedTestDispatcher()),
            programarSincronizacion = programar
        )

    "guardar programa el reintento" {
        runTest {
            var veces = 0
            val repo = repositorio { veces++ }

            repo.guardar(DatosFicticios.muestrasEjemplo.first())

            veces shouldBe 1
        }
    }

    "actualizar el estado programa el reintento" {
        runTest {
            var veces = 0
            val repo = repositorio { veces++ }

            repo.actualizarEstado(2, EstadoRevision.OBSERVADO, "Recontar")

            veces shouldBe 1
        }
    }

    "eliminar programa el reintento" {
        runTest {
            var veces = 0
            val repo = repositorio { veces++ }

            repo.eliminar(5, Rol.SUPERVISOR)

            veces shouldBe 1
        }
    }
})