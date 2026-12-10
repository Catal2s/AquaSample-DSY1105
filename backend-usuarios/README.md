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
| GET | `/api/usuarios/nombres` | Con token, todos los roles (`CONSULTAR_HISTORIAL`) | 200, 401, 403 |
| GET | `/api/usuarios?rol=&activo=` | ADMINISTRADOR | 200, 400, 401, 403 |
| PATCH | `/api/usuarios/{id}/rol` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| PATCH | `/api/usuarios/{id}/activo` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| DELETE | `/api/usuarios/{id}` | ADMINISTRADOR | 204, 400, 401, 403, 404, 409 |

**Fechas:** `expiraEn`, `creadoEn` y `actualizadoEn` se envían en ISO-8601 UTC con `Z` (`2026-12-10T06:59:20Z`), así la app no depende de la zona horaria del servidor ni del teléfono. `expiraEn` es el mismo instante que el `exp` del token. La base guarda las fechas en UTC (`Fechas.ahora(reloj)`). La `fecha` de los errores se deja sin zona, igual que en `backend/`, para que los dos servicios tengan el mismo formato de error.

`/api/usuarios/nombres` devuelve solo `codigo` y `nombreCompleto` de todos los usuarios (también los bloqueados) para que la app muestre quién registró cada muestra. No incluye correo, rol, estado ni id.

El contrato completo, con JSON de ejemplo y todos los mensajes de error, está en [docs/API_USUARIOS.md](../docs/API_USUARIOS.md).

## Cómo funciona la seguridad

- **Claves con BCrypt.** Solo se guarda el hash (con sal aleatoria). Ninguna respuesta incluye la clave ni el hash.
- **Código de recuperación también con BCrypt.** La base guarda solo `codigoHash` (`$2a$...`) y `/restablecer` lo compara con `passwordEncoder.matches()`. Aunque alguien lea la tabla, no ve los códigos vigentes.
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

145 pruebas:

- `PerfilRolTest`: los permisos y la pantalla inicial de cada rol, usando la referencia abstracta.
- `JwtServiceTest`: contenido del token, vencimiento a las 8 horas (`expiraEn` es el mismo instante que el `exp`), token alterado, otro secreto y secreto corto.
- `AuthServiceTest`: registro (válido, duplicado), login (correcto, clave incorrecta, usuario inexistente, bloqueado) y recuperación (código cifrado con BCrypt, válido, vencido, usado, intentos, correo inexistente).
- `UsuarioServiceTest`: perfil, cambio de clave, lista de nombres (todos los roles, incluye bloqueados), permisos de administración por rol y las reglas del administrador (incluida "siempre queda un administrador activo").
- `AuthControllerTest`, `UsuarioControllerTest`, `RolControllerTest`: validaciones, 401, 403, 404, 409, formato de error y que `/nombres` traiga solo `codigo` y `nombreCompleto` (MockMvc, servicios simulados).
- `FlujoUsuariosIntegracionTest`: todo real (H2 en memoria, BCrypt, JWT): registro → login → perfil → recuperar → restablecer → login, la administración, `/nombres` con un token de cada rol (y 401 sin token) y el formato de las fechas (UTC con `Z`, `expiraEn` igual al `exp` del token).
- `IntentosCodigoIntegracionTest`: contra la base H2 real, que el código quede guardado como hash BCrypt, que sirva una sola vez, que los intentos fallidos se guarden y que tras 5 intentos el código correcto ya no sirva. También que un dato repetido en la base se reconozca como restricción única (409).

Las pruebas usan una base en memoria: no crean la carpeta `data/`.

## Límites conocidos

- **Recuperación en modo demostración.** No hay envío de correos (los datos son ficticios), por eso con `app.recuperacion.mostrar-codigo=true` la respuesta incluye el código, y eso permite saber si un correo está registrado. **Mitigación:** se apaga con `app.recuperacion.mostrar-codigo=false`; entonces la respuesta es idéntica exista o no la cuenta, y el código se enviaría por correo.
- **Secreto JWT de desarrollo.** El valor de `application.properties` es solo para desarrollo y está publicado en el repositorio. En producción se entrega con la variable de entorno `JWT_SECRETO` y **nunca se versiona**:
  ```powershell
  $env:JWT_SECRETO = "un-valor-largo-y-aleatorio-de-al-menos-32-caracteres"
  .\mvnw.cmd spring-boot:run
  ```
  Si se cambia el secreto, los tokens anteriores dejan de servir.
- **Sin cierre de sesión en el servidor.** El token vale hasta que vence. **Mitigación:** el logout es borrar el token en la app, y el servicio relee al usuario en la base en cada petición, así que un bloqueo o un cambio de rol corta el acceso de inmediato aunque el token siga vigente.
- **Eliminar usuarios.** Este servicio no sabe si un usuario tiene muestras en `backend/`. Si las tiene, conviene bloquearlo en vez de eliminarlo.
- **Dos administradores a la vez.** Si dos administradores se bloquean mutuamente en el mismo instante, la regla "siempre queda un administrador" podría no frenarlo. **Mitigación:** se resolvería con un bloqueo pesimista en la base (`@Lock(PESSIMISTIC_WRITE)` al leer los administradores activos), para que la segunda operación espere a la primera y vea su resultado. Para la demo no es un caso real.
- **El microservicio de muestras todavía usa `X-Rol`.** Conectar `backend/` al token es parte de la fase 2.

## Actualizar desde una versión anterior

El código de recuperación pasó de la columna `codigo` (texto plano) a `codigo_hash` (BCrypt). Con `ddl-auto=update`, Hibernate agrega columnas pero no borra las viejas, así que una base creada con la versión anterior queda rota:

- si ya tenía códigos guardados, al iniciar falla el `ALTER TABLE` que agrega `codigo_hash` y `/api/auth/recuperar` responde 500;
- si no tenía códigos, la columna vieja `codigo NOT NULL` sigue ahí y rechaza cada inserción.

**Solución (una sola vez):** detener el servicio, borrar la carpeta `backend-usuarios/data/` y levantarlo de nuevo. Los datos son ficticios y los usuarios demo se vuelven a cargar solos.

```powershell
Remove-Item -Recurse -Force .\data
```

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
