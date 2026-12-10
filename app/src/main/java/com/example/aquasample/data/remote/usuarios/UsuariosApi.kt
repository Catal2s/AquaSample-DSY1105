package com.example.aquasample.data.remote.usuarios

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Microservicio de usuarios (ver docs/API_USUARIOS.md).
 * Devuelve Response para poder revisar el código HTTP (400, 401, 403, 409...).
 * El token no se pasa aquí: lo agrega [InterceptorToken].
 */
interface UsuariosApi {

    // ---------- Públicos ----------

    @POST("api/auth/registro")
    suspend fun registrar(@Body cuerpo: RegistroRequest): Response<UsuarioResponse>

    @POST("api/auth/login")
    suspend fun login(@Body cuerpo: LoginRequest): Response<LoginResponse>

    @POST("api/auth/recuperar")
    suspend fun recuperar(@Body cuerpo: RecuperarRequest): Response<RecuperarResponse>

    @POST("api/auth/restablecer")
    suspend fun restablecer(@Body cuerpo: RestablecerRequest): Response<MensajeResponse>

    @GET("api/roles")
    suspend fun roles(): Response<List<RolResponse>>

    // ---------- Con token (todos los roles) ----------

    @GET("api/usuarios/me")
    suspend fun yo(): Response<UsuarioResponse>

    @PUT("api/usuarios/me")
    suspend fun actualizarPerfil(@Body cuerpo: PerfilRequest): Response<UsuarioResponse>

    @POST("api/usuarios/me/clave")
    suspend fun cambiarClave(@Body cuerpo: CambioClaveRequest): Response<MensajeResponse>

    /** Código y nombre completo de todos los usuarios (también los bloqueados). */
    @GET("api/usuarios/nombres")
    suspend fun nombres(): Response<List<NombreUsuarioResponse>>

    // ---------- Solo ADMINISTRADOR. {id} es el id numérico, no el código U1 ----------

    @GET("api/usuarios")
    suspend fun listar(
        @Query("rol") rol: String? = null,
        @Query("activo") activo: Boolean? = null
    ): Response<List<UsuarioResponse>>

    @PATCH("api/usuarios/{id}/rol")
    suspend fun cambiarRol(@Path("id") id: Long, @Body cuerpo: CambioRolRequest): Response<UsuarioResponse>

    @PATCH("api/usuarios/{id}/activo")
    suspend fun cambiarActivo(@Path("id") id: Long, @Body cuerpo: CambioActivoRequest): Response<UsuarioResponse>

    /** 204 sin cuerpo. */
    @DELETE("api/usuarios/{id}")
    suspend fun eliminar(@Path("id") id: Long): Response<Unit>
}
