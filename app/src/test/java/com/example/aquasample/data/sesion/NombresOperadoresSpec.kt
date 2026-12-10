package com.example.aquasample.data.sesion

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.aquasample.data.DatosFicticios
import com.example.aquasample.data.sesion.DatosSesionPrueba.AlmacenEnMemoria
import com.example.aquasample.data.sesion.DatosSesionPrueba.almacenEnArchivo
import com.example.aquasample.data.sesion.DatosSesionPrueba.almacenTemporal
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.IOException

/** Caché de nombres de operadores: se guarda en DataStore y se usa sin conexión. */
class NombresOperadoresSpec : StringSpec({

    val demo = mapOf("U1" to "Operador Demo 01", "U2" to "Operador Demo 02")

    "guarda la lista en un archivo y otra instancia la lee sin conexión" {
        val almacen = almacenEnArchivo()
        NombresOperadores(almacen).guardar(demo)

        // Como al volver a abrir la app sin internet.
        val reabierta = NombresOperadores(almacen)
        reabierta.nombres.value.shouldBeEmpty()
        reabierta.cargar() shouldBe demo
        reabierta.nombres.value shouldBe demo
        reabierta.nombreDe("U2") shouldBe "Operador Demo 02"
    }

    "una lista nueva reemplaza a la anterior" {
        val almacen = almacenTemporal()
        val nombres = NombresOperadores(almacen)
        nombres.guardar(demo)
        nombres.guardar(mapOf("U5" to "Administrador Demo"))
        NombresOperadores(almacen).cargar() shouldBe mapOf("U5" to "Administrador Demo")
    }

    "si el código no está en la lista o el nombre está vacío, se muestra el código" {
        val nombres = NombresOperadores(almacenTemporal())
        nombres.guardar(mapOf("U1" to "Operador Demo 01", "U3" to " "))
        nombres.nombreDe("U1") shouldBe "Operador Demo 01"
        nombres.nombreDe("U3") shouldBe "U3"
        nombres.nombreDe("U9") shouldBe "U9"
    }

    "sin lista guardada queda vacía" {
        NombresOperadores(almacenTemporal()).cargar().shouldBeEmpty()
    }

    "si no se puede leer el archivo queda vacía y no se cae" {
        NombresOperadores(AlmacenEnMemoria(falla = true)).cargar().shouldBeEmpty()
    }

    "si no se puede escribir el archivo igual se usan los nombres en esta sesión" {
        val nombres = NombresOperadores(AlmacenQueNoEscribe())
        nombres.guardar(demo)
        nombres.nombreDe("U1") shouldBe "Operador Demo 01"
    }

    "un archivo dañado o con otro formato da una lista vacía" {
        for (json in listOf("no es json", "[1,2]", "")) {
            val almacen = AlmacenConTexto(json)
            NombresOperadores(almacen).cargar().shouldBeEmpty()
        }
        // Los valores que no son texto se ignoran.
        NombresOperadores(AlmacenConTexto("""{"U1":"Operador Demo 01","U2":{"x":1}}""")).cargar() shouldBe
            mapOf("U1" to "Operador Demo 01")
    }

    "el JSON guardado ida y vuelta conserva códigos y nombres con tildes" {
        val conTildes = mapOf("U7" to "José Núñez")
        NombresOperadores.desdeJson(NombresOperadores.aJson(conTildes)) shouldBe conTildes
    }

    "sin inicializar (pruebas) los ViewModels reciben una lista vacía" {
        NombresOperadores.actuales.value.shouldBeEmpty()
    }

    // ---------- Muestras ----------

    "pone el nombre en las muestras y deja el código si no está en la lista" {
        val muestras = DatosFicticios.muestrasEjemplo.conNombresDeOperador(mapOf("U1" to "Operador Demo 01"))
        muestras.filter { it.operador.id == "U1" }.map { it.operador.nombre }.distinct() shouldBe listOf("Operador Demo 01")
        muestras.filter { it.operador.id == "U2" }.map { it.operador.nombre }.distinct() shouldBe listOf("U2")
        // El código no cambia: es el que se usa para filtrar "mis muestras".
        muestras.map { it.operador.id } shouldBe DatosFicticios.muestrasEjemplo.map { it.operador.id }
    }

    "sin nombres devuelve la misma lista" {
        val lista = DatosFicticios.muestrasEjemplo
        lista.conNombresDeOperador(emptyMap()) shouldBeSameInstanceAs lista
    }
})

/** DataStore que ya tiene un texto guardado en la clave de los nombres. */
private class AlmacenConTexto(texto: String) : DataStore<Preferences> {
    private val estado = MutableStateFlow<Preferences>(mutablePreferencesOf(stringPreferencesKey("nombres") to texto))
    override val data: Flow<Preferences> = estado
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        transform(estado.value).also { estado.value = it }
}

/** DataStore que se lee bien pero no puede escribir (disco lleno, por ejemplo). */
private class AlmacenQueNoEscribe : DataStore<Preferences> {
    override val data: Flow<Preferences> = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        throw IOException("No se pudo escribir")
}
