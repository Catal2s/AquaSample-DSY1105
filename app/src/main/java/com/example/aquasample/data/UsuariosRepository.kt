package com.example.aquasample.data

import com.example.aquasample.data.remote.usuarios.CambioActivoRequest
import com.example.aquasample.data.remote.usuarios.CambioClaveRequest
import com.example.aquasample.data.remote.usuarios.CambioRolRequest
import com.example.aquasample.data.remote.usuarios.ClienteUsuarios
import com.example.aquasample.data.remote.usuarios.ErrorResponse
import com.example.aquasample.data.remote.usuarios.LoginRequest
import com.example.aquasample.data.remote.usuarios.PerfilRequest
import com.example.aquasample.data.remote.usuarios.RecuperarRequest
import com.example.aquasample.data.remote.usuarios.RegistroRequest
import com.example.aquasample.data.remote.usuarios.RestablecerRequest
import com.example.aquasample.data.remote.usuarios.UsuarioResponse
import com.example.aquasample.data.remote.usuarios.UsuariosApi
import com.example.aquasample.data.sesion.NombresOperadores
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.data.sesion.VencimientoToken
import com.example.aquasample.model.CuentaUsuario
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import retrofit2.Response
import java.io.IOException

/** Respuesta de "olvidé mi clave". [codigoDemo] solo viene en modo demostración. */
data class Recuperacion(val mensaje: String, val minutosVigencia: Int, val codigoDemo: String?)

/**
 * Habla con el microservicio de usuarios y traduce las respuestas para los ViewModels:
 * - Éxito: el dato ya convertido al modelo de la app.
 * - Error HTTP: los `mensajes[]` del backend, tal cual.
 * - Sin respuesta: "No se pudo conectar con el servidor de usuarios".
 *
 * Si una llamada con token responde 401 (o 403 por cuenta bloqueada), cierra la sesión.
 */
