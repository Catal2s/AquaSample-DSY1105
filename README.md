# AquaSample

Aplicación móvil para registrar, contar y revisar muestras de choritos del caso **ALDEMAR SpA**, con cuatro roles: **Operador de Muestreo**, **Supervisor Técnico**, **Analista de Datos** y **Administrador** (proyecto académico — DSY1105, sección 004V, equipo La Brigada Fantasma 01).

El proyecto tiene tres partes:

|Parte|Carpeta|Puerto|Qué hace|
|-|-|-|-|
|App Android|`app/`|—|Kotlin, Jetpack Compose y Material 3 con MVVM. Funciona sin internet con Room y sincroniza cuando vuelve la conexión|
|Microservicio de muestras|`backend/`|8080|Spring Boot + H2: CRUD de muestras, fotos, cambios de estado y reportes|
|Microservicio de usuarios|`backend-usuarios/`|8081|Spring Boot + H2: registro, login con token JWT, recuperación de clave, perfil y administración de cuentas|

**Versión actual de la app:** 1.3.0 (`versionCode` 4). Ver [APK release firmada](#apk-release-firmada).

## Problema que aborda

En el muestreo de líneas de cultivo de choritos, el conteo y el registro se hacen de forma manual. Con alta densidad de individuos el proceso es lento y aparecen diferencias de conteo y registros incompletos. Además, los datos, las fotografías y las notas quedan repartidos en archivos distintos, lo que dificulta revisar, corregir y comparar el historial de una misma línea.

AquaSample permite registrar cada muestra con sus datos de trazabilidad (centro, tren, línea, fecha, hora y tramo), su conteo, una fotografía y sus observaciones, revisarla como supervisor y consultar el historial con su estado de revisión.

> MVP académico: todos los usuarios, centros, muestras y fotos son **ficticios**. No se usa información real de ALDEMAR.

## Integrantes

|Nombre|Rol|
|-|-|
|Javier Cataldo|Líder de Proyecto y Repositorio (Team Lead)|
|Cristobal Gonzalez|Desarrollador Core y Lógica (Backend)|
|Vicente Barrera|Analista de Calidad y Validaciones (QA Tester)|
|Daniel Vargas|Desarrollador de Interfaz y Flujos (Frontend / UI)|

## Planificación

Las tareas, responsables y avances del equipo se gestionan en Trello: **https://trello.com/b/3lAtfC5W/trello-aquasample**

La lista detallada de pendientes también está en [`TAREAS_P3.md`](TAREAS_P3.md).

## Funcionalidades

* **Login real** contra el microservicio de usuarios (token JWT, claves cifradas con BCrypt). La sesión queda guardada en el teléfono con DataStore y funciona sin internet mientras el token no venza.
* **Cuatro roles con permisos distintos** (Operador, Supervisor, Analista y Administrador), modelados con herencia y polimorfismo (`PerfilRol` + `perfil.puede(Accion.X)`). Cada rol tiene su pantalla inicial y su barra de navegación.
* **Registro de muestras** en tres pasos (datos, conteo y resumen), con validación por campo en el ViewModel y mensajes de error bajo cada campo.
* **Fecha y hora automáticas:** se marcan solas con el reloj del teléfono al abrir el formulario y se actualizan al enviar la muestra; el operador no las escribe.
* **Conteo asistido:** el operador marca cada individuo tocando la foto, puede deshacer la última marca y ajustar el total a mano. También hay conteo manual con botones +/− y calibre promedio opcional. La app **no** cuenta automáticamente.
* **Foto de la muestra** con **CameraX** (o la cámara del sistema como respaldo) o desde la **galería**; se guarda en la carpeta privada de la app, se ve con Coil y se puede ampliar. Es obligatoria para enviar la muestra.
* **Historial** con búsqueda de texto, filtros por fecha, centro, línea y estado de revisión, y **comparador** de muestras.
* **Dashboard** con indicadores: total de muestras, promedio de individuos, porcentaje validado, muestras por centro, estados de revisión y evolución en el tiempo.
* **Detalle de muestra** con todos sus datos, la foto, el comentario del supervisor y las **condiciones marinas de referencia** (API externa Open-Meteo Marine).
* **Revisión del supervisor:** bandeja de muestras por revisar, con acciones para aprobar, solicitar corrección (con comentario obligatorio) y eliminar.
* **Corrección del operador:** el operador puede marcar como corregida una muestra observada.
* **Funciona sin internet:** las muestras y fotos se guardan en Room y en la carpeta privada; quedan como "Pendiente de sincronización" y **WorkManager** las sube al backend cuando vuelve la conexión.
* **Reportes:** exportación a **PDF** de las muestras validadas y a **CSV** de las que se ven en el Historial.

## Identidad visual

![Logo de AquaSample](docs/diseno/logo.png)

|Color|HEX|Uso|
|-|-|-|
|Principal|`#00695C`|TopAppBar, botones principales, iconos activos|
|Secundario|`#26A69A`|Acentos, tarjetas de listado|
|Fondo|`#F4FAF9`|Fondo general de las pantallas|
|Texto|`#1B1B1B`|Texto principal|
|Adicional|`#FFB300`|Alertas y estado "pendiente" en la bandeja|

La paleta está aplicada en el tema de la app (`ui/theme/Color.kt` y `ui/theme/Theme.kt`), con versión para modo oscuro. El color dinámico de Android 12+ está desactivado para que la app mantenga siempre esta identidad.

## Arquitectura: MVVM

### Vista general

```mermaid
flowchart LR
    subgraph telefono["Teléfono Android"]
        ui["Pantallas Compose"] --> vm["ViewModels<br/>(StateFlow)"]
        vm --> repo["Repositories"]
        repo --> room[("Room<br/>aquasample.db")]
        repo --> fotos[("Fotos en<br/>carpeta privada")]
        repo --> ds[("DataStore<br/>sesión")]
        wm["WorkManager"] --> repo
    end
    repo -- "Retrofit<br/>REST + X-Rol" --> muestras["Microservicio de muestras<br/>backend/ :8080<br/>H2"]
    repo -- "Retrofit<br/>REST + JWT" --> usuarios["Microservicio de usuarios<br/>backend-usuarios/ :8081<br/>H2"]
    repo -- "Retrofit" --> meteo["Open-Meteo Marine<br/>(API externa)"]
```

Los tres servicios remotos usan clientes Retrofit separados (`ClienteBackend`, `ClienteUsuarios` y `ClienteOpenMeteo`), así una falla en uno no afecta a los otros. Más detalle en [`docs/ARQUITECTURA.md`](docs/ARQUITECTURA.md).

### Paquetes de la app

```
app/src/main/java/com/example/aquasample/
├── MainActivity.kt          → inicializa la base de datos y la sesión, aplica el tema y carga AquaSampleApp
├── model/                   → entidades de datos y roles (PerfilRol)
├── data/                    → repositorios, datos ficticios, fotos y exportación a CSV y PDF
│   ├── local/               → Room: entidades, DAOs, base de datos y migraciones
│   ├── remote/backend/      → Retrofit del microservicio de muestras
│   ├── remote/usuarios/     → Retrofit del microservicio de usuarios e interceptor del token
│   ├── remote/marina/       → Retrofit de Open-Meteo Marine (API externa)
│   ├── sesion/              → sesión guardada en DataStore y nombres de operadores
│   └── sync/                → sincronización con el backend y Worker de WorkManager
├── viewmodel/               → ViewModels y estado de las pantallas (StateFlow)
└── ui/
    ├── navigation/          → Rutas y NavHost (AppNavegacion)
    ├── screens/             → una pantalla por archivo
    ├── components/          → componentes reutilizables
    └── theme/               → colores, tipografía y tema Material 3
```

* **Model:** clases de datos sin lógica de pantalla.
* **ViewModel:** guarda el estado (`UiState` + `StateFlow`), valida los campos y llama al repositorio.
* **View (Compose):** las pantallas observan el estado con `collectAsState()` y envían las acciones del usuario al ViewModel.
* **Repository:** `MuestraRepository` guarda y lee las muestras desde Room (SQLite) y las expone como `StateFlow`, así las pantallas se actualizan solas y los datos se conservan al cerrar la app. También encola la sincronización con el backend. `UsuariosRepository` y `SesionRepository` manejan las cuentas y la sesión, y `CondicionesMarinasRepository` consulta la API externa.

### Modelos principales (`model/`)

|Modelo|Descripción|
|-|-|
|`Usuario`|Usuario de la sesión: id, nombre, usuario y rol (lo entrega el microservicio de usuarios)|
|`Rol`|`OPERADOR`, `SUPERVISOR`, `ANALISTA` o `ADMINISTRADOR`|
|`PerfilRol`|Clase sellada con un objeto por rol (`Operador`, `Supervisor`, `Analista`, `Administrador`). Cada uno sobrescribe sus permisos y su pantalla inicial; las pantallas preguntan `perfil.puede(Accion.X)` en vez de comparar el rol (polimorfismo)|
|`Sesion`|Usuario y token JWT guardados en DataStore, con su fecha de vencimiento|
|`Centro`|Centro de cultivo|
|`Tren`|Tren de cultivo, pertenece a un centro|
|`Linea`|Línea de cultivo, pertenece a un tren|
|`Muestra`|Centro, tren, línea, fecha, hora, tramo, operador, conteo, observaciones, estado, comentario del supervisor y `fotoUri` (ruta de la foto de la muestra)|
|`Conteo`|Cantidad de individuos y calibre promedio (opcional)|
|`EstadoRevision`|`PENDIENTE`, `OBSERVADO`, `CORREGIDO` o `VALIDADO`|
|`EstadoSincronizacion`|Si la muestra ya está en el backend, está pendiente de subir o tuvo un error|
|`CondicionesMarinas`|Altura y período de ola, dirección y temperatura del mar que entrega Open-Meteo Marine|

### ViewModels (`viewmodel/`)

|ViewModel|Pantallas|Responsabilidad|
|-|-|-|
|`LoginViewModel`|Login|Valida los campos, inicia sesión contra el microservicio de usuarios, guarda la sesión y la cierra|
|`MuestraViewModel`|Nueva muestra, Conteo, Resumen, Inicio, Detalle, Bandeja|Formulario compartido de la muestra, validaciones (foto obligatoria; fecha y hora se marcan automáticamente), envío a revisión y acciones de revisión (aprobar, solicitar corrección, marcar corregida)|
|`HistorialViewModel`|Historial|Búsqueda de texto y filtros por fecha, centro, línea y estado de revisión|
|`SincronizacionViewModel`|Historial (botón Sincronizar)|Sincroniza a mano y traduce el resultado a un mensaje para el usuario|
|`CondicionesMarinasViewModel`|Detalle de muestra|Pide las condiciones marinas del día y expone los estados cargando, éxito, error y sin conexión|
|`RegistroViewModel`, `RecuperarClaveViewModel`, `PerfilViewModel`, `AdministracionViewModel`|Registro, recuperar clave, perfil y administración de cuentas|Validan cada campo y llaman al microservicio de usuarios. Las pantallas que los usan se integran desde la rama `feature/pantallas-usuarios`|

## Pantallas implementadas

|Pantalla|Archivo|Qué hace|
|-|-|-|
|Login|`LoginScreen.kt`|Ingreso con usuario o correo y contraseña contra el microservicio de usuarios; el rol lo entrega el servidor|
|Inicio|`InicioScreen.kt`|Saludo, botón "Registrar nueva muestra" (operador) y lista de muestras|
|Nueva muestra|`NuevaMuestraScreen.kt`|Centro, tren, línea, fecha y hora automáticas (solo lectura), tramo y observaciones, con validación|
|Conteo|`ConteoScreen.kt`|Conteo de individuos con botones +/−, calibre opcional y foto de la muestra (cámara o galería)|
|Resumen|`ResumenScreen.kt`|Revisión de los datos y la foto, y envío de la muestra a revisión|
|Historial|`HistorialScreen.kt`|Búsqueda, filtros y exportación a CSV|
|Bandeja de revisión|`BandejaSupervisorScreen.kt`|Home del supervisor: muestras pendientes y corregidas por revisar|
|Detalle de muestra|`DetalleMuestraScreen.kt`|Datos completos de la muestra, su foto, condiciones marinas de referencia y acciones de revisión o eliminación según el rol|
|Dashboard|`DashboardScreen.kt`|Indicadores de las muestras por período: totales, promedio, porcentaje validado, por centro, por estado y evolución en el tiempo. Pantalla inicial del Analista|

Todas las pantallas comparten una barra superior con el nombre y el rol del usuario y el botón para cerrar sesión (`ui/components/BarraSesion.kt`).

Componentes Material 3 utilizados: `Scaffold`, `TopAppBar`, `NavigationBar`, `Card`, `Button`, `OutlinedButton`, `TextButton`, `IconButton`, `OutlinedTextField`, `DropdownMenu`, `FilterChip`, `Surface`, `AlertDialog`, `HorizontalDivider` y `Text`.

### Usuarios de prueba

|Usuario|Clave|Rol|
|-|-|-|
|`operador1`|`1234`|Operador de muestreo|
|`operador2`|`1234`|Operador de muestreo|
|`supervisor1`|`1234`|Supervisor técnico|
|`analista1`|`1234`|Analista de datos|

**Qué puede hacer cada rol:**

|Rol|Pantalla inicial|Puede|
|-|-|-|
|Operador|Inicio|Registrar muestras, ver sus propios envíos y marcar como corregida una muestra observada|
|Supervisor|Bandeja de revisión|Ver todas las muestras, aprobarlas, solicitar corrección y eliminarlas|
|Analista|Dashboard|Solo consulta: dashboard, historial con filtros y comparador, y exportar a CSV o PDF. No crea ni modifica muestras|

La primera vez que se abre la app se cargan 5 muestras ficticias de ejemplo con distintos estados de revisión, para que Inicio e Historial muestren datos desde el primer ingreso.

## Persistencia local con Room

Las muestras se guardan en una base de datos SQLite con Room (`aquasample.db`, tabla `muestras`), por lo que se conservan al cerrar y volver a abrir la app. La primera vez que se abre, si la tabla está vacía, se cargan las muestras ficticias de ejemplo.

|Pieza|Archivo|Qué hace|
|-|-|-|
|Entidad|`data/local/MuestraEntity.kt`|Define la tabla `muestras`. Guarda los ids de centro, tren, línea y operador (el catálogo ficticio está en `DatosFicticios`) y el estado como texto. Incluye funciones para convertir entre entidad y modelo `Muestra`|
|DAO|`data/local/MuestraDao.kt`|Consultas SQL: listar (como `Flow`), buscar por id, contar, insertar y actualizar el estado|
|Base de datos|`data/local/AppDatabase.kt`|Une la entidad con el DAO y crea el archivo de la base de datos|
|Repositorio|`data/MuestraRepository.kt`|Intermediario entre los ViewModels y Room. Expone las muestras como `StateFlow` y escribe en segundo plano con corrutinas|

Flujo de un dato: el ViewModel llama al repositorio, el repositorio convierte la muestra a entidad y el DAO la inserta. Como el listado es un `Flow`, la interfaz se actualiza sola cuando cambia la tabla. De la foto, en la base de datos se guarda solo su ruta (`fotoUri`); el archivo queda en la carpeta privada de la app.

### Reintento automático con WorkManager

Al abrir la app y después de cada cambio local (guardar, revisar o eliminar una muestra), `data/sync/ProgramadorSincronizacion.kt` encola un trabajo único llamado `sincronizacion-pendientes` con la restricción `NetworkType.CONNECTED`. Si el teléfono está sin internet, WorkManager espera; cuando vuelve la conexión, `data/sync/SincronizacionWorker.kt` llama a `MuestraRepository.sincronizarPendientes()`.

* `ExistingWorkPolicy.APPEND_OR_REPLACE` evita duplicar la cola y no pierde un guardado nuevo mientras el Worker anterior sigue corriendo.
* Si queda algo pendiente, el Worker devuelve `Result.retry()` con backoff exponencial desde 30 segundos; si ya no queda nada, devuelve `Result.success()`.
* El botón **Sincronizar** del Historial se mantiene como respaldo manual, y cada cambio local sigue intentando subir en el momento.
* Las muestras no se duplican al reintentar porque el `PUT` usa el id local de la muestra.

## Recursos del dispositivo

La app integra estos recursos del teléfono en el registro de la muestra:

|Recurso|Dónde se usa|Cómo funciona|Permisos|
|-|-|-|-|
|**Cámara**|Conteo → "Tomar foto"|Abre una pantalla de captura propia con **CameraX** (`PreviewView` + `ImageCapture`). Si CameraX no puede iniciarse o se rechaza el permiso, cae automáticamente a la app de cámara del sistema (`ActivityResultContracts.TakePicture()`). La foto se guarda en la carpeta privada de la app (`filesDir/fotos`)|`CAMERA` (se pide al usar la cámara; si se rechaza, se usa la cámara del sistema)|
|**Galería**|Conteo → "Galería"|Abre el selector de fotos del sistema con `ActivityResultContracts.PickVisualMedia()` y copia la imagen elegida a la carpeta privada de la app, porque el acceso que entrega la galería es temporal|No requiere permisos: el selector del sistema solo entrega la imagen elegida|
|**Fecha y hora**|Nueva muestra → recuadro «Fecha y hora del registro»|Se marcan automáticamente con el reloj del teléfono al abrir el formulario y otra vez al enviar, así la muestra queda con el momento exacto del registro. No se pueden editar, lo que evita errores de digitación|No requiere permisos|
|**Documentos**|Historial → "Exportar a CSV"|El usuario elige dónde guardar el archivo con `ActivityResultContracts.CreateDocument` (ver [Exportación a CSV](#exportación-a-csv))|No requiere permisos|

La foto es obligatoria: si falta, la app no avanza y muestra "Adjunta o toma una foto de la muestra". Implementación en `ui/components/Fotos.kt`, `ui/components/CamaraCaptura.kt`, `data/FotoStorage.kt` y `viewmodel/MuestraViewModel.kt`. Solo se usan fotos de prueba, sin personas ni datos identificables.

La vista previa carga la foto con **Coil 3** (`AsyncImage` sobre el archivo local) para no bloquear la interfaz y reutilizar la caché, y permite **zoom de 1x a 5x** con pellizco y arrastre (`transformable` + `graphicsLayer`). El arrastre solo se activa cuando la foto está ampliada, para no robar el desplazamiento de la pantalla.

## Revisión del supervisor

En el detalle de una muestra (se llega desde la bandeja del supervisor, el Inicio o el Historial):

* **Supervisor:** en muestras *Pendientes* o *Corregidas* aparece el panel "Revisión del supervisor". **Aprobar muestra** la pasa a *Validado*. **Solicitar corrección** la pasa a *Observado* y exige un comentario; si está vacío se muestra un mensaje de error.
* **Operador:** en sus muestras *Observadas* puede ver el comentario del supervisor y presionar **Marcar como corregida**, con lo que vuelve a la bandeja del supervisor con estado *Corregido*.

Todos los cambios de estado se guardan en Room.

## Exportación a CSV

En el Historial, el botón **Exportar a CSV** abre el selector de documentos de Android (`ActivityResultContracts.CreateDocument`) para elegir dónde guardar `muestras_aquasample.csv`. No requiere permisos, porque la app solo escribe en el archivo que el usuario elige.

* Exporta las muestras que se ven en pantalla: si hay filtros o búsqueda activos, solo esas.
* Columnas: id, centro, tren, línea, fecha, hora, tramo, operador, individuos, calibre, estado, observaciones y comentario del supervisor.
* Separador `;` y codificación UTF-8 con BOM, para que Excel en español lo abra en columnas y con tildes correctas.
* Implementación en `data/ExportadorCsv.kt`.

## Exportación a PDF (muestras validadas)

En el Historial, el botón **Exportar validadas a PDF (N)** genera un reporte con las muestras **validadas por el supervisor** que se ven en pantalla (respeta la búsqueda y los filtros). Si no hay validadas, el botón queda desactivado y dice «Sin muestras validadas para PDF».

* Se guarda con el mismo selector de documentos de Android (`CreateDocument("application/pdf")`), sin permisos extra.
* Columnas: ID, fecha y hora, centro, tren, línea, tramo (m), individuos, calibre (mm), observaciones y estado.
* Hoja A4 horizontal con el color principal de la app, un resumen (cantidad de muestras, total y promedio de individuos) y más páginas si las filas no caben.
* Se dibuja con `PdfDocument`, que viene incluido en Android (no usa librerías externas).
* Implementación: `data/ReporteMuestras.kt` (qué va en el reporte) y `data/GeneradorPdf.kt` (cómo se dibuja).
* Ejemplo generado por la app: [`docs/evidencias/pruebas/reporte_validadas_ejemplo.pdf`](docs/evidencias/pruebas/reporte_validadas_ejemplo.pdf).

## Backend propio: microservicios

Son dos proyectos Spring Boot independientes, cada uno con su base de datos **H2 guardada en archivo** (los datos se conservan al reiniciar) y su documentación **Swagger / OpenAPI**. Se levantan con `.\mvnw.cmd spring-boot:run` dentro de cada carpeta (ver [Cómo ejecutar el proyecto](#cómo-ejecutar-el-proyecto)).

|Microservicio|Swagger UI|OpenAPI (JSON)|Consola H2|
|-|-|-|-|
|Muestras (`backend/`)|http://localhost:8080/swagger-ui.html|http://localhost:8080/v3/api-docs|http://localhost:8080/h2-console|
|Usuarios (`backend-usuarios/`)|http://localhost:8081/swagger-ui.html|http://localhost:8081/v3/api-docs|http://localhost:8081/h2-console|

### Microservicio de muestras (puerto 8080)

Entidad `Muestra` (tabla `muestras`) con los mismos campos que la app, su estado de revisión, el comentario del supervisor y los datos de la foto. Las operaciones de escritura exigen el header `X-Rol` y el servicio valida qué rol puede hacer cada acción. Contrato completo en [`docs/API_CONTRATO.md`](docs/API_CONTRATO.md).

|Método|Ruta|Qué hace|Rol|
|-|-|-|-|
|`GET`|`/api/muestras`|Lista las muestras, con filtros opcionales por centro, tren, línea, estado y rango de fechas|Todos|
|`GET`|`/api/muestras/{id}`|Obtiene una muestra|Todos|
|`POST`|`/api/muestras`|Crea una muestra|Operador|
|`PUT`|`/api/muestras/{id}`|Crea o actualiza una muestra con el id local (la app sincroniza así, sin duplicar)|Operador|
|`PATCH`|`/api/muestras/{id}/estado`|Cambia el estado de revisión: aprobar, solicitar corrección (con comentario) o marcar corregida|Supervisor / Operador|
|`DELETE`|`/api/muestras/{id}`|Elimina una muestra|Supervisor|
|`POST`|`/api/muestras/{id}/foto`|Sube la foto de la muestra (multipart)|Operador|
|`GET`|`/api/muestras/{id}/foto`|Descarga la foto|Todos|
|`GET`|`/api/reportes/resumen`|Indicadores: total de muestras e individuos, y conteo por estado y por centro|Todos|
|`GET`|`/api/reportes/validadas`|Muestras validadas, para exportar a PDF o Excel|Todos|

### Microservicio de usuarios (puerto 8081)

Usuarios con roles modelados con herencia y polimorfismo (clase abstracta `PerfilRol` y subclases `Operador`, `Supervisor`, `Analista` y `Administrador`). Las claves y los códigos de recuperación se guardan cifrados con **BCrypt** y las rutas protegidas exigen un **token JWT** en el header `Authorization`. Contrato completo en [`docs/API_USUARIOS.md`](docs/API_USUARIOS.md).

|Método|Ruta|Qué hace|Acceso|
|-|-|-|-|
|`POST`|`/api/auth/registro`|Crea una cuenta|Público|
|`POST`|`/api/auth/login`|Inicia sesión y entrega el token JWT|Público|
|`POST`|`/api/auth/recuperar`|Genera un código para recuperar la clave|Público|
|`POST`|`/api/auth/restablecer`|Cambia la clave con el código|Público|
|`GET`|`/api/roles`|Lista los roles y sus permisos|Público|
|`GET`|`/api/usuarios/nombres`|Nombres de los operadores (para mostrar "Operador Demo 01" en vez de "U1")|Con token|
|`GET` / `PUT`|`/api/usuarios/me`|Ver y editar el propio perfil|Con token|
|`POST`|`/api/usuarios/me/clave`|Cambiar la propia clave|Con token|
|`GET`|`/api/usuarios`|Listar cuentas|Administrador|
|`PATCH`|`/api/usuarios/{id}/rol`|Cambiar el rol de una cuenta|Administrador|
|`PATCH`|`/api/usuarios/{id}/activo`|Bloquear o desbloquear una cuenta|Administrador|
|`DELETE`|`/api/usuarios/{id}`|Eliminar una cuenta|Administrador|

### Cómo se conecta la app

* **Muestras:** `data/remote/backend/AquaSampleApi.kt` (Retrofit) + `data/sync/SincronizadorMuestras.kt`. La app guarda primero en Room y después sube los cambios: crear o editar (`PUT`), cambiar estado (`PATCH`), eliminar (`DELETE`) y la foto (`POST` multipart). Al sincronizar también baja las muestras del servidor (`GET`).
* **Usuarios:** `data/remote/usuarios/UsuariosApi.kt` (Retrofit) + `data/UsuariosRepository.kt`. `InterceptorToken` agrega el token JWT a cada petición.
* Las URLs se configuran en `local.properties` con `backend.url` y `usuarios.url` (ver [`docs/INSTALACION.md`](docs/INSTALACION.md)).

## API externa: Open-Meteo Marine

En el detalle de cada muestra, la tarjeta **"Condiciones marinas de referencia"** muestra la altura y el período de ola, la dirección de las olas y la temperatura del mar del día de la muestra, para la ubicación aproximada de su centro.

* `GET https://marine-api.open-meteo.com/v1/marine`, sin clave ni cuenta.
* Cliente Retrofit propio (`data/remote/marina/OpenMeteoMarineApi.kt` y `ClienteOpenMeteo`), **separado de los clientes de los microservicios**: si Open-Meteo falla, la sincronización de muestras no se ve afectada.
* `CondicionesMarinasViewModel` expone los estados cargando, éxito, error y sin conexión, y la tarjeta permite reintentar.
* **Son estimaciones referenciales de un modelo, no mediciones del centro de cultivo.** Las coordenadas de los centros son ficticias y aproximadas (`UbicacionesCentros.kt`). La tarjeta siempre lo advierte.

Detalle de parámetros y variables en [`docs/API_EXTERNA.md`](docs/API_EXTERNA.md).

## Pruebas y cobertura

Las pruebas siguen la Guía 15 del curso: **Kotest** (`StringSpec`) sobre JUnit 5 para la lógica, **MockK** para simular dependencias, **kotlinx-coroutines-test** (`runTest`) para el código con corrutinas y **Compose UI Test** para las pantallas.

### Pruebas unitarias (`app/src/test`): 293 pruebas

La tabla resume las del formulario, el historial, el login y la exportación. Las de sincronización, API externa y Room están en `data/sync`, `MuestraRepositorySyncTest` y `CondicionesMarinas*Test`.

| Archivo | Pruebas | Qué valida |
|---|---|---|
| `viewmodel/MuestraViewModelSpec` | 21 | Formulario de muestra: centro → tren → línea, fecha y hora automáticas (se marcan con el reloj y se actualizan al enviar), tramo, conteo, calibre, foto obligatoria, envío a revisión y acciones del supervisor. El repositorio se simula con MockK y se verifica qué se guarda |
| `viewmodel/HistorialViewModelSpec` | 12 | Búsqueda sin tildes, filtros por operador, fechas, centro, línea y estado, errores de fecha y actualización automática de la lista |
| `viewmodel/LoginViewModelSpec` | 6 | Campos vacíos, clave incorrecta, detección del rol (incluido el Analista) y cierre de sesión |
| `ui/navigation/RutasSpec` | 5 | Pantalla inicial de cada rol: Operador en Inicio, Supervisor en la Bandeja y Analista en el Dashboard |
| `data/MuestraRepositorySpec` | 7 | Conversión entre Room y el modelo, siguiente id, guardar y cambiar estado (DAO simulado con MockK), muestras pendientes |
| `data/MuestraRepositoryProgramadorTest` | 3 | Que guardar, cambiar estado y eliminar programen el reintento con WorkManager (sin Android ni teléfono) |
| `data/ExportadorCsvSpec` | 5 | Formato CSV, celdas con `;`, comillas o fórmulas, y errores al escribir el archivo |
| `data/ReporteMuestrasSpec` | 6 | Contenido del reporte PDF: solo validadas, columnas, resumen y formato de decimales |
| `ExampleUnitTest` | 1 | Prueba de ejemplo de la plantilla |

### Pruebas en el dispositivo (`app/src/androidTest`): 7 pruebas

| Archivo | Qué valida |
|---|---|
| `FormulariosScreenTest` (Compose UI Test) | Nueva muestra sin datos muestra el error bajo cada campo; un tramo en 0 es inválido y el error desaparece al corregirlo; Login sin datos y con clave incorrecta muestra el mensaje |
| `GeneradorPdfTest` | El PDF generado es un archivo PDF válido y agrega páginas cuando hay muchas muestras |
| `ExampleInstrumentedTest` | Prueba de ejemplo de la plantilla |

### Pruebas de los microservicios: 186 pruebas

| Microservicio | Pruebas | Qué valida |
|---|---|---|
| `backend/` (muestras) | 41 | Permisos por rol, cambios de estado (validar, observar con comentario, corregir), sincronización sin duplicar ids, validación de fotos y respuestas de error del controlador (`@WebMvcTest`) |
| `backend-usuarios/` | 145 | Permisos por rol con polimorfismo, token JWT, cifrado BCrypt, servicios de registro, login y recuperación con límite de intentos, endpoints y el flujo completo de una cuenta |

Se ejecutan con `.\mvnw.cmd test` dentro de cada carpeta. Todas pasan (medido el 10-12-2026).

### Cómo ejecutarlas

```bash
# Pruebas unitarias + reporte de cobertura (HTML en app/build/reports/jacoco/reporteCobertura/html/index.html)
./gradlew :app:reporteCobertura

# Falla si la cobertura de líneas de ViewModel y Repository baja del 90 %
./gradlew :app:verificarCobertura

# Pruebas de interfaz (requiere un emulador o teléfono conectado)
./gradlew :app:connectedDebugAndroidTest
```

En Android Studio también se pueden correr con clic derecho sobre la carpeta `test` o `androidTest` → **Run Tests**.

### Cobertura (JaCoCo)

**93,2 % de las líneas** de la lógica evaluable (1517 de 1628), sobre el 90 % exigido.

* Se mide `viewmodel/` y `data/` (ViewModels, Repository, exportación, mapeo de Room y sincronización).
* Se excluyen las clases que solo funcionan dentro de Android y que no pueden correr en una prueba unitaria: el código generado por Room, `AppDatabase`, `FotoStorage` (archivos y Bitmap) y `GeneradorPdf` (se prueba en el dispositivo con `GeneradorPdfTest`).
* Las líneas sin cubrir son las que necesitan Android o red real: la inicialización de Room y DataStore, `ProgramadorSincronizacion` y `SincronizacionWorker` (WorkManager), `LectorFotosAndroid`, `ClienteBackend`, `ClienteOpenMeteo` y los clientes HTTP de usuarios. Se dejan dentro del cálculo, sin excluirlas; aun así la cobertura supera el 90 %.
* Se usa JaCoCo y no Kover porque Kover 0.9 no detecta las clases compiladas con el Kotlin integrado de AGP 9 (el reporte salía vacío).

### Por qué estas pruebas dan confianza

* **Seguridad de los datos:** las validaciones impiden guardar muestras incompletas, con fechas futuras o conteos inválidos, y el CSV neutraliza celdas que Excel podría ejecutar como fórmula.
* **Estabilidad:** si alguien cambia una regla del formulario o de los filtros, la prueba correspondiente falla antes de llegar a `main`.
* **Confiabilidad:** al simular el repositorio con MockK se comprueba exactamente qué datos se guardan y qué estado recibe cada muestra en la revisión del supervisor.

## Flujo de navegación actual

Implementado con **Navigation Compose** (`NavController` + `NavHost`, rutas en `ui/navigation/Rutas.kt`):

```mermaid
flowchart LR
    login["Login"] -->|Operador| inicio["Inicio"]
    login -->|Supervisor| bandeja["Bandeja de revisión"]
    login -->|Analista| dashboard["Dashboard"]
    login -->|Administrador| historial
    dashboard <-->|"NavigationBar"| historial
    inicio --> nueva["Nueva muestra"]
    nueva --> conteo["Conteo y foto"]
    conteo --> resumen["Resumen"]
    resumen -->|"Enviar a revisión"| inicio
    resumen -->|"Editar datos"| nueva
    inicio <-->|"NavigationBar"| historial["Historial"]
    bandeja <-->|"NavigationBar"| historial
    inicio --> detalle["Detalle de muestra"]
    historial --> detalle
    bandeja --> detalle
    detalle -->|"Supervisor: aprobar o solicitar corrección"| bandeja
    inicio -->|"Cerrar sesión"| login
```

* **NavigationBar del operador:** Inicio · Nueva muestra · Historial · Dashboard.
* **NavigationBar del supervisor:** Bandeja · Historial · Dashboard.
* **NavigationBar del analista y del administrador:** Historial · Dashboard. El administrador parte en el Historial hasta que se integre la pantalla de Administración.
* La pantalla inicial de cada rol la decide `Rutas.inicioDe(rol)` a partir de `PerfilRol`.
* Desde Conteo, Resumen y Detalle se puede volver con el botón de la TopAppBar o con el botón "atrás" del teléfono.
* Si faltan campos obligatorios, la app no avanza y muestra el error debajo del campo.

## Flujo de usuario diseñado (Diagrama de Actividad UML — Clase 2)

```mermaid
flowchart TD
    start(("Inicio")) --> login["Pantalla de Login:<br/>iniciar sesion"]
    login --> dec1{"¿Que rol tiene<br/>el usuario?"}

    dec1 -->|Operador| formOp["Home Operador:<br/>completar formulario de<br/>la muestra y adjuntar foto"]
    formOp --> dec2{"¿Datos y foto<br/>completos?"}
    dec2 -->|No| errOp["Mostrar mensaje<br/>de error de validacion"]
    errOp --> formOp
    dec2 -->|Si| enviar["Enviar muestra<br/>a revision"]
    enviar --> merge((" "))

    dec1 -->|Supervisor| bandeja["Home Supervisor:<br/>ver bandeja de<br/>muestras pendientes"]
    bandeja --> seleccionar["Seleccionar una<br/>muestra pendiente"]
    seleccionar --> detalle["Detalle de Validacion:<br/>revisar datos y<br/>fotografia de la muestra"]
    detalle --> dec3{"¿Aprueba la<br/>muestra?"}
    dec3 -->|Si| aprobar["Marcar muestra<br/>como aprobada"]
    aprobar --> merge
    dec3 -->|"No (solicitar<br/>correccion)"| corregir["Registrar observacion<br/>y notificar al operador"]
    corregir --> merge

    merge --> stop(("Fin"))
```

> El flujo diseñado está implementado completo: formulario con foto obligatoria, bandeja del supervisor y revisión con aprobación o solicitud de corrección.

### Wireframes

Ver diseños en `docs/diseno/interfaces/`:

* Pantalla de Login — `wireframe_1_login.png`
* Home Operador — `wireframe_2_home_operador.png`
* Home Supervisor — `wireframe_3_home_supervisor.png`
* Detalle de Validación — `wireframe_4_detalle_validacion.png`

> Interfaces generadas con Stitch IA y ajustadas por el equipo a la paleta de AquaSample.

## Capturas y pruebas de la aplicación

Las capturas están en [`docs/capturas/`](docs/capturas/). Cada grupo tiene su documento de pruebas con los resultados esperados y obtenidos.

### Fecha y hora (recurso del dispositivo)

Pruebas: [`pruebas-fecha-hora.md`](docs/capturas/pruebas-fecha-hora.md)

> Actualización EA4: la fecha y la hora ahora se marcan automáticamente con el reloj del teléfono y no se editan. Las capturas de abajo corresponden a la versión anterior, con calendario y reloj.

|Calendario|Reloj|Error de hora futura|
|-|-|-|
|![Calendario con días futuros deshabilitados](docs/capturas/fecha-calendario.png)|![Reloj de 24 horas](docs/capturas/fecha-reloj.png)|![Error de hora futura](docs/capturas/fecha-error-hora.png)|

### Validaciones del formulario

Pruebas: [`pruebas-escenarios.md`](docs/capturas/pruebas-escenarios.md)

|Campos vacíos|Tramo en 0|Conteo en 0|Calibre en 0|
|-|-|-|-|
|![Formulario vacío](docs/capturas/escenario-campos-vacios.png)|![Tramo igual a 0](docs/capturas/escenario-tramo-cero.png)|![Conteo en 0](docs/capturas/escenario-conteo-cero.png)|![Calibre igual a 0](docs/capturas/escenario-calibre-cero.png)|

### Historial y filtros por estado

|Filtro Observado|Filtro Validado|
|-|-|
|![Filtro Observado](docs/capturas/escenario-observada.png)|![Filtro Validado](docs/capturas/escenario-validada.png)|

### Foto de la muestra (recurso del dispositivo)

|Sin foto: no deja avanzar|Resumen con la foto tomada con la cámara|
|-|-|
|![Error sin foto](docs/capturas/escenario-sin-foto.png)|![Resumen con foto](docs/capturas/escenario-con-foto.png)|

### Revisión del supervisor

Ciclo completo de una muestra: Pendiente → Observado → Corregido → Validado.

|Bandeja del supervisor|Corrección sin comentario|Corrección solicitada|
|-|-|-|
|![Bandeja de revisión](docs/capturas/escenario-bandeja-supervisor.png)|![Error de comentario vacío](docs/capturas/escenario-correccion-sin-comentario.png)|![Muestra observada](docs/capturas/escenario-correccion-solicitada.png)|

|Marcada como corregida por el operador|Aprobada por el supervisor|
|-|-|
|![Muestra corregida](docs/capturas/escenario-corregida.png)|![Muestra validada](docs/capturas/escenario-aprobada.png)|

### Persistencia con Room

Pruebas: [`pruebas-persistencia.md`](docs/capturas/pruebas-persistencia.md). La muestra registrada sigue en el Historial después de cerrar la app por completo y volver a abrirla.

|Antes de cerrar la app|Después de volver a abrirla|
|-|-|
|![Historial antes de cerrar](docs/capturas/persistencia-antes.png)|![Historial después de reabrir](docs/capturas/persistencia-despues.png)|

## Avance por rama

|Rama|Responsable|Contenido|
|-|-|-|
|`feature/modelos-viewmodel`|Cristobal Gonzalez|Modelos, datos ficticios, `MuestraRepository`, `LoginViewModel` y `MuestraViewModel`|
|`feature/pantallas-navegacion`|Daniel Vargas|Pantallas Login, Inicio, Nueva muestra, Conteo y Resumen; NavHost, TopAppBar y NavigationBar|
|`feature/historial`|Vicente Barrera|Paleta de colores del equipo en el tema, muestras ficticias de ejemplo, pantalla Historial con filtros y `HistorialViewModel`; actualización del README|
|`feature/room-database`|Cristobal Gonzalez|Room: entidad, DAO, base de datos y `MuestraRepository` respaldado por la base de datos|
|`feature/historial-detalle-supervisor`|Daniel Vargas|Búsqueda de texto y filtro por fecha, detalle de muestra, bandeja del supervisor y estado vacío|
|`feature/revision-supervisor`|Cristobal Gonzalez|Aprobar, solicitar corrección y marcar corregida, con persistencia en Room|
|`feature/exportar-csv`|Cristobal Gonzalez|Exportación de muestras a CSV con el selector de documentos de Android|
|`feature/fecha-hora`|Vicente Barrera|Selector de fecha y hora con validación de fecha y hora futuras; pruebas y capturas de fecha y hora, persistencia y escenarios; actualización del README|
|`feature/fotos-galeria`|Javier Cataldo|Foto de la muestra con cámara y galería, `FileProvider`, foto obligatoria y vista de la foto en el resumen y el detalle|
|`chore/version-catalog`|Javier Cataldo|Dependencias de lifecycle y navigation movidas a `libs.versions.toml`|
|`feature/workmanager-sync`|Javier Cataldo|Reintento automático de la sincronización con WorkManager: `SincronizacionWorker`, `ProgramadorSincronizacion`, restricción de red, programación tras cada cambio local y prueba del repositorio|
|`feature/coil-zoom`|Javier Cataldo|Carga de fotos con Coil 3 (`AsyncImage`) y zoom de 1x a 5x con pellizco y arrastre en la vista previa|
|`feature/camerax`|Javier Cataldo|Captura con CameraX (`PreviewView` + `ImageCapture`), permiso `CAMERA` y respaldo automático a la cámara del sistema|

## Cómo ejecutar el proyecto

Requisitos: Android Studio, JDK 17 y un emulador o teléfono con Android 7.0 (API 24) o superior. Guía completa, con teléfono físico y problemas comunes, en [`docs/INSTALACION.md`](docs/INSTALACION.md).

1. Clonar el repositorio: `git clone https://github.com/Catal2s/AquaSample-DSY1105.git`
2. Levantar los dos microservicios, cada uno en su propia terminal:
   ```powershell
   cd backend;          .\mvnw.cmd spring-boot:run   # muestras, puerto 8080
   cd backend-usuarios; .\mvnw.cmd spring-boot:run   # usuarios, puerto 8081
   ```
   Comprobar que responden en http://localhost:8080/swagger-ui.html y http://localhost:8081/swagger-ui.html.
3. Configurar las URLs en `local.properties` (no se sube a Git). En el emulador no hace falta: por defecto usa `http://10.0.2.2:8080/` y `http://10.0.2.2:8081/`. En un teléfono físico:
   ```properties
   backend.url=http://IP_DEL_PC:8080/
   usuarios.url=http://IP_DEL_PC:8081/
   ```
   Con el teléfono por cable también se puede usar `adb reverse tcp:8080 tcp:8080` y `adb reverse tcp:8081 tcp:8081`, con `http://localhost:8080/` y `http://localhost:8081/`.
4. Abrir la carpeta en Android Studio, esperar el Sync de Gradle y ejecutar la app (botón **Run**).
5. Ingresar con alguno de los [usuarios de prueba](#usuarios-de-prueba) (clave `1234`).

## APK release firmada

* **Versión:** 1.3.0 (`versionCode` 4), definida en `app/build.gradle.kts`.
* **Firma:** `signingConfigs.release` lee el keystore desde `keystore.properties`, en la raíz del proyecto. Si ese archivo no existe, el proyecto igual compila en debug.
* **Generar el APK:** `.\gradlew.bat assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.
* **Seguridad:** el archivo `.jks` y `keystore.properties` están en `.gitignore`. Nunca se suben a GitHub ni a AVA, y las contraseñas no aparecen en el código.
* Pasos completos para crear el keystore y firmar en [`docs/INSTALACION.md`](docs/INSTALACION.md#apk-release-firmada).

## Fuera del alcance

* **Conteo automático por imágenes:** el conteo es asistido (el operador marca sobre la foto); no se entrena ni se usa IA.
* **Integración con sistemas reales de ALDEMAR:** todos los datos, usuarios, centros y fotos son ficticios.
* **Despliegue en la nube:** los microservicios se ejecutan en el PC del equipo, con H2 como base de datos.

## Tecnologías

**App:** Kotlin · Jetpack Compose · Material Design 3 · Arquitectura MVVM · Navigation Compose · StateFlow y corrutinas · Room (SQLite) con KSP · DataStore (sesión) · Retrofit + Gson (microservicios y API externa) · WorkManager (reintento de sincronización) · Coil 3 (fotos locales) · CameraX (captura) · Activity Result API (cámara del sistema, galería y documentos) · FileProvider · PdfDocument.

**Microservicios:** Java · Spring Boot · Spring Data JPA · H2 · Bean Validation · springdoc-openapi (Swagger) · JWT · BCrypt.

**Pruebas:** Kotest, JUnit 5, MockK, kotlinx-coroutines-test, Compose UI Test y JaCoCo en la app; JUnit 5, Mockito y MockMvc en los microservicios.
