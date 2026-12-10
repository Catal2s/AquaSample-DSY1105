package com.example.aquasample.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aquasample.data.ResultadoUsuarios
import com.example.aquasample.data.UsuariosRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado de "Olvidé mi clave". Sirve para las dos pantallas (Recuperar y Restablecer):
 * el correo queda escrito al pasar de una a otra.
 *
 * @property mensaje respuesta del servidor al pedir el código (siempre la misma, exista o no el correo).
 * @property codigoDemo código de 6 dígitos en modo demostración; null si el servidor no lo envía.
 * @property codigoSolicitado true después de pedir el código: ir a Restablecer.
 * @property claveRestablecida true cuando la clave cambió: volver al login.
 */
data class RecuperarClaveUiState(
    val correo: String = "",
    val codigo: String = "",
    val nuevaClave: String = "",
    val confirmacion: String = "",
    val errores: Map<CampoCuenta, String> = emptyMap(),
    val error: String? = null,
    val cargando: Boolean = false,
    val mensaje: String? = null,
    val codigoDemo: String? = null,
    val codigoSolicitado: Boolean = false,
    val claveRestablecida: Boolean = false
)

/** POST /api/auth/recuperar y POST /api/auth/restablecer. */
class RecuperarClaveViewModel(
    private val repositorio: UsuariosRepository = UsuariosRepository.instancia
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecuperarClaveUiState())
    val uiState: StateFlow<RecuperarClaveUiState> = _uiState.asStateFlow()

    fun onCorreoChange(valor: String) = cambiar(CampoCuenta.CORREO) { it.copy(correo = valor) }
    fun onCodigoChange(valor: String) = cambiar(CampoCuenta.CODIGO) { it.copy(codigo = valor) }
    fun onNuevaClaveChange(valor: String) = cambiar(CampoCuenta.CLAVE) { it.copy(nuevaClave = valor) }
    fun onConfirmacionChange(valor: String) = cambiar(CampoCuenta.CONFIRMACION) { it.copy(confirmacion = valor) }

    /** Pantalla Recuperar: pide el código para el correo escrito. */
    fun solicitarCodigo() {
        val e = _uiState.value
        if (e.cargando) return
        val errores = erroresDe(CampoCuenta.CORREO to ValidadorCuenta.correo(e.correo))
        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, error = null) }
            return
        }
        _uiState.update { it.copy(cargando = true, errores = emptyMap(), error = null) }
        viewModelScope.launch {
            when (val r = repositorio.recuperar(e.correo)) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(
                        cargando = false,
                        mensaje = r.valor.mensaje,
                        codigoDemo = r.valor.codigoDemo,
                        codigoSolicitado = true
                    )
                }
                is ResultadoUsuarios.Fallo -> fallo(r, setOf(CampoCuenta.CORREO))
            }
        }
    }

    /** Pantalla Restablecer: cambia la clave con el código. */
    fun restablecer() {
        val e = _uiState.value
        if (e.cargando) return
        val errores = erroresDe(
            CampoCuenta.CORREO to ValidadorCuenta.correo(e.correo),
            CampoCuenta.CODIGO to ValidadorCuenta.codigo(e.codigo),
            CampoCuenta.CLAVE to ValidadorCuenta.claveNueva(e.nuevaClave),
            CampoCuenta.CONFIRMACION to ValidadorCuenta.confirmacion(e.nuevaClave, e.confirmacion)
        )
        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, error = null) }
            return
        }
        _uiState.update { it.copy(cargando = true, errores = emptyMap(), error = null) }
        viewModelScope.launch {
            when (val r = repositorio.restablecer(e.correo, e.codigo, e.nuevaClave)) {
                is ResultadoUsuarios.Exito -> _uiState.update {
                    it.copy(
                        cargando = false, mensaje = r.valor, claveRestablecida = true,
                        codigo = "", nuevaClave = "", confirmacion = "", codigoDemo = null
                    )
                }
                // "El codigo no es correcto", "El codigo vencio..." y similares llegan como mensaje general.
                is ResultadoUsuarios.Fallo -> fallo(r, setOf(CampoCuenta.CORREO, CampoCuenta.CODIGO, CampoCuenta.CLAVE))
            }
        }
    }

    /** Llamar después de navegar (a Restablecer o al login), para no navegar dos veces. */
    fun navegacionHecha() {
        _uiState.update { it.copy(codigoSolicitado = false, claveRestablecida = false) }
    }

    private fun fallo(r: ResultadoUsuarios.Fallo, campos: Set<CampoCuenta>) {
        val repartidos = r.repartir(campos)
        _uiState.update { it.copy(cargando = false, errores = repartidos.porCampo, error = repartidos.general) }
    }

    private fun cambiar(campo: CampoCuenta, cambio: (RecuperarClaveUiState) -> RecuperarClaveUiState) {
        _uiState.update { cambio(it).copy(errores = it.errores - campo, error = null) }
    }
}
