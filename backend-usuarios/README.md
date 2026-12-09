# AquaSample · Microservicio de usuarios (Spring Boot)

Segundo microservicio de AquaSample. Maneja las **cuentas**: registro, inicio de sesión con token JWT, recuperación de contraseña, perfil y administración de cuentas y roles. Es independiente del microservicio de muestras (`backend/`): tiene su propio puerto, su propia base de datos y se puede levantar, probar y desplegar por separado.

**Tecnologías:** Java 17, Spring Boot 3.5.6, Spring Web, Spring Data JPA, H2, Bean Validation, `spring-security-crypto` (solo BCrypt), jjwt 0.12.6 (tokens JWT), springdoc-openapi 2.8.9 (Swagger UI), JUnit 5 + Mockito + MockMvc.

## Cómo ejecutarlo

Requisito: **JDK 17** en `JAVA_HOME` (igual que `backend/`). Dentro de la carpeta `backend-usuarios`:

```powershell
.\mvnw.cmd -v                # debe decir Java version: 17
.\mvnw.cmd spring-boot:run   # Ctrl+C para detenerlo
```

| Qué | URL |
|---|---|
| Swagger UI | http://localhost:8081/swagger-ui.html |
| OpenAPI (JSON) | http://localhost:8081/v3/api-docs |
| Consola H2 | http://localhost:8081/h2-console (JDBC URL `jdbc:h2:file:./data/usuarios`, usuario `sa`, sin clave) |
| Desde el emulador Android | http://10.0.2.2:8081 |

Puede correr al mismo tiempo que `backend/` (8080): cada uno usa su puerto y su base.

**Probar en Swagger:** ejecutar `POST /api/auth/login`, copiar el `token`, presionar **Authorize** y pegarlo (sin escribir "Bearer").

## Usuarios demo

Se crean solo si la tabla está vacía. Son los mismos de la app (`DatosFicticios.kt`) más un administrador nuevo. Todos tienen la clave `1234`.

| Código | Usuario | Correo | Rol | Pantalla inicial |
|---|---|---|---|---|
| U1 | operador1 | operador1@aquasample.test | OPERADOR | inicio |
| U2 | operador2 | operador2@aquasample.test | OPERADOR | inicio |
| U3 | supervisor1 | supervisor1@aquasample.test | SUPERVISOR | bandeja |
| U4 | analista1 | analista1@aquasample.test | ANALISTA | dashboard |
| U5 | admin1 | admin1@aquasample.test | ADMINISTRADOR | administracion |

El `codigo` (U1, U2...) es el mismo `operadorId` que usan las muestras, por eso las muestras existentes siguen calzando. Las cuentas nuevas reciben U6, U7... a partir del id autoincremental, así que un código nunca se reutiliza aunque se elimine un usuario.

> **Clave 1234:** no cumple la regla de 8 caracteres con letra y número. Esa regla se aplica al **registro, al restablecer y al cambiar la clave**; los usuarios demo conservan `1234` para no romper la demostración.

## Endpoints

| Método | Ruta | Quién | Respuestas |
|---|---|---|---|
| POST | `/api/auth/registro` | Público | 201, 400, 409 |
| POST | `/api/auth/login` | Público | 200, 400, 401, 403 (bloqueado) |
| POST | `/api/auth/recuperar` | Público | 200, 400 |
| POST | `/api/auth/restablecer` | Público | 200, 400 |
| GET | `/api/roles` | Público | 200 |
| GET | `/api/usuarios/me` | Con token, todos los roles | 200, 401, 403 |
| PUT | `/api/usuarios/me` | Con token, todos los roles | 200, 400, 401, 403, 409 |
| POST | `/api/usuarios/me/clave` | Con token, todos los roles | 200, 400, 401, 403 |
| GET | `/api/usuarios?rol=&activo=` | ADMINISTRADOR | 200, 400, 401, 403 |
| PATCH | `/api/usuarios/{id}/rol` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| PATCH | `/api/usuarios/{id}/activo` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| DELETE | `/api/usuarios/{id}` | ADMINISTRADOR | 204, 400, 401, 403, 404, 409 |

El contrato completo, con JSON de ejemplo y todos los mensajes de error, está en [docs/API_USUARIOS.md](../docs/API_USUARIOS.md).

## Cómo funciona la seguridad

- **Claves con BCrypt.** Solo se guarda el hash (con sal aleatoria). Ninguna respuesta incluye la clave ni el hash.
- **Token JWT.** El login devuelve un token firmado (HMAC-SHA) con `id`, `codigo`, `nombreUsuario` y `rol`, que vence en **8 horas**. La app lo envía en `Authorization: Bearer <token>`.
- **401 y 403.** `InterceptorJwt` valida el token en todas las rutas `/api/usuarios/**`: sin token o con token inválido o vencido responde **401**. Después el servicio carga al usuario desde la base y revisa el permiso con `perfil.puede(accion)`: si no lo tiene, o si la cuenta está bloqueada, responde **403**. Como se lee la base en cada solicitud, un bloqueo o un cambio de rol se aplica de inmediato, aunque el usuario tenga un token anterior.
- **Reglas del administrador.** No puede cambiar su propio rol, bloquearse ni eliminarse, y siempre debe quedar al menos un administrador activo (409).

