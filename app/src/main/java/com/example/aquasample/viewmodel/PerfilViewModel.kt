package com.example.aquasample.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.CuentaUsuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado de la pantalla de perfil.
 * @property cuenta datos del servidor (código, usuario, rol, permisos). null mientras carga o sin conexión.
 * @property nombreCompleto, correo formulario de edición (parte con los datos de la sesión).
 * @property claveActual, nuevaClave, confirmacion formulario para cambiar la clave.
 * @property errores mensaje bajo cada campo; @property error mensaje general.
 * @property mensaje confirmación para un Snackbar ("Perfil actualizado"); llamar a [PerfilViewModel.mensajeMostrado].
 */
data class PerfilUiState(
    val cuenta: CuentaUsuario? = null,
    val cargando: Boolean = false,
    val nombreCompleto: String = "",
    val correo: String = "",
    val guardando: Boolean = false,
    val claveActual: String = "",
    val nuevaClave: String = "",
    val confirmacion: String = "",
    val cambiandoClave: Boolean = false,
    val errores: Map<CampoCuenta, String> = emptyMap(),
    val error: String? = null,
    val mensaje: String? = null
)

/**
 * Ver y editar el perfil (GET y PUT /api/usuarios/me) y cambiar la clave (POST /api/usuarios/me/clave).
 * Cerrar sesión se hace con LoginViewModel.cerrarSesion(), igual que en el resto de la app.
 * Si el servidor responde 401, la sesión se cierra sola y la app vuelve al login.
 */
class PerfilViewModel(
    private val repositorio: UsuariosRepository = UsuariosRepository.instancia,
    sesion: SesionRepository = SesionRepository.instancia
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        // Sin internet se ven igual los datos guardados en la sesión.
        sesion.sesion.value?.usuario.let { u ->
            PerfilUiState(nombreCompleto = u?.nombre.orEmpty(), correo = u?.correo.orEmpty())
        }
    )
    val uiState: StateFlow<PerfilUiState> = _uiState.asStateFlow()

    init {
        cargar()
    }

    /** Trae el perfil del servidor. Se puede llamar de nuevo para reintentar. */
    fun cargar() {
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = repositorio.miPerfil()) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(cargando = false, cuenta = r.valor, nombreCompleto = r.valor.nombreCompleto, correo = r.valor.correo)
                }
                is ResultadoUsuarios.Fallo -> _uiState.update { it.copy(cargando = false, error = r.mensaje) }
            }
        }
    }

    fun onNombreCompletoChange(valor: String) = cambiar(CampoCuenta.NOMBRE_COMPLETO) { it.copy(nombreCompleto = valor) }
    fun onCorreoChange(valor: String) = cambiar(CampoCuenta.CORREO) { it.copy(correo = valor) }
    fun onClaveActualChange(valor: String) = cambiar(CampoCuenta.CLAVE_ACTUAL) { it.copy(claveActual = valor) }
    fun onNuevaClaveChange(valor: String) = cambiar(CampoCuenta.CLAVE) { it.copy(nuevaClave = valor) }
    fun onConfirmacionChange(valor: String) = cambiar(CampoCuenta.CONFIRMACION) { it.copy(confirmacion = valor) }

    fun guardarPerfil() {
        val e = _uiState.value
        if (e.guardando) return
        val errores = erroresDe(
            CampoCuenta.NOMBRE_COMPLETO to ValidadorCuenta.nombreCompleto(e.nombreCompleto),
            CampoCuenta.CORREO to ValidadorCuenta.correo(e.correo)
        )
        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, error = null) }
            return
        }
        _uiState.update { it.copy(guardando = true, errores = emptyMap(), error = null) }
        viewModelScope.launch {
            when (val r = repositorio.actualizarPerfil(e.nombreCompleto, e.correo)) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(guardando = false, cuenta = r.valor, mensaje = "Perfil actualizado")
                }
                is ResultadoUsuarios.Fallo -> {
                    val repartidos = r.repartir(setOf(CampoCuenta.NOMBRE_COMPLETO, CampoCuenta.CORREO))
                    _uiState.update { it.copy(guardando = false, errores = repartidos.porCampo, error = repartidos.general) }
                }
            }
        }
    }

    fun cambiarClave() {
        val e = _uiState.value
        if (e.cambiandoClave) return
        val errores = erroresDe(
            CampoCuenta.CLAVE_ACTUAL to ValidadorCuenta.obligatorio(e.claveActual, "Ingresa tu clave actual"),
            CampoCuenta.CLAVE to ValidadorCuenta.claveNueva(e.nuevaClave),
            CampoCuenta.CONFIRMACION to ValidadorCuenta.confirmacion(e.nuevaClave, e.confirmacion)
        )
        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, error = null) }
            return
        }
        _uiState.update { it.copy(cambiandoClave = true, errores = emptyMap(), error = null) }
        viewModelScope.launch {
            when (val r = repositorio.cambiarClave(e.claveActual, e.nuevaClave)) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(cambiandoClave = false, claveActual = "", nuevaClave = "", confirmacion = "", mensaje = r.valor)
                }
                // "La clave actual no es correcta" es 400 (no 401): la sesión sigue abierta.
                is ResultadoUsuarios.Fallo -> {
                    val repartidos = r.repartir(setOf(CampoCuenta.CLAVE_ACTUAL, CampoCuenta.CLAVE))
                    _uiState.update { it.copy(cambiandoClave = false, errores = repartidos.porCampo, error = repartidos.general) }
                }
            }
        }
    }

    fun mensajeMostrado() {
        _uiState.update { it.copy(mensaje = null) }
    }

    private fun cambiar(campo: CampoCuenta, cambio: (PerfilUiState) -> PerfilUiState) {
        _uiState.update { cambio(it).copy(errores = it.errores - campo, error = null) }
    }
}
