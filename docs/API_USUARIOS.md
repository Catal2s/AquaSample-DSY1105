# Contrato de la API de usuarios · AquaSample

Microservicio de usuarios (Spring Boot, carpeta `backend-usuarios/`). Maneja registro, login, recuperación de contraseña, perfil y administración de cuentas. Este documento es la referencia para las pantallas de cuentas (Daniel) y para conectar la app con Retrofit.

- URL base en el PC: `http://localhost:8081`
- URL base desde el **emulador Android**: `http://10.0.2.2:8081`
- URL base desde un **teléfono físico**: `http://IP_DEL_PC:8081` (mismos pasos que en el [contrato de muestras](API_CONTRATO.md#conectar-la-app-desde-un-teléfono-físico), con el puerto 8081)
- Documentación interactiva: `http://localhost:8081/swagger-ui.html`
- Formato: JSON (`Content-Type: application/json`).
- **Fechas:** `expiraEn`, `creadoEn` y `actualizadoEn` van en ISO-8601 **UTC con `Z`** y sin fracciones: `2026-12-10T06:59:20Z`. La app las convierte a la hora local del teléfono. La única excepción es `fecha` de los errores (ver [Formato de error](#formato-de-error)).
- Todos los datos son ficticios. Usuarios demo: `operador1`, `operador2`, `supervisor1`, `analista1` y `admin1`, todos con clave `1234`.

## Índice

- [Token y sesión](#token-y-sesión)
- [Roles y permisos](#roles-y-permisos)
- [Resumen de endpoints](#resumen-de-endpoints)
- [Formato de error](#formato-de-error)
- [Validaciones de los campos](#validaciones-de-los-campos)
- [Objeto Usuario](#objeto-usuario)
- Endpoints: [registro](#post-apiauthregistro) · [login](#post-apiauthlogin) · [recuperar](#post-apiauthrecuperar) · [restablecer](#post-apiauthrestablecer) · [roles](#get-apiroles) · [mi perfil](#get-apiusuariosme) · [editar perfil](#put-apiusuariosme) · [cambiar clave](#post-apiusuariosmeclave) · [nombres](#get-apiusuariosnombres) · [listar](#get-apiusuarios) · [cambiar rol](#patch-apiusuariosidrol) · [bloquear](#patch-apiusuariosidactivo) · [eliminar](#delete-apiusuariosid)
- [Qué pantalla usa cada endpoint](#qué-pantalla-usa-cada-endpoint)
- [Para las pantallas (Daniel)](#para-las-pantallas-daniel)

## Token y sesión

1. La app llama a `POST /api/auth/login` y recibe un `token`.
2. En cada llamada a `/api/usuarios/...` lo envía en el header:
   ```
   Authorization: Bearer eyJhbGciOiJIUzM4NCJ9...
   ```
3. El token **vence en 8 horas**. `expiraEn` (en UTC con `Z`) es el mismo instante que el `exp` del token, así que la app puede usar solo `expiraEn` para saber cuándo vence. Si vence, el servidor responde **401** y la app debe volver al login.
4. "Cerrar sesión" es borrar el token guardado en la app. No hay endpoint de logout.

Cómo interpretar los códigos:

| Código | Significa | Qué hace la app |
|---|---|---|
| 401 | Falta el token, es inválido, venció o la cuenta ya no existe | Borrar la sesión y volver al login |
| 403 | La cuenta está bloqueada, o el rol no tiene permiso | Mostrar `mensajes[0]`. Si dice "bloqueada", cerrar sesión |

El rol del token **no se usa para decidir permisos en el servidor**: en cada solicitud se lee el rol actual en la base. Si un administrador te cambia el rol, la app debe volver a pedir `GET /api/usuarios/me` (o iniciar sesión otra vez) para actualizar la pantalla.

## Roles y permisos

| Permiso | OPERADOR | SUPERVISOR | ANALISTA | ADMINISTRADOR |
|---|---|---|---|---|
| `REGISTRAR_MUESTRA` | Sí | No | No | No |
| `REVISAR_MUESTRA` | No | Sí | No | No |
| `ELIMINAR_MUESTRA` | No | Sí | No | No |
| `CONSULTAR_HISTORIAL` | Sí | Sí | Sí | Sí |
| `EXPORTAR` | No | Sí | Sí | Sí |
| `GESTIONAR_USUARIOS` | No | No | No | Sí |
| `EDITAR_PERFIL` | Sí | Sí | Sí | Sí |
| **Pantalla inicial** | `inicio` | `bandeja` | `dashboard` | `administracion` |

Los permisos y la pantalla inicial vienen en el login y en `/me`. La app tiene la misma tabla en Kotlin (`PerfilRol`) y muestra u oculta botones con `perfil.puede(Accion.GESTIONAR_USUARIOS)`. La ruta `administracion` ya está en `Rutas`, pero su pantalla todavía no existe: mientras tanto el administrador parte en Historial.

## Resumen de endpoints

| Método | Ruta | Quién | Respuestas |
|---|---|---|---|
| POST | `/api/auth/registro` | Público | 201, 400, 409 |
| POST | `/api/auth/login` | Público | 200, 400, 401, 403 |
| POST | `/api/auth/recuperar` | Público | 200, 400 |
| POST | `/api/auth/restablecer` | Público | 200, 400 |
| GET | `/api/roles` | Público | 200 |
| GET | `/api/usuarios/me` | Con token (todos) | 200, 401, 403 |
| PUT | `/api/usuarios/me` | Con token (todos) | 200, 400, 401, 403, 409 |
| POST | `/api/usuarios/me/clave` | Con token (todos) | 200, 400, 401, 403 |
| GET | `/api/usuarios/nombres` | Con token (todos, permiso `CONSULTAR_HISTORIAL`) | 200, 401, 403 |
| GET | `/api/usuarios` | ADMINISTRADOR | 200, 400, 401, 403 |
| PATCH | `/api/usuarios/{id}/rol` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| PATCH | `/api/usuarios/{id}/activo` | ADMINISTRADOR | 200, 400, 401, 403, 404, 409 |
| DELETE | `/api/usuarios/{id}` | ADMINISTRADOR | 204, 400, 401, 403, 404, 409 |

`{id}` es el **id numérico** del usuario (campo `id`), no el código `U1`. Con un id no numérico responde 400.

## Formato de error

Todos los errores tienen la misma forma que en el microservicio de muestras:

```json
{
  "status": 400,
  "error": "Bad Request",
  "mensajes": [
    "clave: La clave debe tener al menos un numero",
    "clave: La clave debe tener entre 8 y 64 caracteres"
  ],
  "fecha": "2026-12-09T19:59:20"
}
```

- En los errores de validación (400), cada mensaje empieza con el **nombre del campo** y dos puntos (`clave: ...`). La app puede separarlo para mostrar el error debajo del campo correcto. Los mensajes vienen ordenados alfabéticamente.
- En los demás errores hay un solo mensaje, sin nombre de campo, listo para mostrarse.
- `fecha` es la hora del servidor **sin zona** (`yyyy-MM-ddTHH:mm:ss`), igual que en el microservicio de muestras, para que los dos servicios devuelvan el error con el mismo formato. Solo sirve para revisar logs; la app no la usa.
- Los mensajes van **sin tildes** (el código del backend es ASCII). Si se quieren mostrar con tildes, la app puede traducir los conocidos con un mapa; si llega uno desconocido, se muestra tal cual.

Errores generales que pueden salir en cualquier endpoint:

| Código | Mensaje |
|---|---|
| 400 | `El cuerpo de la solicitud no es valido: revisa el JSON y los valores permitidos` (JSON mal formado, cuerpo vacío o un rol que no existe) |
| 404 | `La ruta no existe` |
| 405 | `El metodo X no esta permitido en esta ruta` |
| 415 | `El Content-Type enviado no esta soportado: usa application/json` |
| 500 | `Error interno del servidor` |

## Validaciones de los campos

Las mismas reglas conviene validarlas también en la app, para avisar antes de enviar.

| Campo | Regla | Mensaje (400) |
|---|---|---|
| `nombreUsuario` | Obligatorio | `nombreUsuario: El nombre de usuario es obligatorio` |
| | 3 a 30 caracteres | `nombreUsuario: El nombre de usuario debe tener entre 3 y 30 caracteres` |
| | Solo `A-Z a-z 0-9 . _ -`, sin espacios ni `@` | `nombreUsuario: El nombre de usuario solo puede tener letras, numeros, punto, guion y guion bajo, sin espacios` |
| `nombreCompleto` | Obligatorio | `nombreCompleto: El nombre completo es obligatorio` |
| | 3 a 80 caracteres | `nombreCompleto: El nombre completo debe tener entre 3 y 80 caracteres` |
| `correo` | Obligatorio | `correo: El correo es obligatorio` |
| | Formato `algo@dominio.ext` | `correo: El correo no tiene un formato valido` |
| | Máximo 120 | `correo: El correo no puede superar 120 caracteres` |
| `clave` / `nuevaClave` | Obligatoria | `clave: La clave es obligatoria` |
| | 8 a 64 caracteres | `clave: La clave debe tener entre 8 y 64 caracteres` |
| | Al menos una letra | `clave: La clave debe tener al menos una letra` |
| | Al menos un número | `clave: La clave debe tener al menos un numero` |
| `codigo` | 6 dígitos | `codigo: El codigo debe tener 6 digitos` |
| `usuario` (login) | Obligatorio | `usuario: El usuario o correo es obligatorio` |
| `claveActual` | Obligatoria | `claveActual: La clave actual es obligatoria` |
| `rol` | Obligatorio | `rol: El rol es obligatorio: OPERADOR, SUPERVISOR, ANALISTA o ADMINISTRADOR` |
| `activo` | Obligatorio | `activo: El campo activo es obligatorio (true o false)` |

- Una clave vacía produce varios mensajes a la vez (obligatoria, largo, letra y número).
- El nombre de usuario y el correo se guardan **en minúsculas y sin espacios al inicio o al final**, y se comparan sin distinguir mayúsculas: `Operador1` y `operador1` son el mismo usuario.
- La regla de la clave se aplica al registro, al restablecer y al cambiar la clave. Los usuarios demo tienen `1234` igual, y el login no valida el formato de la clave.

## Objeto Usuario

Lo devuelven el registro, el login (dentro de `usuario`), `/me`, el listado y los cambios de rol y estado. **Nunca incluye la clave ni su hash.**

```json
{
  "id": 1,
  "codigo": "U1",
  "nombreUsuario": "operador1",
  "nombreCompleto": "Operador Demo 01",
  "correo": "operador1@aquasample.test",
  "rol": "OPERADOR",
  "rolNombre": "Operador de muestreo",
  "activo": true,
  "permisos": ["REGISTRAR_MUESTRA", "CONSULTAR_HISTORIAL", "EDITAR_PERFIL"],
  "pantallaInicial": "inicio",
  "creadoEn": "2026-12-09T22:58:55Z",
  "actualizadoEn": "2026-12-09T22:58:55Z"
}
```

| Campo | Tipo | Para qué |
|---|---|---|
| `id` | Long | Para las rutas de administración (`/api/usuarios/{id}`) |
| `codigo` | String | `U1`, `U2`... Es el `operadorId` de las muestras |
| `rol` | String | `OPERADOR`, `SUPERVISOR`, `ANALISTA` o `ADMINISTRADOR` |
| `rolNombre` | String | Texto para mostrar (sin tildes) |
| `activo` | Boolean | `false` = bloqueado |
| `permisos` | Lista de String | Para mostrar u ocultar botones |
| `pantallaInicial` | String | Ruta de la app después del login |
| `creadoEn`, `actualizadoEn` | String | Fecha en UTC con `Z` (`2026-12-09T22:58:55Z`) |

---

## POST /api/auth/registro

Crea una cuenta. **Siempre queda como OPERADOR**; un administrador puede cambiarle el rol después. No inicia sesión: después del registro la app debe llamar al login (o llevar al usuario a la pantalla de login con el usuario ya escrito).

**Solicitud**

```json
{
  "nombreUsuario": "operador3",
  "nombreCompleto": "Operador Demo 03",
  "correo": "operador3@aquasample.test",
  "clave": "Clave2026"
}
```

**201 Created** (header `Location: /api/usuarios/6`): un [objeto Usuario](#objeto-usuario) con `"rol": "OPERADOR"`, `"codigo": "U6"` y `"pantallaInicial": "inicio"`.

**Errores**

| Código | Mensaje | Cuándo |
|---|---|---|
| 400 | Ver [validaciones](#validaciones-de-los-campos) | Algún campo no cumple |
| 409 | `El nombre de usuario ya existe` | Otro usuario ya lo tiene (sin importar mayúsculas) |
| 409 | `El correo ya esta registrado` | Otro usuario ya lo tiene |

## POST /api/auth/login

Inicia sesión con **nombre de usuario o correo** (si el texto tiene `@` se busca por correo).

**Solicitud**

```json
{ "usuario": "admin1", "clave": "1234" }
```

**200 OK**

```json
{
  "token": "eyJhbGciOiJIUzM4NCJ9.eyJpc3MiOiJhcXVhc2FtcGxlLXVzdWFyaW9zIiwic3ViIjoiNSIsImNvZGlnbyI6IlU1Iiwibm9tYnJlVXN1YXJpbyI6ImFkbWluMSIsInJvbCI6IkFETUlOSVNUUkFET1IiLCJpYXQiOjE3OTY4NTcxNjAsImV4cCI6MTc5Njg4NTk2MH0.firma",
  "tipo": "Bearer",
  "expiraEn": "2026-12-10T06:59:20Z",
  "usuario": {
    "id": 5,
    "codigo": "U5",
    "nombreUsuario": "admin1",
    "nombreCompleto": "Administrador Demo",
    "correo": "admin1@aquasample.test",
    "rol": "ADMINISTRADOR",
    "rolNombre": "Administrador",
    "activo": true,
    "permisos": ["CONSULTAR_HISTORIAL", "EXPORTAR", "GESTIONAR_USUARIOS", "EDITAR_PERFIL"],
    "pantallaInicial": "administracion",
    "creadoEn": "2026-12-09T22:58:55Z",
    "actualizadoEn": "2026-12-09T22:58:55Z"
  }
}
```

El token lleva dentro `sub` (id), `codigo`, `nombreUsuario`, `rol`, `iat` y `exp`. La app no necesita leerlo: todo eso ya viene en `usuario`.

**Errores**

| Código | Mensaje | Cuándo |
|---|---|---|
| 400 | `usuario: El usuario o correo es obligatorio` / `clave: La clave es obligatoria` | Campo vacío |
| 401 | `Usuario o clave incorrectos` | No existe o la clave no calza (mismo mensaje en ambos casos) |
| 403 | `Tu cuenta esta bloqueada. Contacta a un administrador` | Clave correcta pero la cuenta está bloqueada |

## POST /api/auth/recuperar

Pide un **código de 6 dígitos** que vence en **15 minutos**. Pedir uno nuevo invalida el anterior. El servidor guarda solo el hash BCrypt del código, nunca el código en claro.

**Solicitud**

```json
{ "correo": "operador1@aquasample.test" }
```

**200 OK** (modo demostración, el correo existe y la cuenta está activa)

```json
{
  "mensaje": "Si el correo esta registrado, se genero un codigo de recuperacion valido por 15 minutos",
  "minutosVigencia": 15,
  "codigo": "461803"
}
```

**200 OK** (el correo no existe o la cuenta está bloqueada): igual, pero **sin el campo `codigo`**.

```json
{
  "mensaje": "Si el correo esta registrado, se genero un codigo de recuperacion valido por 15 minutos",
  "minutosVigencia": 15
}
```

> **Modo demostración.** No hay envío de correos real, así que el servidor devuelve el código en la respuesta (`app.recuperacion.mostrar-codigo=true`). En la pantalla se puede mostrar como "Código de demostración: 461803" y pasar a la pantalla de restablecer con el correo ya escrito. En producción `codigo` nunca vendría: la app siempre debe tratarlo como opcional.

**Errores:** 400 si el correo está vacío o mal escrito.

## POST /api/auth/restablecer

Cambia la clave usando el código. El código es **de un solo uso**, **vence** a los 15 minutos y admite **5 intentos** fallidos.

**Solicitud**

```json
{
  "correo": "operador1@aquasample.test",
  "codigo": "461803",
  "nuevaClave": "NuevaClave2026"
}
```

**200 OK**

```json
{ "mensaje": "La clave se restablecio correctamente. Ya puedes iniciar sesion" }
```

**Errores (todos 400)**

| Mensaje | Cuándo |
|---|---|
| Ver [validaciones](#validaciones-de-los-campos) | Correo, código (6 dígitos) o nueva clave inválidos |
| `El codigo no es valido` | El correo no existe o nunca se pidió un código |
| `El codigo no es correcto` | El código no calza (suma un intento) |
| `Demasiados intentos fallidos. Solicita un codigo nuevo` | Quinto intento fallido: el código queda invalidado |
| `El codigo vencio. Solicita uno nuevo` | Pasaron más de 15 minutos |
| `El codigo ya fue usado o fue reemplazado. Solicita uno nuevo` | Ya se usó, o se pidió uno más nuevo |

## GET /api/roles

Público. Lista los cuatro roles con sus permisos. Sirve para el selector de rol en la pantalla de administración.

**200 OK**

```json
[
  {
    "rol": "OPERADOR",
    "nombre": "Operador de muestreo",
    "descripcion": "Registra las muestras en terreno y corrige las observadas",
    "pantallaInicial": "inicio",
    "permisos": ["REGISTRAR_MUESTRA", "CONSULTAR_HISTORIAL", "EDITAR_PERFIL"]
  },
  {
    "rol": "SUPERVISOR",
    "nombre": "Supervisor tecnico",
    "descripcion": "Revisa las muestras: las valida, las observa o las elimina",
    "pantallaInicial": "bandeja",
    "permisos": ["REVISAR_MUESTRA", "ELIMINAR_MUESTRA", "CONSULTAR_HISTORIAL", "EXPORTAR", "EDITAR_PERFIL"]
  },
  {
    "rol": "ANALISTA",
    "nombre": "Analista de datos",
    "descripcion": "Consulta el historial, el dashboard y exporta reportes",
    "pantallaInicial": "dashboard",
    "permisos": ["CONSULTAR_HISTORIAL", "EXPORTAR", "EDITAR_PERFIL"]
  },
  {
    "rol": "ADMINISTRADOR",
    "nombre": "Administrador",
    "descripcion": "Gestiona las cuentas y los permisos de los usuarios",
    "pantallaInicial": "administracion",
    "permisos": ["CONSULTAR_HISTORIAL", "EXPORTAR", "GESTIONAR_USUARIOS", "EDITAR_PERFIL"]
  }
]
```

## GET /api/usuarios/me

Con token. Devuelve el [objeto Usuario](#objeto-usuario) de quien inició sesión. Útil al abrir la app con un token guardado, para confirmar que sigue válido y traer el rol actualizado.

**Errores**

| Código | Mensaje |
|---|---|
| 401 | `Falta el token: envia el header Authorization: Bearer <token>` |
| 401 | `El header Authorization debe tener el formato Bearer <token>` |
| 401 | `El token no es valido o ya vencio. Inicia sesion de nuevo` |
| 401 | `La sesion ya no es valida: la cuenta no existe. Inicia sesion de nuevo` |
| 403 | `Tu cuenta esta bloqueada. Contacta a un administrador` |

Estos 401 y 403 pueden salir en **todos** los endpoints de `/api/usuarios`.

## PUT /api/usuarios/me

Con token. Edita el nombre completo y el correo. El nombre de usuario y el rol no se cambian aquí.

**Solicitud**

```json
{
  "nombreCompleto": "Operador Demo Uno",
  "correo": "operador1@aquasample.test"
}
```

**200 OK:** el [objeto Usuario](#objeto-usuario) actualizado.

**Errores**

| Código | Mensaje |
|---|---|
| 400 | Ver [validaciones](#validaciones-de-los-campos) |
| 409 | `El correo ya esta registrado` (lo tiene otra cuenta) |

## POST /api/usuarios/me/clave

Con token. Cambia la clave pidiendo la actual.

**Solicitud**

```json
{ "claveActual": "1234", "nuevaClave": "NuevaClave2026" }
```

**200 OK**

```json
{ "mensaje": "La clave se cambio correctamente" }
```

El token sigue sirviendo después del cambio.

**Errores (400)**

| Mensaje |
|---|
| Ver [validaciones](#validaciones-de-los-campos) (`nuevaClave: ...`) |
| `La clave actual no es correcta` |
| `La nueva clave debe ser distinta de la actual` |

> La clave actual incorrecta responde **400, no 401**, para que la app no confunda el error con una sesión vencida.

## GET /api/usuarios/nombres

Con token. Lo pueden usar los 4 roles: pide el permiso `CONSULTAR_HISTORIAL`, que tienen todos. Sirve para mostrar **quién registró cada muestra**: el `operadorId` de una muestra es el `codigo` del usuario.

Devuelve **todos** los usuarios ordenados por `id`, también los bloqueados (sus muestras siguen existiendo). Trae **solo** `codigo` y `nombreCompleto`: nada de correo, rol, estado ni id.

```
GET /api/usuarios/nombres
Authorization: Bearer eyJhbGciOiJIUzM4NCJ9...
```

**200 OK**

```json
[
  {"codigo": "U1", "nombreCompleto": "Operador Demo 01"},
  {"codigo": "U2", "nombreCompleto": "Operador Demo 02"},
  {"codigo": "U3", "nombreCompleto": "Supervisor Demo"},
  {"codigo": "U4", "nombreCompleto": "Analista Demo"},
  {"codigo": "U5", "nombreCompleto": "Administrador Demo"}
]
```

**Errores**

| Código | Cuándo |
|---|---|
| 401 | Sin token, o token inválido o vencido |
| 403 | La cuenta está bloqueada (`Tu cuenta esta bloqueada. Contacta a un administrador`) |

> La app guarda la lista en el teléfono para mostrar los nombres sin conexión. Si un código no está en la lista (por ejemplo, un usuario creado después), muestra el código.

## GET /api/usuarios

Solo ADMINISTRADOR. Lista los usuarios ordenados por `id`. Filtros opcionales:

| Parámetro | Valores | Ejemplo |
|---|---|---|
| `rol` | `OPERADOR`, `SUPERVISOR`, `ANALISTA`, `ADMINISTRADOR` | `/api/usuarios?rol=OPERADOR` |
| `activo` | `true`, `false` | `/api/usuarios?activo=false` (los bloqueados) |

**200 OK:** lista de [objetos Usuario](#objeto-usuario).

**Errores**

| Código | Mensaje |
|---|---|
| 400 | `El parametro rol tiene un valor invalido` / `El parametro activo tiene un valor invalido` |
| 403 | `Tu rol (Operador de muestreo) no tiene permiso para gestionar usuarios` (cambia el nombre del rol) |

## PATCH /api/usuarios/{id}/rol

Solo ADMINISTRADOR. Cambia el rol de otro usuario.

**Solicitud**

```json
{ "rol": "SUPERVISOR" }
```

**200 OK:** el [objeto Usuario](#objeto-usuario) con el rol, los permisos y la pantalla inicial nuevos. Si ya tenía ese rol, responde 200 sin cambios.

**Errores**

| Código | Mensaje |
|---|---|
| 400 | `rol: El rol es obligatorio: ...` o `El cuerpo de la solicitud no es valido...` (rol inexistente) |
| 403 | `Tu rol (...) no tiene permiso para gestionar usuarios` |
| 404 | `No existe el usuario con id 99` |
| 409 | `No puedes cambiar tu propio rol: pidele a otro administrador que lo haga` |
| 409 | `Debe quedar al menos un administrador activo` |

## PATCH /api/usuarios/{id}/activo

Solo ADMINISTRADOR. `false` bloquea la cuenta y `true` la desbloquea. Un usuario bloqueado no puede iniciar sesión y su token deja de servir de inmediato (403).

**Solicitud**

```json
{ "activo": false }
```

**200 OK:** el [objeto Usuario](#objeto-usuario) con `"activo": false`. Si ya estaba así, responde 200 sin cambios.

**Errores**

| Código | Mensaje |
|---|---|
| 400 | `activo: El campo activo es obligatorio (true o false)` |
| 403 | `Tu rol (...) no tiene permiso para gestionar usuarios` |
| 404 | `No existe el usuario con id 99` |
| 409 | `No puedes bloquear tu propia cuenta` |
| 409 | `Debe quedar al menos un administrador activo` |

## DELETE /api/usuarios/{id}

Solo ADMINISTRADOR. Elimina la cuenta y sus códigos de recuperación.

**204 No Content**, sin cuerpo.

**Errores**

| Código | Mensaje |
|---|---|
| 400 | `El parametro id tiene un valor invalido` (por ejemplo `/api/usuarios/U6`) |
| 403 | `Tu rol (...) no tiene permiso para gestionar usuarios` |
| 404 | `No existe el usuario con id 99` |
| 409 | `No puedes eliminar tu propia cuenta` |
| 409 | `Debe quedar al menos un administrador activo` |

> Este servicio no sabe si el usuario tiene muestras. Si las tiene, es mejor **bloquearlo**. La pantalla debería pedir confirmación antes de eliminar, nombrando al usuario.

---

## Qué pantalla usa cada endpoint

| Pantalla | Endpoints | Notas |
|---|---|---|
| Login | `POST /api/auth/login` | Campo "Usuario o correo" y "Clave". 401 → "Usuario o clave incorrectos". 403 → mostrar el mensaje de bloqueo. Al entrar, navegar a `usuario.pantallaInicial` y guardar `token`, `expiraEn` y `usuario` |
| Registro | `POST /api/auth/registro` y después `login` | Campos: nombre de usuario, nombre completo, correo, clave y confirmar clave (la confirmación se valida solo en la app). Mostrar cada `campo: mensaje` bajo su campo |
| Recuperar | `POST /api/auth/recuperar` | Siempre muestra `mensaje`. Si viene `codigo`, mostrarlo como "código de demostración". Botón para ir a Restablecer con el correo ya escrito |
| Restablecer | `POST /api/auth/restablecer` | Campos: correo, código de 6 dígitos, nueva clave y confirmar. Al terminar, volver al login |
| Perfil | `GET /api/usuarios/me`, `PUT /api/usuarios/me`, `POST /api/usuarios/me/clave` | Mostrar usuario, código, rol y permisos (solo lectura). Editar nombre y correo. Sección aparte para cambiar la clave. Botón Cerrar sesión (borra el token) |
| Administración | `GET /api/usuarios`, `GET /api/roles`, `PATCH .../rol`, `PATCH .../activo`, `DELETE ...` | Solo si `permisos` contiene `GESTIONAR_USUARIOS`. Lista con filtro por rol y por activo. En la fila del propio administrador, ocultar o deshabilitar cambiar rol, bloquear y eliminar |

En cualquier pantalla con token: **401 → borrar la sesión y volver al login**.

---

## Para las pantallas (Daniel)

Los ViewModels ya están listos en `app/.../viewmodel/`. La pantalla solo lee el `uiState` con `collectAsState()` y llama a sus funciones: no llama a Retrofit ni valida.

Reglas comunes:

- `errores: Map<CampoCuenta, String>` trae el mensaje que va debajo de cada campo (`isError` y `supportingText`). Se borra solo cuando el usuario escribe en ese campo.
- `error: String?` es el mensaje general: un 409, un 403, "No se pudo conectar con el servidor de usuarios" o un error del servidor sin campo.
- `cargando`, `guardando`, `cambiandoClave` y `procesandoId` sirven para deshabilitar botones o mostrar un indicador.
- `mensaje: String?` es una confirmación para un Snackbar. Después de mostrarla se llama a `mensajeMostrado()`.
- Los mensajes del servidor llegan sin tildes (por ejemplo "El codigo no es correcto"). La validación local sí tiene tildes.
- Si el servidor responde 401, la sesión se cierra sola y `AppNavegacion` vuelve al login. La pantalla no tiene que hacer nada.
- Las rutas ya están en `Rutas`: `REGISTRO`, `RECUPERAR_CLAVE`, `RESTABLECER_CLAVE`, `PERFIL` y `ADMINISTRACION`. Falta agregarlas al `NavHost` con su pantalla.
- La barra superior es `ui/components/BarraSesion.kt` y ya tiene el título de estas pantallas y la flecha de volver en Perfil, Registro y Recuperar. El ícono de perfil aparece solo cuando `Rutas.PERFIL` está en el `NavHost`: al agregar `composable(Rutas.PERFIL)`, aparece sin tocar nada más.
- Para pasar del login a otra pantalla se pueden agregar enlaces en `LoginScreen` cuando las pantallas existan. Hoy no tiene enlaces.

`CampoCuenta`: `NOMBRE_USUARIO`, `NOMBRE_COMPLETO`, `CORREO`, `CLAVE` (la clave nueva), `CONFIRMACION`, `CODIGO` y `CLAVE_ACTUAL`.

### Login (ya existe: `LoginScreen`)

| | |
|---|---|
| ViewModel | `LoginViewModel` (se crea en `AquaSampleApp` y lo comparten todas las pantallas) |
| UiState | `usuario`, `clave`, `cargando`, `restaurando`, `error`, `usuarioActual` |
| Funciones | `onUsuarioChange`, `onClaveChange`, `iniciarSesion()`, `cerrarSesion()` |
| Errores | "Ingresa usuario y contraseña", "Usuario o clave incorrectos", "Tu cuenta esta bloqueada. Contacta a un administrador", sin conexión |
| Navegación | Cuando `usuarioActual` deja de ser null, va a `Rutas.inicioDe(usuarioActual.rol)` |

Después del registro se puede llamar a `loginViewModel.onUsuarioChange(cuenta.nombreUsuario)` para dejar el usuario escrito.

### Registro (`Rutas.REGISTRO`)

| | |
|---|---|
| ViewModel | `RegistroViewModel` |
| UiState | `nombreUsuario`, `nombreCompleto`, `correo`, `clave`, `confirmacion`, `errores`, `error`, `cargando`, `cuentaCreada` |
| Funciones | `onNombreUsuarioChange`, `onNombreCompletoChange`, `onCorreoChange`, `onClaveChange`, `onConfirmacionChange`, `registrar()`, `registroMostrado()` |
| Errores de campo | Los de [validaciones](#validaciones-de-los-campos) y "Las claves no coinciden" |
| Errores generales | "El nombre de usuario ya existe", "El correo ya esta registrado" (409), sin conexión |
| Navegación | Cuando `cuentaCreada` no es null: volver a `Rutas.LOGIN` y llamar a `registroMostrado()` |

### Recuperar y restablecer (`Rutas.RECUPERAR_CLAVE` y `Rutas.RESTABLECER_CLAVE`)

Las dos pantallas usan el **mismo** `RecuperarClaveViewModel`, así el correo queda escrito. Se crea con `viewModel(navController.getBackStackEntry(Rutas.RECUPERAR_CLAVE))` o se declara arriba del NavHost, como `LoginViewModel`.

| | |
|---|---|
| UiState | `correo`, `codigo`, `nuevaClave`, `confirmacion`, `errores`, `error`, `cargando`, `mensaje`, `codigoDemo`, `codigoSolicitado`, `claveRestablecida` |
| Recuperar | `onCorreoChange`, `solicitarCodigo()`. Mostrar `mensaje` y, si `codigoDemo` no es null, "Código de demostración: 461803" |
| Restablecer | `onCodigoChange`, `onNuevaClaveChange`, `onConfirmacionChange`, `restablecer()` |
| Errores | "El código debe tener 6 dígitos", reglas de la clave, "El codigo no es correcto", "El codigo vencio. Solicita uno nuevo", "Demasiados intentos fallidos. Solicita un codigo nuevo" |
| Navegación | `codigoSolicitado` → ir a Restablecer. `claveRestablecida` → volver al login. Después de navegar, llamar a `navegacionHecha()` |

### Perfil (`Rutas.PERFIL`)

| | |
|---|---|
| ViewModel | `PerfilViewModel` (al crearse llama a `GET /me`) |
| UiState | `cuenta` (código, usuario, rol y `cuenta.permisos`), `cargando`, `nombreCompleto`, `correo`, `guardando`, `claveActual`, `nuevaClave`, `confirmacion`, `cambiandoClave`, `errores`, `error`, `mensaje` |
| Funciones | `cargar()` (reintentar), `onNombreCompletoChange`, `onCorreoChange`, `guardarPerfil()`, `onClaveActualChange`, `onNuevaClaveChange`, `onConfirmacionChange`, `cambiarClave()`, `mensajeMostrado()` |
| Errores | "El correo ya esta registrado" (409), "La clave actual no es correcta", "La nueva clave debe ser distinta de la actual", sin conexión |
| Cerrar sesión | `loginViewModel.cerrarSesion()` y navegar a `Rutas.LOGIN`, igual que el botón de la barra superior |

Sin conexión, `cuenta` queda en null, pero `nombreCompleto` y `correo` muestran los datos guardados en la sesión.

### Administración (`Rutas.ADMINISTRACION`)

| | |
|---|---|
| ViewModel | `AdministracionViewModel` (al crearse lista los usuarios) |
| UiState | `usuarios`, `filtroRol`, `filtroActivo`, `cargando`, `procesandoId`, `error`, `mensaje` |
| Funciones | `cambiarFiltroRol(rol?)`, `cambiarFiltroActivo(activo?)`, `cambiarRol(cuenta, rol)`, `cambiarActivo(cuenta, activo)`, `eliminar(cuenta)`, `puedeModificar(cuenta)`, `cargar()`, `mensajeMostrado()`, `errorMostrado()` |
| Selector de rol | `rolesDisponibles` (y `rol.etiqueta` para el texto) |
| Errores | "No puedes cambiar tu propio rol...", "Debe quedar al menos un administrador activo" (409), "No existe el usuario con id N" (404), "Tu rol no tiene permiso para gestionar usuarios", sin conexión |
| Navegación | Es la pantalla inicial del administrador. Al agregarla al NavHost, borrar el `if` marcado como TEMPORAL en `Rutas.inicioDe` |

En la fila donde `puedeModificar(cuenta)` es false (la propia), ocultar cambiar rol, bloquear y eliminar. Antes de `eliminar`, pedir confirmación nombrando al usuario.

---

Más detalle: [README del microservicio](../backend-usuarios/README.md) · [arquitectura](ARQUITECTURA.md) · [instalación](INSTALACION.md) · [índice](README.md)
