package com.example.aquasample.data.sesion

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.aquasample.model.Muestra
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException

/**
 * Nombres de los operadores (código → nombre completo), de GET /api/usuarios/nombres.
 *
 * Las muestras solo traen el código del operador (U1, U2...). Esta lista se pide al
 * iniciar sesión y se guarda con DataStore, así los nombres se ven también sin conexión.
 * Si un código no está en la lista, se muestra el código.
 *
 * No es parte de la sesión: no tiene datos privados (solo código y nombre) y se
 * reemplaza completa cada vez que se descarga.
 */
class NombresOperadores(private val almacen: DataStore<Preferences>) {

    private val _nombres = MutableStateFlow<Map<String, String>>(emptyMap())
    val nombres: StateFlow<Map<String, String>> = _nombres.asStateFlow()

    /** Lee la lista guardada en el teléfono. Si no se puede leer, queda vacía. */
    suspend fun cargar(): Map<String, String> {
        val preferencias = almacen.data
            .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
            .first()
        _nombres.value = desdeJson(preferencias[NOMBRES])
        return _nombres.value
    }

    /** Reemplaza la lista. Si no se puede escribir el archivo, igual se usa durante esta sesión. */
    suspend fun guardar(nombres: Map<String, String>) {
        _nombres.value = nombres
        try {
            almacen.edit { it[NOMBRES] = aJson(nombres) }
        } catch (e: IOException) {
            // Se vuelve a descargar en el próximo inicio de sesión.
        }
    }

    /** Nombre completo del operador, o su código si no está en la lista. */
    fun nombreDe(codigo: String): String = _nombres.value.nombreDe(codigo)

    companion object {
        private val NOMBRES = stringPreferencesKey("nombres")
        private val SIN_NOMBRES: StateFlow<Map<String, String>> = MutableStateFlow(emptyMap())

        private var _instancia: NombresOperadores? = null

        /** Instancia compartida. Hay que llamar a inicializar() antes (se hace en MainActivity). */
        val instancia: NombresOperadores
            get() = _instancia ?: error("NombresOperadores no inicializado: llama a inicializar(context)")

        /**
         * Lista para los ViewModels de muestras. Si no se inicializó (pruebas unitarias),
         * es una lista vacía y se ven los códigos.
         */
        val actuales: StateFlow<Map<String, String>>
            get() = _instancia?.nombres ?: SIN_NOMBRES

        /** DataStore exige un solo objeto por archivo: por eso la instancia es única. */
        @Synchronized
        fun inicializar(contexto: Context) {
            if (_instancia == null) {
                val almacen = PreferenceDataStoreFactory.create(
                    produceFile = { contexto.applicationContext.preferencesDataStoreFile("nombres_operadores") }
                )
                _instancia = NombresOperadores(almacen)
            }
        }

        internal fun aJson(nombres: Map<String, String>): String =
            JsonObject().apply { nombres.forEach { (codigo, nombre) -> addProperty(codigo, nombre) } }.toString()

        /** Un archivo dañado o de otra versión no rompe la app: se usa una lista vacía. */
        internal fun desdeJson(json: String?): Map<String, String> {
            if (json.isNullOrBlank()) return emptyMap()
            return runCatching {
                JsonParser.parseString(json).asJsonObject.entrySet()
                    .filter { (_, valor) -> valor.isJsonPrimitive }
                    .associate { (codigo, valor) -> codigo to valor.asString }
            }.getOrDefault(emptyMap())
        }
    }
}

/** Nombre completo para un código, o el mismo código si no hay nombre. */
fun Map<String, String>.nombreDe(codigo: String): String = this[codigo]?.takeIf { it.isNotBlank() } ?: codigo

/**
 * Pone el nombre completo del operador en cada muestra (las muestras solo traen el código).
 * Si el código no está en la lista, queda el código.
 */
fun List<Muestra>.conNombresDeOperador(nombres: Map<String, String>): List<Muestra> {
    if (nombres.isEmpty()) return this
    return map { muestra ->
        val nombre = nombres.nombreDe(muestra.operador.id)
        if (nombre == muestra.operador.nombre) muestra
        else muestra.copy(operador = muestra.operador.copy(nombre = nombre))
    }
}
