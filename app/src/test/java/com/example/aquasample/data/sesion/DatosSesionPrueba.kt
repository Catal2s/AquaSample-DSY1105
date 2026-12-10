package com.example.aquasample.data.sesion

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.aquasample.model.CuentaUsuario
import com.example.aquasample.model.Rol
import com.example.aquasample.model.Sesion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.io.IOException
import java.util.Base64

/** Datos y ayudas compartidas por las pruebas de sesión y usuarios. */
object DatosSesionPrueba {

    /** Vencimiento del ejemplo del contrato, en segundos: expiraEn "2026-12-10T06:59:20Z". */
    const val EXP_SEGUNDOS = 1796885960L

    /** expiraEn del ejemplo del contrato (UTC con Z). Es el mismo instante que [EXP_SEGUNDOS]. */
    const val EXPIRA_EN = "2026-12-10T06:59:20Z"

    /**
     * DataStore en memoria. DataStore en un archivo falla en Windows desde la segunda escritura
     * (no puede reemplazar el archivo al renombrar el .tmp); en Android no pasa. Por eso las
     * pruebas usan este, y [almacenEnArchivo] solo en una prueba que escribe una vez.
     */
    fun almacenTemporal(): DataStore<Preferences> = AlmacenEnMemoria()

    class AlmacenEnMemoria(private val falla: Boolean = false) : DataStore<Preferences> {
        private val estado = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> =
            if (falla) flow { throw IOException("No se pudo leer el archivo") } else estado
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(estado.value).also { estado.value = it }
    }

    /** DataStore real en un archivo temporal nuevo (DataStore no admite dos instancias por archivo). */
    fun almacenEnArchivo(): DataStore<Preferences> {
        val carpeta = File(System.getProperty("java.io.tmpdir"), "aquasample-pruebas").apply { mkdirs() }
        val archivo = File.createTempFile("sesion", ".preferences_pb", carpeta).apply { delete(); deleteOnExit() }
        return PreferenceDataStoreFactory.create(produceFile = { archivo })
    }

    /** JWT de prueba: solo importa la parte central con `exp` (la app no verifica la firma). */
    fun jwt(expSegundos: Long = EXP_SEGUNDOS, payload: String = """{"sub":"5","codigo":"U5","rol":"ADMINISTRADOR","exp":$expSegundos}"""): String {
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val cabecera = b64.encodeToString("""{"alg":"HS384"}""".toByteArray())
        return "$cabecera.${b64.encodeToString(payload.toByteArray())}.firma"
    }

    fun cuenta(
        id: Long = 1,
        codigo: String = "U$id",
        nombreUsuario: String = "operador$id",
        rol: Rol = Rol.OPERADOR,
        activo: Boolean = true
    ) = CuentaUsuario(
        id = id,
        codigo = codigo,
        nombreUsuario = nombreUsuario,
        nombreCompleto = "Usuario Demo $id",
        correo = "$nombreUsuario@aquasample.test",
        rol = rol,
        activo = activo
    )

    fun sesion(rol: Rol = Rol.OPERADOR, codigo: String = "U1", venceEnMillis: Long = Long.MAX_VALUE) = Sesion(
        token = "token-$codigo",
        expiraEn = EXPIRA_EN,
        venceEnMillis = venceEnMillis,
        usuario = cuenta(id = codigo.drop(1).toLong(), codigo = codigo, rol = rol).aUsuario()
    )

    /** Objeto Usuario en JSON, como en docs/API_USUARIOS.md. */
    fun usuarioJson(
        id: Long = 1,
        codigo: String = "U1",
        nombreUsuario: String = "operador1",
        rol: String = "OPERADOR",
        activo: Boolean = true
    ) = """
        {"id":$id,"codigo":"$codigo","nombreUsuario":"$nombreUsuario","nombreCompleto":"Operador Demo 01",
         "correo":"$nombreUsuario@aquasample.test","rol":"$rol","rolNombre":"Operador de muestreo",
         "activo":$activo,"permisos":["REGISTRAR_MUESTRA","CONSULTAR_HISTORIAL","EDITAR_PERFIL"],
         "pantallaInicial":"inicio","creadoEn":"2026-12-09T19:58:55","actualizadoEn":"2026-12-09T19:58:55"}
    """.trimIndent()

    /** ErrorResponse del contrato. */
    fun errorJson(status: Int, vararg mensajes: String) =
        """{"status":$status,"error":"Error","mensajes":[${mensajes.joinToString(",") { "\"$it\"" }}],"fecha":"2026-12-09T19:59:20"}"""
}
