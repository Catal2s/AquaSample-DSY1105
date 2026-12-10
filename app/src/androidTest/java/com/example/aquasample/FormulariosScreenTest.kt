package com.example.aquasample

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.navigation.compose.rememberNavController
import androidx.test.platform.app.InstrumentationRegistry
import com.example.aquasample.data.MuestraRepository
import com.example.aquasample.data.UsuariosRepository
import com.example.aquasample.data.local.MuestraDao
import com.example.aquasample.data.local.MuestraEntity
import com.example.aquasample.data.remote.usuarios.CambioActivoRequest
import com.example.aquasample.data.remote.usuarios.CambioClaveRequest
import com.example.aquasample.data.remote.usuarios.CambioRolRequest
import com.example.aquasample.data.remote.usuarios.LoginRequest
import com.example.aquasample.data.remote.usuarios.LoginResponse
import com.example.aquasample.data.remote.usuarios.MensajeResponse
import com.example.aquasample.data.remote.usuarios.PerfilRequest
import com.example.aquasample.data.remote.usuarios.RecuperarRequest
import com.example.aquasample.data.remote.usuarios.RecuperarResponse
import com.example.aquasample.data.remote.usuarios.RegistroRequest
import com.example.aquasample.data.remote.usuarios.RestablecerRequest
import com.example.aquasample.data.remote.usuarios.RolResponse
import com.example.aquasample.data.remote.usuarios.UsuarioResponse
import com.example.aquasample.data.remote.usuarios.UsuariosApi
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.ui.screens.LoginScreen
import com.example.aquasample.ui.screens.NuevaMuestraScreen
import com.example.aquasample.ui.theme.AquaSampleTheme
import com.example.aquasample.viewmodel.LoginViewModel
import com.example.aquasample.viewmodel.MuestraViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import retrofit2.Response
import java.util.UUID
import org.junit.Test

/** DAO falso en memoria: la pantalla se prueba sin abrir la base de datos real. */
private class DaoEnMemoria : MuestraDao {
    private val filas = MutableStateFlow<List<MuestraEntity>>(emptyList())
    override fun observarTodas(): Flow<List<MuestraEntity>> = filas
    override suspend fun buscarPorId(id: Int) = filas.value.find { it.id == id }
    override suspend fun contar() = filas.value.size
    override suspend fun insertar(muestra: MuestraEntity) { filas.value = filas.value + muestra }
    override suspend fun insertarTodas(muestras: List<MuestraEntity>) { filas.value = filas.value + muestras }
    override suspend fun actualizarEstado(id: Int, estado: String, comentario: String?) {}
}

/**
 * Microservicio de usuarios falso: el login siempre responde 401 como el backend real
 * con una clave incorrecta. El resto no se usa en estas pruebas.
 */
private class UsuariosApiFalsa : UsuariosApi {
    override suspend fun login(cuerpo: LoginRequest): Response<LoginResponse> = Response.error(
        401,
        """{"status":401,"error":"Unauthorized","mensajes":["Usuario o clave incorrectos"],"fecha":"2026-12-09T19:59:20"}"""
            .toResponseBody("application/json".toMediaType())
    )
    override suspend fun registrar(cuerpo: RegistroRequest): Response<UsuarioResponse> = error("no se usa")
    override suspend fun recuperar(cuerpo: RecuperarRequest): Response<RecuperarResponse> = error("no se usa")
    override suspend fun restablecer(cuerpo: RestablecerRequest): Response<MensajeResponse> = error("no se usa")
    override suspend fun roles(): Response<List<RolResponse>> = error("no se usa")
    override suspend fun yo(): Response<UsuarioResponse> = error("no se usa")
    override suspend fun actualizarPerfil(cuerpo: PerfilRequest): Response<UsuarioResponse> = error("no se usa")
    override suspend fun cambiarClave(cuerpo: CambioClaveRequest): Response<MensajeResponse> = error("no se usa")
    override suspend fun listar(rol: String?, activo: Boolean?): Response<List<UsuarioResponse>> = error("no se usa")
    override suspend fun cambiarRol(id: Long, cuerpo: CambioRolRequest): Response<UsuarioResponse> = error("no se usa")
    override suspend fun cambiarActivo(id: Long, cuerpo: CambioActivoRequest): Response<UsuarioResponse> = error("no se usa")
    override suspend fun eliminar(id: Long): Response<Unit> = error("no se usa")
}

