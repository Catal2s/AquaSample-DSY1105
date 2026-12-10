# AquaSample

Aplicación móvil para registrar y validar muestras de terreno en Aldemar SpA, con tres roles: **Operador de Muestreo**, **Supervisor Técnico** y **Analista de Datos** (MVP académico — DSY1105, La Brigada Fantasma).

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

* **Login con roles** (Operador, Supervisor y Analista) con usuarios ficticios.
* **Registro de muestras** en tres pasos (datos, conteo y resumen), con validación de campos obligatorios y mensajes de error.
* **Fecha y hora automáticas:** se marcan solas con el reloj del teléfono al abrir el formulario y se actualizan al enviar la muestra; el operador no las escribe.
* **Conteo manual** de individuos con botones +/− y calibre promedio opcional. La app no cuenta automáticamente.
* **Foto de la muestra** tomada con la cámara o elegida desde la galería; es obligatoria para enviar la muestra.
* **Historial** con búsqueda de texto y filtros por fecha, centro, línea y estado de revisión.
* **Detalle de muestra** con todos sus datos, la foto y el comentario del supervisor.
* **Revisión del supervisor:** bandeja de muestras por revisar, con acciones para aprobar o solicitar corrección.
* **Corrección del operador:** el operador puede marcar como corregida una muestra observada.
* **Persistencia local con Room (SQLite):** las muestras se conservan al cerrar la app.
* **Exportación a CSV** con el selector de documentos de Android.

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

```
app/src/main/java/com/example/aquasample/
├── MainActivity.kt          → inicializa la base de datos, aplica el tema y carga AquaSampleApp
├── model/                   → entidades de datos
├── data/                    → datos ficticios, repositorio, fotos y exportación a CSV
│   └── local/               → Room: entidad, DAO y base de datos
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
* **Repository:** `MuestraRepository` guarda y lee las muestras desde Room (SQLite) y las expone como `StateFlow`, así las pantallas se actualizan solas y los datos se conservan al cerrar la app.

### Modelos principales (`model/`)

|Modelo|Descripción|
|-|-|
|`Usuario`|Usuario ficticio con nombre, usuario, clave y rol|
|`Rol`|`OPERADOR` o `SUPERVISOR`|
|`Centro`|Centro de cultivo|
|`Tren`|Tren de cultivo, pertenece a un centro|
|`Linea`|Línea de cultivo, pertenece a un tren|
|`Muestra`|Centro, tren, línea, fecha, hora, tramo, operador, conteo, observaciones, estado, comentario del supervisor y `fotoUri` (ruta de la foto de la muestra)|
|`Conteo`|Cantidad de individuos y calibre promedio (opcional)|
|`EstadoRevision`|`PENDIENTE`, `OBSERVADO`, `CORREGIDO` o `VALIDADO`|

### ViewModels (`viewmodel/`)

|ViewModel|Pantallas|Responsabilidad|
|-|-|-|
|`LoginViewModel`|Login|Valida usuario y clave ficticios y guarda el usuario de la sesión|
|`MuestraViewModel`|Nueva muestra, Conteo, Resumen, Inicio, Detalle, Bandeja|Formulario compartido de la muestra, validaciones (foto obligatoria; fecha y hora se marcan automáticamente), envío a revisión y acciones de revisión (aprobar, solicitar corrección, marcar corregida)|
|`HistorialViewModel`|Historial|Búsqueda de texto y filtros por fecha, centro, línea y estado de revisión|

## Pantallas implementadas

|Pantalla|Archivo|Qué hace|
|-|-|-|
|Login|`LoginScreen.kt`|Ingreso con usuarios ficticios; el rol se detecta según el usuario|
|Inicio|`InicioScreen.kt`|Saludo, botón "Registrar nueva muestra" (operador) y lista de muestras|
|Nueva muestra|`NuevaMuestraScreen.kt`|Centro, tren, línea, fecha y hora automáticas (solo lectura), tramo y observaciones, con validación|
|Conteo|`ConteoScreen.kt`|Conteo de individuos con botones +/−, calibre opcional y foto de la muestra (cámara o galería)|
|Resumen|`ResumenScreen.kt`|Revisión de los datos y la foto, y envío de la muestra a revisión|
|Historial|`HistorialScreen.kt`|Búsqueda, filtros y exportación a CSV|
|Bandeja de revisión|`BandejaSupervisorScreen.kt`|Home del supervisor: muestras pendientes y corregidas por revisar|
|Detalle de muestra|`DetalleMuestraScreen.kt`|Datos completos de la muestra, su foto y acciones de revisión según el rol|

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

* **NavigationBar del operador:** Inicio · Nueva muestra · Historial.
* **NavigationBar del supervisor:** Bandeja · Historial.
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

### Sincronización con el backend

Pruebas: [`pruebas-backend.md`](docs/capturas/pruebas-backend.md). Probado en un teléfono físico con el backend corriendo en el PC. Las muestras registradas llegan al backend al sincronizar. Sin conexión, quedan guardadas en el teléfono y se envían cuando el servidor vuelve. Las respuestas del backend están en [`backend-2-api-muestra-6.json`](docs/capturas/backend-2-api-muestra-6.json) y [`backend-6-api-muestra-7.json`](docs/capturas/backend-6-api-muestra-7.json).

|Muestra registrada|Sincronizada con el backend|Backend apagado|
|-|-|-|
|![Resumen antes de sincronizar](docs/capturas/backend-1-resumen.png)|![Todo está sincronizado](docs/capturas/backend-2-sincronizar.png)|![Sin conexión con el servidor](docs/capturas/backend-3-sin-conexion.png)|

|Pendiente sin conexión|Backend de vuelta|Historial sincronizado|
|-|-|-|
|![Muestra pendiente de sincronización](docs/capturas/backend-4-pendiente.png)|![Enviadas: 1](docs/capturas/backend-5-reconexion.png)|![Todas sincronizadas](docs/capturas/backend-6-sincronizada.png)|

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
|`feature/evidencia-backend`|Vicente Barrera|Pruebas y capturas de la sincronización con el backend, con y sin conexión|

## Cómo ejecutar el proyecto

1. Clonar el repositorio: `git clone https://github.com/Catal2s/AquaSample-DSY1105.git`
2. Abrir la carpeta en Android Studio y esperar a que termine el Sync de Gradle.
3. Ejecutar la app (botón **Run**) en un emulador o dispositivo con Android 7.0 (API 24) o superior.
4. Ingresar con alguno de los usuarios de prueba (ver más arriba).

## Fuera del alcance de esta etapa

Conteo automático por imágenes, API REST, autenticación real e integración con sistemas de ALDEMAR.

## Tecnologías

Kotlin · Jetpack Compose · Material Design 3 · Arquitectura MVVM · Navigation Compose · StateFlow y corrutinas · Room (SQLite) con KSP · WorkManager (reintento de sincronización) · Coil 3 (fotos locales) · CameraX (captura) · Activity Result API (cámara del sistema, galería y documentos) · FileProvider · PdfDocument · Pruebas: Kotest, JUnit 5, MockK, kotlinx-coroutines-test, Compose UI Test y JaCoCo.