## Programación orientada a objetos

- **Herencia:** `PerfilRol` es una clase abstracta y sellada con cuatro subclases: `Operador`, `Supervisor`, `Analista` y `Administrador`. Todas heredan `puede()`, `permisos()` y el permiso común `EDITAR_PERFIL`.
- **Polimorfismo:** cada subclase sobrescribe `permisosPropios()`, `pantallaInicial()`, `nombre()` y `descripcion()`. `UsuarioService` solo usa la referencia `PerfilRol` y llama `perfil.puede(accion)`: no hay ningún `if` ni `switch` por rol.
- **Excepciones:** `UsuariosException` es la base abstracta. Cada subclase dice su código HTTP (`estadoHttp()`), así el `ManejadorErrores` tiene un solo método para todas. `CuentaBloqueadaException` hereda de `AccesoDenegadoException` (403) y `CodigoInvalidoException` de `DatoInvalidoException` (400).

## Configuración

En `src/main/resources/application.properties`:

| Propiedad | Valor | Para qué |
|---|---|---|
| `app.jwt.secreto` | `${JWT_SECRETO:...}` | Secreto para firmar los tokens (mínimo 32 caracteres) |
| `app.jwt.horas` | `8` | Duración del token |
| `app.recuperacion.mostrar-codigo` | `true` | Modo demostración: la respuesta de `/recuperar` incluye el código |
| `app.recuperacion.minutos` | `15` | Vigencia del código |
| `app.recuperacion.max-intentos` | `5` | Intentos fallidos antes de invalidar el código |

## Pruebas

```powershell
.\mvnw.cmd test
```

120 pruebas:

- `PerfilRolTest`: los permisos y la pantalla inicial de cada rol, usando la referencia abstracta.
- `JwtServiceTest`: contenido del token, vencimiento a las 8 horas, token alterado, otro secreto y secreto corto.
- `AuthServiceTest`: registro (válido, duplicado), login (correcto, clave incorrecta, usuario inexistente, bloqueado) y recuperación (código válido, vencido, usado, intentos, correo inexistente).
- `UsuarioServiceTest`: perfil, cambio de clave, permisos de administración por rol y las reglas del administrador (incluida "siempre queda un administrador activo").
- `AuthControllerTest`, `UsuarioControllerTest`, `RolControllerTest`: validaciones, 401, 403, 404, 409 y formato de error (MockMvc, servicios simulados).
- `FlujoUsuariosIntegracionTest`: todo real (H2 en memoria, BCrypt, JWT): registro → login → perfil → recuperar → restablecer → login, y la administración.

Las pruebas usan una base en memoria: no crean la carpeta `data/`.

## Límites conocidos

- **Recuperación en modo demostración.** No hay envío de correos (los datos son ficticios), por eso con `app.recuperacion.mostrar-codigo=true` la respuesta incluye el código. Esto permite saber si un correo está registrado. **En producción va en `false`** y el código se enviaría por correo; así la respuesta es idéntica exista o no la cuenta. El código se guarda sin cifrar en la base.
- **Secreto JWT de desarrollo.** El valor de `application.properties` es solo para desarrollo y está publicado en el repositorio. En producción se entrega con la variable de entorno `JWT_SECRETO` y **nunca se versiona**:
  ```powershell
  $env:JWT_SECRETO = "un-valor-largo-y-aleatorio-de-al-menos-32-caracteres"
  .\mvnw.cmd spring-boot:run
  ```
  Si se cambia el secreto, los tokens anteriores dejan de servir.
- **Sin cierre de sesión en el servidor.** El token vale hasta que vence; "cerrar sesión" es borrarlo en la app. Bloquear la cuenta sí corta el acceso de inmediato.
- **Eliminar usuarios.** Este servicio no sabe si un usuario tiene muestras en `backend/`. Si las tiene, conviene bloquearlo en vez de eliminarlo.
- **Dos administradores a la vez.** Si dos administradores se bloquean mutuamente en el mismo instante, la regla "siempre queda un administrador" podría no frenarlo (no hay bloqueo de filas). Para la demo no es un caso real.
- **El microservicio de muestras todavía usa `X-Rol`.** Conectar `backend/` al token es parte de la fase 2.

## Estructura

```
backend-usuarios/src/main/java/com/aquasample/usuarios/
├── model/        Usuario y CodigoRecuperacion (tablas), Rol, Accion,
│                 PerfilRol (abstracta) + Operador, Supervisor, Analista, Administrador
├── dto/          JSON de entrada y salida (records), ClaveSegura, ErrorResponse
├── repository/   UsuarioRepository, CodigoRecuperacionRepository (JPA)
├── service/      AuthService (registro, login, recuperacion), UsuarioService (perfil y administracion)
├── security/     JwtService, InterceptorJwt, SesionUsuario
├── controller/   AuthController, UsuarioController, RolController
├── exception/    UsuariosException (base) y subclases, ManejadorErrores
└── config/       BCrypt y reloj, registro del interceptor, Swagger, DatosIniciales
```
