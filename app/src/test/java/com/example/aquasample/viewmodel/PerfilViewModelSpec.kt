package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.DatosSesionPrueba.cuenta
import com.example.aquasample.data.sesion.DatosSesionPrueba.sesion
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Accion
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModelSpec : StringSpec({

    lateinit var repositorio: UsuariosRepository
    lateinit var sesionRepo: SesionRepository
    val miCuenta = cuenta(1, rol = Rol.OPERADOR)

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repositorio = mockk()
        sesionRepo = mockk()
        every { sesionRepo.sesion } returns MutableStateFlow<Sesion?>(sesion(Rol.OPERADOR, "U1"))
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Exito(miCuenta)
    }

    afterTest { Dispatchers.resetMain() }

    fun nuevo() = PerfilViewModel(repositorio, sesionRepo)

    "al abrir trae el perfil del servidor con su rol y permisos" {
        val e = nuevo().uiState.value
        e.cuenta shouldBe miCuenta
        e.cuenta?.permisos shouldBe setOf(Accion.REGISTRAR_MUESTRA, Accion.CONSULTAR_HISTORIAL, Accion.EDITAR_PERFIL)
        e.nombreCompleto shouldBe "Usuario Demo 1"
        e.correo shouldBe "operador1@aquasample.test"
        e.cargando.shouldBeFalse()
    }

    "sin conexión muestra los datos de la sesión guardada y el error" {
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Fallo(null, listOf(UsuariosRepository.SIN_CONEXION))
        val e = nuevo().uiState.value
        e.cuenta.shouldBeNull()
        e.nombreCompleto shouldBe "Usuario Demo 1"
        e.error shouldBe "No se pudo conectar con el servidor de usuarios"
    }

    "sin sesión el formulario parte vacío" {
        every { sesionRepo.sesion } returns MutableStateFlow(null)
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Fallo(401, listOf("Falta el token"), sesionCerrada = true)
        val e = nuevo().uiState.value
        e.nombreCompleto shouldBe ""
        e.error shouldBe "Falta el token"
    }

    // ---------- Editar ----------

    "valida nombre y correo antes de guardar" {
        val vm = nuevo()
        vm.onNombreCompletoChange("A")
        vm.onCorreoChange("sin-arroba")
        vm.guardarPerfil()
        vm.uiState.value.errores shouldBe mapOf(
            CampoCuenta.NOMBRE_COMPLETO to "El nombre completo debe tener entre 3 y 80 caracteres",
            CampoCuenta.CORREO to "El correo no tiene un formato válido"
        )
        coVerify(exactly = 0) { repositorio.actualizarPerfil(any(), any()) }
    }

    "guardar el perfil actualiza la cuenta y avisa" {
        val editada = miCuenta.copy(nombreCompleto = "Operador Demo Uno")
        coEvery { repositorio.actualizarPerfil("Operador Demo Uno", "operador1@aquasample.test") } returns ResultadoUsuarios.Exito(editada)
        val vm = nuevo()
        vm.onNombreCompletoChange("Operador Demo Uno")
        vm.guardarPerfil()

        vm.uiState.value.cuenta shouldBe editada
        vm.uiState.value.mensaje shouldBe "Perfil actualizado"
        vm.uiState.value.guardando.shouldBeFalse()
        vm.mensajeMostrado()
        vm.uiState.value.mensaje.shouldBeNull()
    }

    "correo de otra cuenta (409): mensaje general" {
        coEvery { repositorio.actualizarPerfil(any(), any()) } returns ResultadoUsuarios.Fallo(409, listOf("El correo ya esta registrado"))
        val vm = nuevo()
        vm.onCorreoChange("operador2@aquasample.test")
        vm.guardarPerfil()
        vm.uiState.value.error shouldBe "El correo ya esta registrado"
    }

    "error 400 del servidor al editar queda bajo el campo" {
        coEvery { repositorio.actualizarPerfil(any(), any()) } returns
            ResultadoUsuarios.Fallo(400, listOf("correo: El correo no puede superar 120 caracteres"))
        val vm = nuevo()
        vm.guardarPerfil()
        vm.uiState.value.errores shouldBe mapOf(CampoCuenta.CORREO to "El correo no puede superar 120 caracteres")
    }

    // ---------- Cambiar clave ----------

    "valida clave actual, nueva y confirmación" {
        val vm = nuevo()
        vm.onNuevaClaveChange("abcdefgh")
        vm.cambiarClave()
        vm.uiState.value.errores shouldBe mapOf(
            CampoCuenta.CLAVE_ACTUAL to "Ingresa tu clave actual",
            CampoCuenta.CLAVE to "La clave debe tener al menos un número",
            CampoCuenta.CONFIRMACION to "Repite la clave"
        )
        coVerify(exactly = 0) { repositorio.cambiarClave(any(), any()) }
    }

    "cambiar la clave: avisa y borra los campos" {
        coEvery { repositorio.cambiarClave("1234", "NuevaClave2026") } returns ResultadoUsuarios.Exito("La clave se cambio correctamente")
        val vm = nuevo()
        vm.onClaveActualChange("1234")
        vm.onNuevaClaveChange("NuevaClave2026")
        vm.onConfirmacionChange("NuevaClave2026")
        vm.cambiarClave()

        val e = vm.uiState.value
        e.mensaje shouldBe "La clave se cambio correctamente"
        e.claveActual shouldBe ""
        e.nuevaClave shouldBe ""
        e.confirmacion shouldBe ""
        e.cambiandoClave.shouldBeFalse()
    }

    "clave actual incorrecta (400): mensaje general y la sesión sigue" {
        coEvery { repositorio.cambiarClave(any(), any()) } returns ResultadoUsuarios.Fallo(400, listOf("La clave actual no es correcta"))
        val vm = nuevo()
        vm.onClaveActualChange("mala")
        vm.onNuevaClaveChange("NuevaClave2026")
        vm.onConfirmacionChange("NuevaClave2026")
        vm.cambiarClave()
        vm.uiState.value.error shouldBe "La clave actual no es correcta"

        vm.onClaveActualChange("1234")
        vm.uiState.value.error.shouldBeNull()
    }

    "sesión vencida (401) al cambiar la clave: muestra el mensaje (la app vuelve al login)" {
        coEvery { repositorio.cambiarClave(any(), any()) } returns
            ResultadoUsuarios.Fallo(401, listOf("El token no es valido o ya vencio. Inicia sesion de nuevo"), sesionCerrada = true)
        val vm = nuevo()
        vm.onClaveActualChange("1234")
        vm.onNuevaClaveChange("NuevaClave2026")
        vm.onConfirmacionChange("NuevaClave2026")
        vm.cambiarClave()
        vm.uiState.value.error shouldBe "El token no es valido o ya vencio. Inicia sesion de nuevo"
    }

    "reintentar la carga" {
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Fallo(null, listOf(UsuariosRepository.SIN_CONEXION))
        val vm = nuevo()
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Exito(miCuenta)
        vm.cargar()
        vm.uiState.value.cuenta shouldBe miCuenta
        vm.uiState.value.error.shouldBeNull()
    }
})
