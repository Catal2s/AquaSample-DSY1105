package com.example.aquasample.data

import com.example.aquasample.data.remote.usuarios.ClienteUsuarios
import com.example.aquasample.data.sesion.DatosSesionPrueba.EXPIRA_EN
import com.example.aquasample.data.sesion.DatosSesionPrueba.EXP_SEGUNDOS
import com.example.aquasample.data.sesion.DatosSesionPrueba.almacenTemporal
import com.example.aquasample.data.sesion.DatosSesionPrueba.errorJson
import com.example.aquasample.data.sesion.DatosSesionPrueba.jwt
import com.example.aquasample.data.sesion.DatosSesionPrueba.sesion
import com.example.aquasample.data.sesion.DatosSesionPrueba.usuarioJson
import com.example.aquasample.data.sesion.NombresOperadores
import com.example.aquasample.data.sesion.SesionRepository
import com.example.aquasample.model.Rol
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest

/**
 * Repositorio de usuarios contra un servidor falso que responde el JSON de docs/API_USUARIOS.md.
 * Revisa que los DTOs calcen con el contrato, que el token viaje y que los errores se traduzcan.
 */
class UsuariosRepositorySpec : StringSpec({

    class Caso(
        val servidor: MockWebServer,
        val sesion: SesionRepository,
        val nombres: NombresOperadores,
        val repo: UsuariosRepository
    ) {
        fun responder(codigo: Int, cuerpo: String = "") =
            servidor.enqueue(MockResponse().setResponseCode(codigo).setBody(cuerpo))

        fun solicitud(): RecordedRequest = servidor.takeRequest()
    }

    // Archivo de nombres compartido entre casos: simula el teléfono que ya los tenía guardados.
    var almacenNombres = almacenTemporal()
    beforeTest { almacenNombres = almacenTemporal() }

    suspend fun caso(conSesion: Boolean = false, prueba: suspend Caso.() -> Unit) {
        val servidor = MockWebServer().apply { start() }
        val sesion = SesionRepository(almacenTemporal(), ahora = { 0 })
        if (conSesion) sesion.guardar(sesion(Rol.ADMINISTRADOR, "U5"))
        val api = ClienteUsuarios.crear(servidor.url("/").toString()) { sesion.tokenActual }
        val nombres = NombresOperadores(almacenNombres)
        try {
            Caso(servidor, sesion, nombres, UsuariosRepository(api, sesion, nombres)).prueba()
        } finally {
            servidor.shutdown()
        }
    }

    fun ResultadoUsuarios<*>.fallo() = this as ResultadoUsuarios.Fallo

    // ---------- Nombres de los operadores ----------

    "actualizarNombres pide la lista con el token y la guarda en el teléfono" {
        caso(conSesion = true) {
            responder(200, """[{"codigo":"U1","nombreCompleto":"Operador Demo 01"},{"codigo":"U4","nombreCompleto":"Analista Demo"}]""")

            val r = repo.actualizarNombres()

            val enviada = solicitud()
            enviada.method shouldBe "GET"
            enviada.path shouldBe "/api/usuarios/nombres"
            enviada.getHeader("Authorization") shouldBe "Bearer ${sesion.tokenActual}"
            (r as ResultadoUsuarios.Exito).valor shouldBe mapOf("U1" to "Operador Demo 01", "U4" to "Analista Demo")
            nombres.nombres.value shouldBe r.valor
            // Otra instancia (la app abierta de nuevo) los lee del archivo.
            NombresOperadores(almacenNombres).cargar() shouldBe r.valor
        }
    }

    "actualizarNombres descarta filas sin código o sin nombre" {
        caso(conSesion = true) {
            responder(200, """[{"codigo":" U1 ","nombreCompleto":" Operador Demo 01 "},{"codigo":"","nombreCompleto":"X"},{"codigo":"U9"},{"nombreCompleto":"Sin codigo"}]""")
            (repo.actualizarNombres() as ResultadoUsuarios.Exito).valor shouldBe mapOf("U1" to "Operador Demo 01")
        }
    }

    "sin conexión actualizarNombres falla pero quedan los nombres guardados" {
        NombresOperadores(almacenNombres).guardar(mapOf("U1" to "Operador Demo 01"))
        caso(conSesion = true) {
            servidor.shutdown()
            repo.actualizarNombres().fallo().mensaje shouldBe UsuariosRepository.SIN_CONEXION
            nombres.nombres.value shouldBe mapOf("U1" to "Operador Demo 01")
            nombres.nombreDe("U1") shouldBe "Operador Demo 01"
            nombres.nombreDe("U7") shouldBe "U7"
        }
    }

    "nombresGuardados lee la lista sin llamar al servidor" {
        NombresOperadores(almacenNombres).guardar(mapOf("U2" to "Operador Demo 02"))
        caso(conSesion = true) {
            repo.nombresGuardados() shouldBe mapOf("U2" to "Operador Demo 02")
            servidor.requestCount shouldBe 0
        }
    }

    "actualizarNombres con 401 cierra la sesión" {
        caso(conSesion = true) {
            responder(401, errorJson(401, "El token no es valido o ya vencio. Inicia sesion de nuevo"))
            repo.actualizarNombres().fallo().sesionCerrada.shouldBeTrue()
            sesion.sesion.value.shouldBeNull()
        }
    }

    // ---------- Login ----------

    "login correcto guarda token, vencimiento de expiraEn y datos del usuario" {
        caso {
            val token = jwt()
            responder(200, """{"token":"$token","tipo":"Bearer","expiraEn":"$EXPIRA_EN","usuario":${usuarioJson()}}""")

            val r = repo.login(" operador1 ", "1234")

            val enviada = solicitud()
            enviada.method shouldBe "POST"
            enviada.path shouldBe "/api/auth/login"
            enviada.body.readUtf8() shouldBe """{"usuario":"operador1","clave":"1234"}"""
            enviada.getHeader("Authorization").shouldBeNull()

            val s = (r as ResultadoUsuarios.Exito).valor
            s.token shouldBe token
            s.expiraEn shouldBe EXPIRA_EN
            s.venceEnMillis shouldBe EXP_SEGUNDOS * 1000
            s.usuario.id shouldBe "U1"
            s.usuario.usuario shouldBe "operador1"
            s.usuario.nombre shouldBe "Operador Demo 01"
            s.usuario.correo shouldBe "operador1@aquasample.test"
            s.usuario.rol shouldBe Rol.OPERADOR
            sesion.sesion.value shouldBe s
        }
    }

    "login con clave incorrecta (401) muestra el mensaje del backend y no guarda sesión" {
        caso {
            responder(401, errorJson(401, "Usuario o clave incorrectos"))
            val r = repo.login("operador1", "9999").fallo()
            r.status shouldBe 401
            r.mensaje shouldBe "Usuario o clave incorrectos"
            r.sesionCerrada.shouldBeFalse()
            sesion.sesion.value.shouldBeNull()
        }
    }

    "login de cuenta bloqueada (403) muestra el mensaje de bloqueo" {
        caso {
            responder(403, errorJson(403, "Tu cuenta esta bloqueada. Contacta a un administrador"))
            repo.login("operador2", "1234").fallo().mensaje shouldBe "Tu cuenta esta bloqueada. Contacta a un administrador"
        }
    }

    "el vencimiento sale de expiraEn aunque el token diga otra cosa" {
        caso {
            // El token es opaco para la app: su exp (año 2000) no se usa.
            responder(200, """{"token":"${jwt(expSegundos = 946684800)}","tipo":"Bearer","expiraEn":"$EXPIRA_EN","usuario":${usuarioJson()}}""")
            (repo.login("operador1", "1234") as ResultadoUsuarios.Exito).valor.venceEnMillis shouldBe EXP_SEGUNDOS * 1000

            responder(200, """{"token":"opaco","tipo":"Bearer","expiraEn":"$EXPIRA_EN","usuario":${usuarioJson()}}""")
            (repo.login("operador1", "1234") as ResultadoUsuarios.Exito).valor.venceEnMillis shouldBe EXP_SEGUNDOS * 1000
        }
    }

    "login sin expiraEn, o con expiraEn sin zona, no inicia sesión" {
        caso {
            responder(200, """{"token":"${jwt()}","tipo":"Bearer","usuario":${usuarioJson()}}""")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
            responder(200, """{"token":"${jwt()}","tipo":"Bearer","expiraEn":"2026-12-10T03:59:20","usuario":${usuarioJson()}}""")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
            sesion.sesion.value.shouldBeNull()
        }
    }

    "login con respuesta incompleta no inicia sesión" {
        caso {
            responder(200, """{"token":"","expiraEn":"$EXPIRA_EN","usuario":${usuarioJson()}}""")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
            responder(200, """{"token":"t","expiraEn":"$EXPIRA_EN","usuario":${usuarioJson(rol = "JEFE")}}""")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
            sesion.sesion.value.shouldBeNull()
        }
    }

    "si el servidor no responde: No se pudo conectar con el servidor de usuarios" {
        caso {
            servidor.shutdown()
            val r = repo.login("operador1", "1234").fallo()
            r.sinConexion.shouldBeTrue()
            r.mensaje shouldBe "No se pudo conectar con el servidor de usuarios"
        }
    }

    "un JSON roto se informa como respuesta inesperada" {
        caso {
            responder(200, "{esto no es json")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
            // Un tipo distinto al esperado (lista en vez de objeto)
            responder(200, "[1, 2]")
            repo.login("operador1", "1234").fallo().mensaje shouldBe UsuariosRepository.RESPUESTA_INVALIDA
        }
    }

    "un error sin ErrorResponse se informa con el código" {
        caso {
            responder(500, "<html>caído</html>")
            repo.login("operador1", "1234").fallo().mensaje shouldBe "Error 500 del servidor de usuarios"
        }
    }

    // ---------- Registro, recuperar y restablecer ----------

    "registro envía los datos del contrato y devuelve la cuenta creada" {
        caso {
            responder(201, usuarioJson(id = 6, codigo = "U6", nombreUsuario = "operador3"))
            val r = repo.registrar("operador3", "Operador Demo 03", "operador3@aquasample.test", "Clave2026")

            val enviada = solicitud()
            enviada.path shouldBe "/api/auth/registro"
            enviada.body.readUtf8() shouldBe
                """{"nombreUsuario":"operador3","nombreCompleto":"Operador Demo 03","correo":"operador3@aquasample.test","clave":"Clave2026"}"""
            val cuenta = (r as ResultadoUsuarios.Exito).valor
            cuenta.id shouldBe 6
            cuenta.codigo shouldBe "U6"
            cuenta.rol shouldBe Rol.OPERADOR
            cuenta.activo.shouldBeTrue()
            cuenta.creadoEn shouldBe "2026-12-09T19:58:55"
        }
    }

    "registro con errores de validación (400) separa los mensajes por campo" {
        caso {
            responder(400, errorJson(400, "clave: La clave debe tener al menos un numero", "correo: El correo no tiene un formato valido"))
            val r = repo.registrar("op", "Op", "x", "abc").fallo()
            r.status shouldBe 400
            r.erroresPorCampo shouldBe mapOf(
                "clave" to "La clave debe tener al menos un numero",
                "correo" to "El correo no tiene un formato valido"
            )
        }
    }

    "registro con usuario repetido (409) devuelve el mensaje" {
        caso {
            responder(409, errorJson(409, "El nombre de usuario ya existe"))
            val r = repo.registrar("operador1", "Otro", "otro@aquasample.test", "Clave2026").fallo()
            r.status shouldBe 409
            r.mensajesGenerales shouldBe listOf("El nombre de usuario ya existe")
        }
    }

    "recuperar devuelve el mensaje y el código de demostración si viene" {
        caso {
            responder(200, """{"mensaje":"Si el correo esta registrado...","minutosVigencia":15,"codigo":"461803"}""")
            val r = repo.recuperar("operador1@aquasample.test")
            solicitud().body.readUtf8() shouldBe """{"correo":"operador1@aquasample.test"}"""
            (r as ResultadoUsuarios.Exito).valor shouldBe Recuperacion("Si el correo esta registrado...", 15, "461803")

            responder(200, """{"mensaje":"Si el correo esta registrado...","minutosVigencia":15}""")
            (repo.recuperar("nadie@aquasample.test") as ResultadoUsuarios.Exito).valor.codigoDemo.shouldBeNull()
        }
    }

    "restablecer envía correo, código y nueva clave" {
        caso {
            responder(200, """{"mensaje":"La clave se restablecio correctamente. Ya puedes iniciar sesion"}""")
            val r = repo.restablecer("operador1@aquasample.test", "461803", "NuevaClave2026")
            solicitud().body.readUtf8() shouldBe
                """{"correo":"operador1@aquasample.test","codigo":"461803","nuevaClave":"NuevaClave2026"}"""
            (r as ResultadoUsuarios.Exito).valor shouldBe "La clave se restablecio correctamente. Ya puedes iniciar sesion"

            responder(400, errorJson(400, "El codigo no es correcto"))
            repo.restablecer("operador1@aquasample.test", "000000", "NuevaClave2026").fallo().mensaje shouldBe "El codigo no es correcto"
        }
    }

    // ---------- Con token ----------

    "mi perfil envía el token y actualiza el usuario de la sesión" {
        caso(conSesion = true) {
            responder(200, usuarioJson(id = 5, codigo = "U5", nombreUsuario = "admin1", rol = "SUPERVISOR"))
            val r = repo.miPerfil()

            val enviada = solicitud()
            enviada.path shouldBe "/api/usuarios/me"
            enviada.getHeader("Authorization") shouldBe "Bearer token-U5"
            r.shouldBeInstanceOf<ResultadoUsuarios.Exito<*>>()
            sesion.sesion.value?.usuario?.rol shouldBe Rol.SUPERVISOR
        }
    }

    "un 401 con token cierra la sesión" {
        caso(conSesion = true) {
            responder(401, errorJson(401, "El token no es valido o ya vencio. Inicia sesion de nuevo"))
            val r = repo.miPerfil().fallo()
            r.sesionCerrada.shouldBeTrue()
            r.mensaje shouldBe "El token no es valido o ya vencio. Inicia sesion de nuevo"
            sesion.sesion.value.shouldBeNull()
        }
    }

    "un 403 por cuenta bloqueada cierra la sesión; uno por falta de permiso no" {
        caso(conSesion = true) {
            responder(403, errorJson(403, "Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios"))
            repo.listar().fallo().sesionCerrada.shouldBeFalse()
            sesion.sesion.value.shouldNotBeNull()

            responder(403, errorJson(403, "Tu cuenta esta bloqueada. Contacta a un administrador"))
            repo.miPerfil().fallo().sesionCerrada.shouldBeTrue()
            sesion.sesion.value.shouldBeNull()
        }
    }

    "editar perfil hace PUT y guarda el nuevo nombre en la sesión" {
        caso(conSesion = true) {
            responder(200, usuarioJson(id = 5, codigo = "U5"))
            repo.actualizarPerfil(" Operador Demo 01 ", "operador1@aquasample.test")
            val enviada = solicitud()
            enviada.method shouldBe "PUT"
            enviada.body.readUtf8() shouldBe """{"nombreCompleto":"Operador Demo 01","correo":"operador1@aquasample.test"}"""
            sesion.sesion.value?.usuario?.nombre shouldBe "Operador Demo 01"

            responder(409, errorJson(409, "El correo ya esta registrado"))
            repo.actualizarPerfil("Otro", "otro@aquasample.test").fallo().status shouldBe 409
        }
    }

    "cambiar clave: la clave actual incorrecta es 400 y no cierra la sesión" {
        caso(conSesion = true) {
            responder(200, """{"mensaje":"La clave se cambio correctamente"}""")
            (repo.cambiarClave("1234", "NuevaClave2026") as ResultadoUsuarios.Exito).valor shouldBe "La clave se cambio correctamente"
            solicitud().body.readUtf8() shouldBe """{"claveActual":"1234","nuevaClave":"NuevaClave2026"}"""

            responder(400, errorJson(400, "La clave actual no es correcta"))
            val r = repo.cambiarClave("mala", "NuevaClave2026").fallo()
            r.sesionCerrada.shouldBeFalse()
            sesion.sesion.value.shouldNotBeNull()
        }
    }

    // ---------- Administración ----------

    "listar envía los filtros y convierte la lista" {
        caso(conSesion = true) {
            responder(200, "[${usuarioJson()},${usuarioJson(id = 2, codigo = "U2", nombreUsuario = "operador2", activo = false)}]")
            val r = repo.listar(Rol.OPERADOR, activo = false)
            solicitud().path shouldBe "/api/usuarios?rol=OPERADOR&activo=false"
            (r as ResultadoUsuarios.Exito).valor.map { it.codigo } shouldBe listOf("U1", "U2")
            r.valor[1].activo.shouldBeFalse()

            responder(200, "[]")
            repo.listar()
            solicitud().path shouldBe "/api/usuarios"
        }
    }

    "cambiar rol y bloquear usan el id numérico" {
        caso(conSesion = true) {
            responder(200, usuarioJson(id = 2, codigo = "U2", rol = "SUPERVISOR"))
            (repo.cambiarRol(2, Rol.SUPERVISOR) as ResultadoUsuarios.Exito).valor.rol shouldBe Rol.SUPERVISOR
            solicitud().let {
                it.method shouldBe "PATCH"
                it.path shouldBe "/api/usuarios/2/rol"
                it.body.readUtf8() shouldBe """{"rol":"SUPERVISOR"}"""
            }

            responder(200, usuarioJson(id = 2, codigo = "U2", activo = false))
            (repo.cambiarActivo(2, false) as ResultadoUsuarios.Exito).valor.activo.shouldBeFalse()
            solicitud().let {
                it.path shouldBe "/api/usuarios/2/activo"
                it.body.readUtf8() shouldBe """{"activo":false}"""
            }

            responder(409, errorJson(409, "Debe quedar al menos un administrador activo"))
            repo.cambiarRol(5, Rol.OPERADOR).fallo().mensaje shouldBe "Debe quedar al menos un administrador activo"
        }
    }

    "eliminar acepta 204 sin cuerpo y devuelve 404 si no existe" {
        caso(conSesion = true) {
            responder(204)
            repo.eliminar(6).shouldBeInstanceOf<ResultadoUsuarios.Exito<Unit>>()
            solicitud().let {
                it.method shouldBe "DELETE"
                it.path shouldBe "/api/usuarios/6"
            }

            responder(404, errorJson(404, "No existe el usuario con id 99"))
            repo.eliminar(99).fallo().status shouldBe 404
        }
    }
})