/** LoginViewModel con el servidor falso y una sesión vacía en un archivo nuevo. */
private fun loginDePrueba(): LoginViewModel {
    val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    val almacen = PreferenceDataStoreFactory.create(
        produceFile = { contexto.preferencesDataStoreFile("sesion-prueba-${UUID.randomUUID()}") }
    )
    val sesion = SesionRepository(almacen)
    return LoginViewModel(UsuariosRepository(UsuariosApiFalsa(), sesion), sesion)
}

/**
 * Compose UI Test de los formularios: se dibuja la pantalla real y se simula
 * lo que hace el usuario (tocar botones y escribir) para comprobar que los
 * mensajes de error aparecen debajo de cada campo cuando los datos son inválidos.
 */
class FormulariosScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun mostrarNuevaMuestra() {
        val viewModel = MuestraViewModel(repositorio = MuestraRepository(DaoEnMemoria()))
        composeRule.setContent {
            AquaSampleTheme {
                NuevaMuestraScreen(muestraViewModel = viewModel, navController = rememberNavController())
            }
        }
    }

    private fun campoTramo() =
        composeRule.onNode(hasSetTextAction() and hasText("Tramo muestreado (m)"))

    @Test
    fun nuevaMuestra_sinDatos_muestraErroresDebajoDeCadaCampo() {
        mostrarNuevaMuestra()

        composeRule.onNodeWithText("SIGUIENTE: CONTEO").performScrollTo().performClick()

        composeRule.onNodeWithText("Selecciona un centro").assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona un tren").assertIsDisplayed()
        composeRule.onNodeWithText("Selecciona una línea").assertIsDisplayed()
        composeRule.onNodeWithText("Ingresa un largo de tramo mayor a 0").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun nuevaMuestra_tramoEnCero_esInvalido_yAlCorregirloDesapareceElError() {
        mostrarNuevaMuestra()

        campoTramo().performScrollTo().performTextInput("0")
        composeRule.onNodeWithText("SIGUIENTE: CONTEO").performScrollTo().performClick()
        composeRule.onNodeWithText("Ingresa un largo de tramo mayor a 0").performScrollTo().assertIsDisplayed()

        campoTramo().performTextInput(",5")

        composeRule.onNodeWithText("Ingresa un largo de tramo mayor a 0").assertDoesNotExist()
    }

    @Test
    fun login_conClaveIncorrecta_muestraMensajeDeError() {
        composeRule.setContent {
            AquaSampleTheme {
                LoginScreen(loginViewModel = loginDePrueba(), navController = rememberNavController())
            }
        }

        composeRule.onNode(hasSetTextAction() and hasText("Usuario o correo")).performTextInput("operador1")
        composeRule.onNode(hasSetTextAction() and hasText("Contraseña")).performTextInput("0000")
        composeRule.onNodeWithText("INGRESAR").performClick()

        // Mensaje del backend (401), tal como lo envía
        composeRule.onNodeWithText("Usuario o clave incorrectos").assertIsDisplayed()
    }

    @Test
    fun login_sinDatos_pideUsuarioYContrasena() {
        composeRule.setContent {
            AquaSampleTheme {
                LoginScreen(loginViewModel = loginDePrueba(), navController = rememberNavController())
            }
        }

        composeRule.onNodeWithText("INGRESAR").performClick()

        composeRule.onNodeWithText("Ingresa usuario y contraseña").assertIsDisplayed()
    }
}
