package com.example.aquasample.data.sesion

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import com.example.aquasample.model.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

/**
 * Guarda la sesión en el teléfono con DataStore Preferences: el token, su vencimiento y
 * los datos del usuario (código, nombre de usuario, nombre completo, correo y rol).
 * La clave nunca se guarda.
 *
 * - Al abrir la app, [restaurar] recupera la sesión sin internet si el token no venció.
 * - Si el token venció, o el servidor responde 401, la sesión se borra ([cerrar]).
 * - [sesion] avisa a los ViewModels cuando la sesión cambia: si se cierra por un 401,
 *   la app vuelve sola al login.
 */
class SesionRepository(
    private val almacen: DataStore<Preferences>,
    private val ahora: () -> Long = System::currentTimeMillis
) {

    private val _sesion = MutableStateFlow<Sesion?>(null)
    val sesion: StateFlow<Sesion?> = _sesion.asStateFlow()

    /** Token para el header Authorization. null si no hay sesión o si ya venció. */
    val tokenActual: String?
        get() = _sesion.value?.takeIf { it.vigente(ahora()) }?.token

    /** Lee la sesión guardada. Si no hay, o si venció, la borra y devuelve null. */
    suspend fun restaurar(): Sesion? {
        val guardada = leer(
            almacen.data
                .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
                .first()
        )
        if (guardada == null || !guardada.vigente(ahora())) {
            cerrar()
            return null
        }
        _sesion.value = guardada
        return guardada
    }

    suspend fun guardar(sesion: Sesion) {
        almacen.edit { p ->
            p[TOKEN] = sesion.token
            p[EXPIRA_EN] = sesion.expiraEn
            p[VENCE_EN_MILLIS] = sesion.venceEnMillis
            p[CODIGO] = sesion.usuario.id
            p[NOMBRE_USUARIO] = sesion.usuario.usuario
            p[NOMBRE_COMPLETO] = sesion.usuario.nombre
            p[CORREO] = sesion.usuario.correo
            p[ROL] = sesion.usuario.rol.name
        }
        _sesion.value = sesion
    }

    /** Actualiza los datos del usuario (perfil editado o rol cambiado) sin tocar el token. */
    suspend fun actualizarUsuario(usuario: Usuario) {
        val actual = _sesion.value ?: return
        guardar(actual.copy(usuario = usuario))
    }

    /** Cerrar sesión es borrar el token guardado: el backend no tiene logout. */
    suspend fun cerrar() {
        almacen.edit { it.clear() }
        _sesion.value = null
    }

    private fun leer(p: Preferences): Sesion? {
        val token = p[TOKEN] ?: return null
        val rol = Rol.desde(p[ROL]) ?: return null
        val codigo = p[CODIGO] ?: return null
        return Sesion(
            token = token,
            expiraEn = p[EXPIRA_EN].orEmpty(),
            venceEnMillis = p[VENCE_EN_MILLIS] ?: 0L,
            usuario = Usuario(
                id = codigo,
                nombre = p[NOMBRE_COMPLETO].orEmpty(),
                usuario = p[NOMBRE_USUARIO].orEmpty(),
                rol = rol,
                correo = p[CORREO].orEmpty()
            )
        )
    }

    companion object {
        private val TOKEN = stringPreferencesKey("token")
        private val EXPIRA_EN = stringPreferencesKey("expira_en")
        private val VENCE_EN_MILLIS = longPreferencesKey("vence_en_millis")
        private val CODIGO = stringPreferencesKey("codigo")
        private val NOMBRE_USUARIO = stringPreferencesKey("nombre_usuario")
        private val NOMBRE_COMPLETO = stringPreferencesKey("nombre_completo")
        private val CORREO = stringPreferencesKey("correo")
        private val ROL = stringPreferencesKey("rol")

        private var _instancia: SesionRepository? = null

        /** Instancia compartida. Hay que llamar a inicializar() antes (se hace en MainActivity). */
        val instancia: SesionRepository
            get() = _instancia ?: error("SesionRepository no inicializado: llama a inicializar(context)")

        /** DataStore exige un solo objeto por archivo: por eso la instancia es única. */
        @Synchronized
        fun inicializar(contexto: Context) {
            if (_instancia == null) {
                val almacen = PreferenceDataStoreFactory.create(
                    produceFile = { contexto.applicationContext.preferencesDataStoreFile("sesion") }
                )
                _instancia = SesionRepository(almacen)
            }
        }
    }
}
