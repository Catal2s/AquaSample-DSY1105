package com.example.aquasample.viewmodel

import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.DatosSesionPrueba.cuenta
import com.example.aquasample.data.sesion.DatosSesionPrueba.sesion
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * Login contra el microservicio de usuarios (con un repositorio falso).
 * Verifica validaciones, estados de carga y error, y la sesión restaurada al abrir la app.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelSpec : StringSpec({

    lateinit var repositorio: UsuariosRepository
    lateinit var sesionRepo: SesionRepository
    lateinit var flujo: MutableStateFlow<Sesion?>

    beforeTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        flujo = MutableStateFlow(null)
        repositorio = mockk()
        sesionRepo = mockk(relaxed = true)
        every { sesionRepo.sesion } returns flujo
        coEvery { sesionRepo.restaurar() } returns null
        coEvery { sesionRepo.cerrar() } answers { flujo.value = null }
        coEvery { repositorio.nombresGuardados() } returns emptyMap()
        coEvery { repositorio.actualizarNombres() } returns ResultadoUsuarios.Exito(emptyMap())
    }

    afterTest { Dispatchers.resetMain() }

    fun nuevo() = LoginViewModel(repositorio, sesionRepo)

    /** El login falso guarda la sesión igual que el real. */
    fun loginResponde(resultado: ResultadoUsuarios<Sesion>) {
        coEvery { repositorio.login(any(), any()) } answers {
            if (resultado is ResultadoUsuarios.Exito) flujo.value = resultado.valor
            resultado
        }
    }

    fun LoginViewModel.escribir(usuario: String, clave: String) {
        onUsuarioChange(usuario)
        onClaveChange(clave)
    }

    // ---------- Al abrir la app ----------

    "sin sesión guardada muestra el formulario y no llama al servidor" {
        val vm = nuevo()
        vm.uiState.value.restaurando.shouldBeFalse()
        vm.uiState.value.sesionIniciada.shouldBeFalse()
        coVerify(exactly = 0) { repositorio.miPerfil() }
    }

    "con sesión guardada entra directo y refresca el perfil" {
        val guardada = sesion(Rol.SUPERVISOR, "U3")
        coEvery { sesionRepo.restaurar() } answers { flujo.value = guardada; guardada }
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Exito(cuenta(3, rol = Rol.SUPERVISOR))

        val vm = nuevo()

        vm.uiState.value.usuarioActual shouldBe guardada.usuario
        vm.uiState.value.restaurando.shouldBeFalse()
        coVerify(exactly = 1) { repositorio.miPerfil() }
    }

    "con sesión guardada y sin internet sigue con la sesión" {
        val guardada = sesion(Rol.OPERADOR, "U1")
        coEvery { sesionRepo.restaurar() } answers { flujo.value = guardada; guardada }
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Fallo(null, listOf(SIN_CONEXION))

        nuevo().uiState.value.usuarioActual shouldBe guardada.usuario
    }

    // ---------- Nombres de los operadores ----------

    "al restaurar con conexión usa los nombres guardados y después los actualiza" {
        val guardada = sesion(Rol.SUPERVISOR, "U3")
        coEvery { sesionRepo.restaurar() } answers { flujo.value = guardada; guardada }
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Exito(cuenta(3, rol = Rol.SUPERVISOR))

        nuevo()

        coVerifyOrder {
            repositorio.nombresGuardados()
            repositorio.miPerfil()
            repositorio.actualizarNombres()
        }
    }

    "al restaurar sin conexión usa los nombres guardados y no los pide" {
        val guardada = sesion(Rol.OPERADOR, "U1")
        coEvery { sesionRepo.restaurar() } answers { flujo.value = guardada; guardada }
        coEvery { repositorio.miPerfil() } returns ResultadoUsuarios.Fallo(null, listOf(SIN_CONEXION))

        nuevo()

        coVerify(exactly = 1) { repositorio.nombresGuardados() }
        coVerify(exactly = 0) { repositorio.actualizarNombres() }
    }

    "sin sesión guardada no lee ni pide nombres" {
        nuevo()
        coVerify(exactly = 0) { repositorio.nombresGuardados() }
        coVerify(exactly = 0) { repositorio.actualizarNombres() }
    }

    "al iniciar sesión pide los nombres; si fallan, igual entra" {
        loginResponde(ResultadoUsuarios.Exito(sesion(Rol.OPERADOR, "U1")))
        coEvery { repositorio.actualizarNombres() } returns ResultadoUsuarios.Fallo(null, listOf(SIN_CONEXION))
        val vm = nuevo()
        vm.escribir("operador1", "1234")

        vm.iniciarSesion()

        vm.uiState.value.sesionIniciada.shouldBeTrue()
        vm.uiState.value.error.shouldBeNull()
        coVerify(exactly = 1) { repositorio.actualizarNombres() }
    }

    "si el login falla no pide los nombres" {
        loginResponde(ResultadoUsuarios.Fallo(401, listOf("Usuario o clave incorrectos")))
        val vm = nuevo()
        vm.escribir("operador1", "9999")
        vm.iniciarSesion()
        coVerify(exactly = 0) { repositorio.actualizarNombres() }
    }

    "si al refrescar el servidor responde 401, la sesión se cierra y vuelve al login" {
        val guardada = sesion(Rol.OPERADOR, "U1")
        coEvery { sesionRepo.restaurar() } answers { flujo.value = guardada; guardada }
        coEvery { repositorio.miPerfil() } answers {
            flujo.value = null // el repositorio real borra la sesión con un 401
            ResultadoUsuarios.Fallo(401, listOf("El token no es valido o ya vencio. Inicia sesion de nuevo"), sesionCerrada = true)
        }

        nuevo().uiState.value.sesionIniciada.shouldBeFalse()
    }

    // ---------- Validación ----------

    "con usuario o clave vacíos no llama al servidor y muestra un error" {
        val vm = nuevo()
        vm.iniciarSesion()
        vm.uiState.value.error shouldBe "Ingresa usuario y contraseña"

        vm.escribir("operador1", "   ")
        vm.iniciarSesion()
        vm.uiState.value.error shouldBe "Ingresa usuario y contraseña"
        coVerify(exactly = 0) { repositorio.login(any(), any()) }
    }

    "al escribir de nuevo se borra el mensaje de error" {
        val vm = nuevo()
        vm.iniciarSesion()
        vm.onUsuarioChange("o")
        vm.uiState.value.error.shouldBeNull()

        vm.iniciarSesion()
        vm.onClaveChange("1")
        vm.uiState.value.error.shouldBeNull()
    }

    // ---------- Login ----------

    "login correcto: entra con el rol del servidor y borra la clave" {
        val admin = sesion(Rol.ADMINISTRADOR, "U5")
        loginResponde(ResultadoUsuarios.Exito(admin))
        val vm = nuevo()
        vm.escribir("admin1", "1234")

        vm.iniciarSesion()

        val estado = vm.uiState.value
        estado.sesionIniciada.shouldBeTrue()
        estado.usuarioActual?.rol shouldBe Rol.ADMINISTRADOR
        estado.usuarioActual?.id shouldBe "U5"
        estado.clave shouldBe ""
        estado.cargando.shouldBeFalse()
        estado.error.shouldBeNull()
        coVerify { repositorio.login("admin1", "1234") }
    }

    "mientras espera la respuesta queda cargando y no envía dos veces" {
        val respuesta = CompletableDeferred<ResultadoUsuarios<Sesion>>()
        coEvery { repositorio.login(any(), any()) } coAnswers { respuesta.await() }
        val vm = nuevo()
        vm.escribir("operador1", "1234")

        vm.iniciarSesion()
        vm.uiState.value.cargando.shouldBeTrue()
        vm.iniciarSesion()

        respuesta.complete(ResultadoUsuarios.Fallo(401, listOf("Usuario o clave incorrectos")))
        vm.uiState.value.cargando.shouldBeFalse()
        coVerify(exactly = 1) { repositorio.login(any(), any()) }
    }

    "clave incorrecta (401): muestra el mensaje del servidor" {
        loginResponde(ResultadoUsuarios.Fallo(401, listOf("Usuario o clave incorrectos")))
        val vm = nuevo()
        vm.escribir("operador1", "9999")
        vm.iniciarSesion()

        vm.uiState.value.error shouldBe "Usuario o clave incorrectos"
        vm.uiState.value.usuarioActual.shouldBeNull()
        vm.uiState.value.cargando.shouldBeFalse()
    }

    "cuenta bloqueada (403): muestra el mensaje de bloqueo" {
        loginResponde(ResultadoUsuarios.Fallo(403, listOf("Tu cuenta esta bloqueada. Contacta a un administrador")))
        val vm = nuevo()
        vm.escribir("operador2", "1234")
        vm.iniciarSesion()
        vm.uiState.value.error shouldBe "Tu cuenta esta bloqueada. Contacta a un administrador"
    }

    "campo inválido (400): muestra los mensajes del servidor" {
        loginResponde(ResultadoUsuarios.Fallo(400, listOf("clave: La clave es obligatoria")))
        val vm = nuevo()
        vm.escribir("operador1", "x")
        vm.iniciarSesion()
        vm.uiState.value.error shouldBe "clave: La clave es obligatoria"
    }

    "sin conexión: avisa que no se pudo conectar" {
        loginResponde(ResultadoUsuarios.Fallo(null, listOf(SIN_CONEXION)))
        val vm = nuevo()
        vm.escribir("operador1", "1234")
        vm.iniciarSesion()
        vm.uiState.value.error shouldBe "No se pudo conectar con el servidor de usuarios"
    }

    // ---------- Cerrar sesión ----------

    "cerrar sesión borra el token y deja el estado como al inicio" {
        loginResponde(ResultadoUsuarios.Exito(sesion()))
        val vm = nuevo()
        vm.escribir("operador1", "1234")
        vm.iniciarSesion()

        vm.cerrarSesion()

        vm.uiState.value shouldBe LoginUiState()
        coVerify { sesionRepo.cerrar() }
    }

    "si otra pantalla cierra la sesión (401), el login queda sin usuario" {
        loginResponde(ResultadoUsuarios.Exito(sesion()))
        val vm = nuevo()
        vm.escribir("operador1", "1234")
        vm.iniciarSesion()

        flujo.value = null

        vm.uiState.value.sesionIniciada.shouldBeFalse()
    }
}) {
    private companion object {
        const val SIN_CONEXION = UsuariosRepository.SIN_CONEXION
    }
}