class UsuariosRepository(
    private val api: UsuariosApi,
    private val sesion: SesionRepository,
    private val nombres: NombresOperadores
) {

    // ---------- Públicos ----------

    /** Inicia sesión y la guarda. Un 401 aquí es "Usuario o clave incorrectos", no una sesión vencida. */
    suspend fun login(usuario: String, clave: String): ResultadoUsuarios<Sesion> {
        val resultado = llamar(conToken = false, { api.login(LoginRequest(usuario.trim(), clave)) }) { r ->
            val token = r?.token?.takeIf { it.isNotBlank() } ?: return@llamar null
            val cuenta = r.usuario?.aCuenta() ?: return@llamar null
            // expiraEn (UTC con Z) es la única fuente del vencimiento. Sin él la respuesta no sirve.
            val venceEnMillis = VencimientoToken.desdeExpiraEn(r.expiraEn) ?: return@llamar null
            Sesion(
                token = token,
                expiraEn = r.expiraEn.orEmpty().trim(),
                venceEnMillis = venceEnMillis,
                usuario = cuenta.aUsuario()
            )
        }
        if (resultado is ResultadoUsuarios.Exito) sesion.guardar(resultado.valor)
        return resultado
    }

    /** Crea una cuenta (siempre OPERADOR). No inicia sesión. */
    suspend fun registrar(
        nombreUsuario: String,
        nombreCompleto: String,
        correo: String,
        clave: String
    ): ResultadoUsuarios<CuentaUsuario> = llamar(conToken = false, {
        api.registrar(RegistroRequest(nombreUsuario.trim(), nombreCompleto.trim(), correo.trim(), clave))
    }) { it?.aCuenta() }

    suspend fun recuperar(correo: String): ResultadoUsuarios<Recuperacion> =
        llamar(conToken = false, { api.recuperar(RecuperarRequest(correo.trim())) }) { r ->
            r?.mensaje?.let { Recuperacion(it, r.minutosVigencia ?: 0, r.codigo?.ifBlank { null }) }
        }

    suspend fun restablecer(correo: String, codigo: String, nuevaClave: String): ResultadoUsuarios<String> =
        llamar(conToken = false, {
            api.restablecer(RestablecerRequest(correo.trim(), codigo.trim(), nuevaClave))
        }) { it?.mensaje }

    // ---------- Con token ----------

    /** GET /me: confirma que el token sirve y trae el rol actualizado. Actualiza la sesión. */
    suspend fun miPerfil(): ResultadoUsuarios<CuentaUsuario> =
        llamar(conToken = true, { api.yo() }) { it?.aCuenta() }.alSalirBien { sesion.actualizarUsuario(it.aUsuario()) }

    suspend fun actualizarPerfil(nombreCompleto: String, correo: String): ResultadoUsuarios<CuentaUsuario> =
        llamar(conToken = true, { api.actualizarPerfil(PerfilRequest(nombreCompleto.trim(), correo.trim())) }) {
            it?.aCuenta()
        }.alSalirBien { sesion.actualizarUsuario(it.aUsuario()) }

    suspend fun cambiarClave(claveActual: String, nuevaClave: String): ResultadoUsuarios<String> =
        llamar(conToken = true, { api.cambiarClave(CambioClaveRequest(claveActual, nuevaClave)) }) { it?.mensaje }

    // ---------- Nombres de los operadores (todos los roles) ----------

    /** Lee los nombres guardados en el teléfono. Sirve sin conexión. */
    suspend fun nombresGuardados(): Map<String, String> = nombres.cargar()

    /**
     * Pide GET /api/usuarios/nombres y guarda la lista en el teléfono.
     * Si falla (sin conexión, por ejemplo), se siguen usando los nombres guardados.
     */
    suspend fun actualizarNombres(): ResultadoUsuarios<Map<String, String>> {
        val resultado = llamar(conToken = true, { api.nombres() }) { lista ->
            lista?.mapNotNull { n ->
                val codigo = n.codigo?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val nombre = n.nombreCompleto?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                codigo to nombre
            }?.toMap()
        }
        when (resultado) {
            is ResultadoUsuarios.Exito -> nombres.guardar(resultado.valor)
            is ResultadoUsuarios.Fallo -> nombres.cargar()
        }
        return resultado
    }

    // ---------- Administración (solo ADMINISTRADOR) ----------

    /** Filtros opcionales: null = todos. */
    suspend fun listar(rol: Rol? = null, activo: Boolean? = null): ResultadoUsuarios<List<CuentaUsuario>> =
        llamar(conToken = true, { api.listar(rol?.name, activo) }) { lista -> lista?.mapNotNull { it.aCuenta() } }

    suspend fun cambiarRol(id: Long, rol: Rol): ResultadoUsuarios<CuentaUsuario> =
        llamar(conToken = true, { api.cambiarRol(id, CambioRolRequest(rol.name)) }) { it?.aCuenta() }

    suspend fun cambiarActivo(id: Long, activo: Boolean): ResultadoUsuarios<CuentaUsuario> =
        llamar(conToken = true, { api.cambiarActivo(id, CambioActivoRequest(activo)) }) { it?.aCuenta() }

    /** 204 sin cuerpo. */
    suspend fun eliminar(id: Long): ResultadoUsuarios<Unit> =
        llamar(conToken = true, { api.eliminar(id) }) { }

    // ---------- Apoyo ----------

    /**
     * Hace la llamada y la traduce. [convertir] devuelve null si la respuesta no trae lo esperado.
     * [conToken]: si es true, un 401 (o un 403 por cuenta bloqueada) cierra la sesión.
     */
    private suspend fun <T, R : Any> llamar(
        conToken: Boolean,
        llamada: suspend () -> Response<T>,
        convertir: (T?) -> R?
    ): ResultadoUsuarios<R> {
        val respuesta = try {
            llamada()
        } catch (e: MalformedJsonException) {
            // Es una IOException, pero el servidor sí respondió: con un JSON roto.
            return ResultadoUsuarios.Fallo(null, listOf(RESPUESTA_INVALIDA))
        } catch (e: IOException) {
            return ResultadoUsuarios.Fallo(null, listOf(SIN_CONEXION))
        } catch (e: JsonParseException) {
            return ResultadoUsuarios.Fallo(null, listOf(RESPUESTA_INVALIDA))
        }

        if (respuesta.isSuccessful) {
            val valor = convertir(respuesta.body())
                ?: return ResultadoUsuarios.Fallo(respuesta.code(), listOf(RESPUESTA_INVALIDA))
            return ResultadoUsuarios.Exito(valor)
        }

        val mensajes = mensajesDeError(respuesta)
        val cerrar = conToken && (respuesta.code() == 401 ||
            (respuesta.code() == 403 && mensajes.any { it.contains("bloqueada", ignoreCase = true) }))
        if (cerrar) sesion.cerrar()
        return ResultadoUsuarios.Fallo(respuesta.code(), mensajes, sesionCerrada = cerrar)
    }

    /** Lee `mensajes[]` del ErrorResponse. Si no viene, arma uno con el código. */
    private fun mensajesDeError(respuesta: Response<*>): List<String> {
        val error = runCatching {
            Gson().fromJson(respuesta.errorBody()?.string(), ErrorResponse::class.java)
        }.getOrNull()
        return error?.mensajes?.filter { it.isNotBlank() }?.ifEmpty { null }
            ?: listOf("Error ${respuesta.code()} del servidor de usuarios")
    }

    private suspend fun <T> ResultadoUsuarios<T>.alSalirBien(accion: suspend (T) -> Unit): ResultadoUsuarios<T> {
        if (this is ResultadoUsuarios.Exito) accion(valor)
        return this
    }

    companion object {
        const val SIN_CONEXION = "No se pudo conectar con el servidor de usuarios"
        const val RESPUESTA_INVALIDA = "El servidor de usuarios envió una respuesta inesperada"

        /** Instancia compartida. Usa la sesión de MainActivity (SesionRepository.inicializar). */
        val instancia: UsuariosRepository by lazy {
            UsuariosRepository(ClienteUsuarios.api, SesionRepository.instancia, NombresOperadores.instancia)
        }
    }
}

/** Convierte el objeto Usuario del backend. null si falta un dato clave o el rol no existe en la app. */
internal fun UsuarioResponse.aCuenta(): CuentaUsuario? {
    val rolApp = Rol.desde(rol) ?: return null
    return CuentaUsuario(
        id = id ?: return null,
        codigo = codigo?.takeIf { it.isNotBlank() } ?: return null,
        nombreUsuario = nombreUsuario.orEmpty(),
        nombreCompleto = nombreCompleto.orEmpty(),
        correo = correo.orEmpty(),
        rol = rolApp,
        activo = activo ?: true,
        creadoEn = creadoEn.orEmpty(),
        actualizadoEn = actualizadoEn.orEmpty()
    )
}
