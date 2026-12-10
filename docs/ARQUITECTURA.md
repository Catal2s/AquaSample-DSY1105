# Arquitectura de AquaSample

Diagramas de la app Android, los dos microservicios y la API externa. Las secciones 1 a 6 describen el código de `main` al 24-11-2026; la 1 y la 7 incluyen el microservicio de usuarios (rama `feature/microservicio-usuarios`). La 1, la 2 y la 8 incluyen la conexión de la app con ese microservicio (rama `feature/app-sesion-usuarios`).

- [1. Arquitectura general](#1-arquitectura-general)
- [2. Capas MVVM de la app](#2-capas-mvvm-de-la-app)
- [3. Secuencia de la sincronización](#3-secuencia-de-la-sincronización)
- [4. Estados de la revisión](#4-estados-de-la-revisión)
- [5. Estados de la sincronización](#5-estados-de-la-sincronización)
- [6. Modelo de datos](#6-modelo-de-datos)
- [7. Microservicio de usuarios: roles, login y permisos](#7-microservicio-de-usuarios-roles-login-y-permisos)
- [8. Sesión y roles en la app](#8-sesión-y-roles-en-la-app)

## 1. Arquitectura general

```mermaid
flowchart TB
    subgraph APP["App Android (Kotlin)"]
        UI["Pantallas Compose"] --> VM["ViewModels"]
        VM --> REPO["MuestraRepository"]
        VM --> REPOM["CondicionesMarinasRepositoryOpenMeteo"]
        VM --> REPOU["UsuariosRepository"]
        REPOU --> SES[("DataStore: sesión")]
        REPOU --> CU["ClienteUsuarios (Retrofit)"]
        REPO --> ROOM[("Room: aquasample.db")]
        REPO --> SYNC["SincronizadorMuestras"]
        REPO --> WM["ProgramadorSincronizacion"]
        WM --> WK["SincronizacionWorker"]
        WK -->|"sincronizarPendientes()"| REPO
        SYNC --> ROOM
        SYNC --> CB["ClienteBackend (Retrofit)"]
        REPOM --> CM["ClienteOpenMeteo (Retrofit)"]
    end

    subgraph BACK["Backend Spring Boot, puerto 8080"]
        CTRL["MuestraController y ReporteController"] --> SERV["MuestraService y FotoService"]
        SERV --> JPA["MuestraRepository (JPA)"]
        JPA --> H2[("H2: data/aquasample")]
        SERV --> FOTOS[/"Carpeta uploads"/]
    end

    subgraph USR["Microservicio de usuarios, puerto 8081"]
        UCTRL["AuthController, UsuarioController y RolController"] --> INT["InterceptorJwt (token)"]
        UCTRL --> USERV["AuthService y UsuarioService"]
        USERV --> PERF["PerfilRol y sus 4 subclases"]
        USERV --> UJPA["UsuarioRepository y CodigoRecuperacionRepository (JPA)"]
        UJPA --> UH2[("H2: data/usuarios")]
    end

    CB <-->|"HTTP y JSON, header X-Rol al escribir"| CTRL
    CU <-->|"HTTP y JSON, Authorization Bearer"| UCTRL
    CM <-->|"HTTPS y JSON"| OM["Open-Meteo Marine"]
```

La app no necesita internet para registrar muestras: todo se guarda primero en Room y después se envía al backend.
El backend está separado en capas: el Controller recibe la petición, el Service aplica las reglas y el Repository guarda en H2.
Hay tres clientes Retrofit independientes: uno para el backend de muestras, otro para el de usuarios y otro para Open-Meteo. Si uno falla, los otros siguen funcionando.
Las condiciones marinas se consultan en el momento y no se guardan en Room.
WorkManager reintenta el envío cuando vuelve la red, aunque la app esté cerrada.
El microservicio de usuarios es independiente: tiene su propio puerto (8081) y su propia base (`data/usuarios`). No comparte tablas con el de muestras; se relacionan por el código del usuario (`U1`, `U2`...), que es el `operadorId` de las muestras.
La app inicia sesión contra el microservicio de usuarios y guarda la sesión en DataStore (ver [sección 8](#8-sesión-y-roles-en-la-app)).

## 2. Capas MVVM de la app

```mermaid
flowchart TB
    subgraph VIEW["View: ui"]
        P1["LoginScreen"]
        P2["InicioScreen, NuevaMuestraScreen, ConteoScreen, ResumenScreen, BandejaSupervisorScreen, DetalleMuestraScreen, DashboardScreen"]
        P3["HistorialScreen"]
        C1["BotonSincronizar"]
        C2["TarjetaCondicionesMarinas"]
        P3 --> C1
        P2 -->|"solo el detalle"| C2
    end

    subgraph VMS["ViewModel: viewmodel"]
        V1["LoginViewModel"]
        V2["MuestraViewModel"]
        V3["HistorialViewModel"]
        V4["SincronizacionViewModel"]
        V5["CondicionesMarinasViewModel"]
        V6["Registro, RecuperarClave, Perfil y Administracion ViewModel"]
    end

    subgraph DATA["Model: data y model"]
        DF["DatosFicticios"]
        UR["UsuariosRepository"]
        SR["SesionRepository"]
        API3["UsuariosApi"]
        MR["MuestraRepository"]
        CR["CondicionesMarinasRepository"]
        SM["SincronizadorMuestras"]
        DAO["MuestraDao"]
        SDAO["MuestraSyncDao"]
        DB[("AppDatabase")]
        API1["AquaSampleApi"]
        API2["OpenMeteoMarineApi"]
    end

    P1 --> V1
    P2 --> V2
    P3 --> V3
    C1 --> V4
    C2 --> V5
    V1 --> UR
    V6 --> UR
    UR --> SR
    UR --> API3
    V2 --> DF
    V2 --> MR
    V3 --> MR
    V4 --> MR
    V5 --> CR
    MR --> DAO
    MR --> SM
    SM --> SDAO
    SM --> API1
    CR --> API2
    DAO --> DB
    SDAO --> DB
```

Cada pantalla observa el estado de su ViewModel con `StateFlow` y le avisa lo que hizo el usuario. La pantalla no llama a Room ni a Retrofit.
El ViewModel valida y le pide los datos al repositorio. El repositorio decide de dónde salen: Room o internet.
El login pasa por `UsuariosRepository`, que llama al microservicio de usuarios y guarda la sesión en `SesionRepository`. `DatosFicticios` ya solo tiene centros, trenes, líneas y muestras de ejemplo.
Los ViewModels de registro, recuperar clave, perfil y administración ya existen. Sus pantallas las hace Daniel.
Para no llenar el diagrama se omitió que varias pantallas también usan `LoginViewModel` para saber quién inició sesión.

## 3. Secuencia de la sincronización

```mermaid
sequenceDiagram
    actor Op as Operador
    participant VM as MuestraViewModel
    participant Repo as MuestraRepository
    participant Room
    participant Sync as SincronizadorMuestras
    participant API as Backend

    Op->>VM: Enviar a revisión
    VM->>Repo: guardar(muestra)
    Repo->>Room: insertar con estadoSync PENDIENTE
    Note over Room: La muestra ya aparece en la app
    Repo->>Sync: subir()
    Sync->>Room: pendientes()

    alt Hay conexión con el backend
        opt datosPendientes
            Sync->>API: PUT /api/muestras/{id} con X-Rol OPERADOR
            API-->>Sync: 200
            Sync->>Room: datosEnviados(id)
        end
        opt fotoPendiente
            Sync->>API: POST /api/muestras/{id}/foto con X-Rol OPERADOR
            API-->>Sync: 200
            Sync->>Room: fotoProcesada(id)
        end
        loop Cada fila de cambios_estado, en orden
            Sync->>API: PATCH /api/muestras/{id}/estado con X-Rol de quien lo hizo
            API-->>Sync: 200
            Sync->>Room: borrarCambio(id del cambio)
        end
        Sync->>Room: marcarSincronizada(id), queda SINCRONIZADA
    else Sin conexión (IOException)
        Sync-->>Repo: sinConexion, se detiene el envío
        Note over Room: Sigue PENDIENTE, no se pierde nada
        Op->>Repo: Más tarde, botón Sincronizar (vía SincronizacionViewModel)
        Repo->>Sync: subirYBajar()
    end
```

Una muestra nueva usa el PUT (con el id de la app, para no duplicar al reintentar) y, si tiene foto, el POST. El PATCH se usa cuando alguien la revisa o la marca como corregida.
Un error 5xx, 408 o 429 también la deja PENDIENTE. Un rechazo (400, 403, 404 o 409) la deja en ERROR, salvo que el 409 sea de un envío que ya había llegado.
El botón Sincronizar primero sube y después baja `GET /api/muestras`, sin pisar los cambios locales pendientes. Si se elimina una muestra, se envía un DELETE.
El envío se intenta al guardar, revisar o eliminar, y con el botón. Además, `ProgramadorSincronizacion` encola un trabajo único de **WorkManager** al abrir la app y después de cada cambio local, con la restricción `NetworkType.CONNECTED`. Cuando hay red, `SincronizacionWorker` llama a `MuestraRepository.instancia.sincronizarPendientes()`: si ya no queda nada devuelve `Result.success()` y, si falta algo, `Result.retry()` con backoff exponencial desde 30 segundos. Se usa `ExistingWorkPolicy.APPEND_OR_REPLACE` sobre el nombre `sincronizacion-pendientes`, así que no se duplica la cola ni se pierde un guardado nuevo mientras el Worker anterior sigue corriendo.

## 4. Estados de la revisión

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE : OPERADOR registra
    PENDIENTE --> VALIDADO : SUPERVISOR aprueba
    PENDIENTE --> OBSERVADO : SUPERVISOR pide corrección, con comentario
    OBSERVADO --> CORREGIDO : OPERADOR marca corregida
    CORREGIDO --> VALIDADO : SUPERVISOR aprueba
    CORREGIDO --> OBSERVADO : SUPERVISOR pide otra corrección
    VALIDADO --> [*]
```

El camino con corrección es PENDIENTE, OBSERVADO, CORREGIDO y VALIDADO, pero el supervisor también puede aprobar directo.
El backend revisa el rol del header `X-Rol`: si no corresponde responde 403, y si el cambio no es válido desde el estado actual responde 409.
Una muestra VALIDADO ya no se puede editar ni cambiar de estado. Pedir el estado que ya tiene, con el rol correcto, responde 200 sin cambios.
El rol ANALISTA existe en el backend y solo consulta. La app tiene solamente OPERADOR y SUPERVISOR.

## 5. Estados de la sincronización

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE : muestra nueva
    [*] --> SINCRONIZADA : muestra de ejemplo o bajada del servidor
    PENDIENTE --> SINCRONIZADA : se envió todo
    PENDIENTE --> ERROR : rechazo
    SINCRONIZADA --> PENDIENTE : cambio local
    ERROR --> PENDIENTE : cambio local
    ERROR --> SINCRONIZADA : al bajar del servidor
    note right of PENDIENTE : Sin conexión, 5xx, 408 o 429, sigue PENDIENTE
```

PENDIENTE significa que falta enviar algo. Un cambio local es revisar, corregir o eliminar la muestra.
ERROR significa que el servidor rechazó el envío o no se pudo leer la foto (el motivo queda en `mensajeSync`). No se reintenta sola, porque daría lo mismo.
Al bajar, una muestra en ERROR cuyos datos ya habían llegado se reemplaza por la del servidor. Si nunca llegaron, se conserva la copia local.
Al bajar también se borran las SINCRONIZADA que ya no están en el servidor, salvo que el servidor venga sin ninguna muestra.

## 6. Modelo de datos

```mermaid
erDiagram
    ROOM_MUESTRAS ||--o{ ROOM_CAMBIOS_ESTADO : "muestraId (sin clave foránea)"
    ROOM_MUESTRAS |o--o| BACKEND_MUESTRAS : "mismo id, por la API"

    ROOM_MUESTRAS {
        Int id PK
        String centroId
        String trenId
        String lineaId
        String fecha
        String hora
        Double tramoMetros
        String operadorId
        Int individuos
        Double calibrePromedioMm "opcional"
        String observaciones
        String estado
        String comentarioSupervisor "opcional"
        String fotoUri "opcional"
        Boolean asistidoPorFoto "v2"
        Int marcasRegistradas "v2"
        Int ajusteManual "v2"
        String estadoSync "v2"
        Boolean datosPendientes "v2, falta el PUT"
        Boolean fotoPendiente "v2, falta la foto"
        Boolean enServidor "v2"
        String eliminadoPor "v2, opcional, falta el DELETE"
        String mensajeSync "v2, opcional, motivo del error"
    }

    ROOM_CAMBIOS_ESTADO {
        Long id PK "autogenerado"
        Int muestraId
        String estado
        String comentario "opcional"
        String rol
    }

    BACKEND_MUESTRAS {
        Integer id PK "lo envía la app"
        String centroId
        String trenId
        String lineaId
        String fecha
        String hora
        double tramoMetros
        String operadorId
        int individuos
        Double calibrePromedioMm "opcional"
        boolean asistidoPorFoto
        int marcasRegistradas
        int ajusteManual
        String observaciones
        EstadoRevision estado
        String comentarioSupervisor "opcional"
        String fotoNombre "opcional"
        String fotoTipo "opcional"
        Long fotoTamanoBytes "opcional"
        LocalDateTime creadoEn
        LocalDateTime actualizadoEn
    }
```

En Room las tablas se llaman `muestras` y `cambios_estado` (entidades `MuestraEntity` y `CambioEstadoEntity`). En el backend hay una sola tabla, `muestras`.
Son dos bases distintas: no hay clave foránea entre ellas, se relacionan por el mismo `id`. Los nombres son los del código; en H2 las columnas quedan como `CENTRO_ID`.
`cambios_estado` es una lista de PATCH por enviar. Es una tabla aparte porque sin internet se pueden acumular varios y hay que mandarlos en orden.
Room está en la versión 2. `MIGRACION_1_2` agrega las columnas marcadas "v2" y la tabla `cambios_estado` sin borrar muestras. La imagen no está en ninguna base, solo su ruta o nombre.

## 7. Microservicio de usuarios: roles, login y permisos

### Jerarquía de roles (herencia y polimorfismo)

```mermaid
classDiagram
    direction TB
    class PerfilRol {
        <<abstract>>
        +rol() Rol*
        +nombre() String*
        +descripcion() String*
        +pantallaInicial() String*
        #permisosPropios() Set~Accion~*
        #permisosComunes() Set~Accion~
        +permisos() Set~Accion~
        +puede(Accion) boolean
    }
    class Operador {
        +pantallaInicial() String
        #permisosPropios() Set~Accion~
    }
    class Supervisor {
        +pantallaInicial() String
        #permisosPropios() Set~Accion~
    }
    class Analista {
        +pantallaInicial() String
        #permisosPropios() Set~Accion~
    }
    class Administrador {
        +pantallaInicial() String
        #permisosPropios() Set~Accion~
    }
    note for Operador "inicio: registrar muestras y consultar historial"
    note for Supervisor "bandeja: revisar, eliminar, consultar y exportar"
    note for Analista "dashboard: consultar y exportar"
    note for Administrador "administracion: gestionar usuarios, consultar y exportar"
    class Rol {
        <<enumeration>>
        OPERADOR
        SUPERVISOR
        ANALISTA
        ADMINISTRADOR
        +perfil() PerfilRol
    }
    class Accion {
        <<enumeration>>
        REGISTRAR_MUESTRA
        REVISAR_MUESTRA
        ELIMINAR_MUESTRA
        CONSULTAR_HISTORIAL
        EXPORTAR
        GESTIONAR_USUARIOS
        EDITAR_PERFIL
    }
    class Usuario {
        <<entity>>
        Long id
        String codigo
        String nombreUsuario
        String correo
        String claveHash
        Rol rol
        boolean activo
        +getPerfil() PerfilRol
    }
    class UsuarioService {
        +exigir(SesionUsuario, Accion) Usuario
    }

    PerfilRol <|-- Operador
    PerfilRol <|-- Supervisor
    PerfilRol <|-- Analista
    PerfilRol <|-- Administrador
    Rol --> PerfilRol : cada valor trae su perfil
    PerfilRol ..> Accion
    Usuario --> Rol
    UsuarioService ..> PerfilRol : solo conoce la clase abstracta
```

**Herencia:** `PerfilRol` es abstracta y sellada (`sealed`: solo admite estas cuatro subclases). Las subclases heredan de ella los métodos `permisos()` y `puede()`, y el permiso común `EDITAR_PERFIL`.
**Polimorfismo:** cada subclase sobrescribe `permisosPropios()` y `pantallaInicial()`. `UsuarioService` llama `usuario.getPerfil().puede(accion)` sin saber qué subclase tiene: la respuesta depende del objeto real. No hay `if` ni `switch` por rol, así que agregar un rol nuevo es crear una subclase, sin tocar el servicio.
La base guarda solo el enum `Rol` (texto). Cada valor del enum trae su objeto `PerfilRol`, y así se pasa del dato al comportamiento.
Las excepciones siguen la misma idea: `UsuariosException` es abstracta y cada subclase dice su código HTTP (401, 403, 404, 409 o 400).

### Login y solicitud protegida

```mermaid
sequenceDiagram
    actor U as Usuario
    participant App
    participant Auth as AuthController / AuthService
    participant Int as InterceptorJwt
    participant Serv as UsuarioService
    participant BD as H2 usuarios

    U->>App: usuario y clave
    App->>Auth: POST /api/auth/login
    Auth->>BD: buscar por usuario o correo
    Auth->>Auth: BCrypt compara la clave con claveHash
    alt Clave incorrecta o no existe
        Auth-->>App: 401 Usuario o clave incorrectos
    else Cuenta bloqueada
        Auth-->>App: 403 cuenta bloqueada
    else Correcto
        Auth->>Auth: firma JWT (id, codigo, nombreUsuario, rol, 8 h)
        Auth-->>App: 200 token + usuario + permisos + pantallaInicial
    end

    App->>Int: GET /api/usuarios con Authorization Bearer token
    alt Sin token, firma inválida o vencido
        Int-->>App: 401
    else Token válido
        Int->>Serv: listar(sesion)
        Serv->>BD: cargar usuario actual
        Serv->>Serv: perfil.puede(GESTIONAR_USUARIOS)
        alt Bloqueado o sin permiso
            Serv-->>App: 403
        else Tiene permiso
            Serv-->>App: 200 lista
        end
    end
```

El interceptor solo comprueba **quién** llama (401). **Qué puede hacer** (403) lo decide el servicio con el polimorfismo de roles, leyendo el rol actual desde la base: si un administrador bloquea una cuenta o le cambia el rol, se aplica en la siguiente solicitud, aunque el token sea anterior.

### Recuperación de contraseña

```mermaid
stateDiagram-v2
    [*] --> VIGENTE : POST /recuperar (6 dígitos, 15 min)
    VIGENTE --> USADO : POST /restablecer con el código correcto
    VIGENTE --> VIGENTE : código incorrecto (intentos + 1)
    VIGENTE --> USADO : 5 intentos fallidos
    VIGENTE --> USADO : se pide un código nuevo (reemplazado)
    VIGENTE --> VENCIDO : pasan 15 minutos
    USADO --> [*]
    VENCIDO --> [*]
```

Solo vale el último código pedido. En la base se guarda solo su hash BCrypt (`codigoHash`), igual que la clave, y `/restablecer` lo compara con `passwordEncoder.matches()`. En modo demostración la respuesta de `/recuperar` trae el código porque no hay envío de correos; si el correo no existe responde igual, sin código.

### Modelo de datos

```mermaid
erDiagram
    USUARIOS ||--o{ CODIGOS_RECUPERACION : "usuarioId (sin clave foránea)"
    USUARIOS |o..o{ BACKEND_MUESTRAS : "codigo = operadorId, otro microservicio"

    USUARIOS {
        Long id PK "autoincremental"
        String codigo UK "U1, U2..."
        String nombreUsuario UK "minúsculas"
        String nombreCompleto
        String correo UK "minúsculas"
        String claveHash "BCrypt"
        String rol
        boolean activo
        LocalDateTime creadoEn
        LocalDateTime actualizadoEn
    }

    CODIGOS_RECUPERACION {
        Long id PK
        Long usuarioId
        String codigoHash "BCrypt del código de 6 dígitos"
        LocalDateTime venceEn
        boolean usado
        int intentos
        LocalDateTime creadoEn
    }
```

`codigo` sale del id autoincremental (`"U" + id`), por eso nunca se reutiliza aunque se elimine un usuario: una muestra antigua no puede quedar apuntando a otra persona.

## 8. Sesión y roles en la app

### Jerarquía de roles en Kotlin

```mermaid
classDiagram
    direction LR
    class PerfilRol {
        <<sealed>>
        +pantallaInicial String
        +descripcion String
        +permisos Set~Accion~
        +puede(accion) Boolean
        #permisosPropios Set~Accion~
    }
    class Rol {
        <<enumeration>>
        OPERADOR
        SUPERVISOR
        ANALISTA
        ADMINISTRADOR
        +perfil PerfilRol
    }
    PerfilRol <|-- Operador
    PerfilRol <|-- Supervisor
    PerfilRol <|-- Analista
    PerfilRol <|-- Administrador
    Rol --> PerfilRol
    PerfilRol ..> Accion
```

Es la misma jerarquía del backend. Cada subclase define sus permisos propios y hereda `EDITAR_PERFIL`.
Las pantallas preguntan `perfil.puede(Accion.X)` en vez de comparar el rol. Ejemplos: el botón eliminar aparece con `ELIMINAR_MUESTRA` y el panel de revisión con `REVISAR_MUESTRA`.
`Rutas.inicioDe(rol)` usa `perfil.pantallaInicial`. Mientras no exista la pantalla de administración, el administrador parte en Historial.

La barra superior (`BarraSesion`) muestra en Inicio, Bandeja, Historial y Dashboard (y en la pantalla de inicio del rol) el nombre y el rol del usuario, por ejemplo "Analista Demo · Analista de datos", junto al botón de cerrar sesión. El ícono de perfil aparece solo si la ruta `PERFIL` está registrada en el `NavHost`.

### Del login a una solicitud protegida

```mermaid
sequenceDiagram
    participant VM as LoginViewModel
    participant UR as UsuariosRepository
    participant SR as SesionRepository
    participant IT as InterceptorToken
    participant API as Usuarios 8081
    VM->>UR: login(usuario, clave)
    UR->>API: POST /api/auth/login
    API-->>UR: token, expiraEn, usuario
    UR->>SR: guardar(sesion)
    Note over SR: DataStore en el teléfono
    VM->>UR: miPerfil()
    UR->>IT: GET /api/usuarios/me
    IT->>SR: tokenActual
    IT->>API: Authorization Bearer token
    API-->>UR: 200 o 401
    Note over UR,SR: 401 cierra la sesión
```

1. El login guarda en DataStore el token, `expiraEn` y los datos del usuario. La clave nunca se guarda.
2. En cada solicitud, `InterceptorToken` pide el token a `SesionRepository` y agrega el header `Authorization`.
3. Al abrir la app, `restaurar()` lee la sesión sin internet. Si el token venció, la borra.
4. Si el servidor responde 401, o 403 por cuenta bloqueada, `UsuariosRepository` cierra la sesión y la app vuelve al login.
5. **Nombres de los operadores.** Las muestras solo traen el código (`U1`). Al entrar, y al restaurar la sesión si hay conexión, la app pide `GET /api/usuarios/nombres` y guarda la lista con DataStore (`NombresOperadores`, archivo aparte de la sesión). `MuestraViewModel` y `HistorialViewModel` combinan las muestras con esa lista, así tarjetas, detalle, comparación y exportaciones muestran el nombre completo. Sin conexión se usa la lista guardada; si un código no está, se muestra el código.

El vencimiento se toma solo de `expiraEn`, que el servidor envía en UTC con `Z` (`2026-12-10T06:59:20Z`): es un instante exacto y no depende de la zona horaria del teléfono ni del servidor. La app no lee el contenido del token; lo valida el servidor en cada solicitud. Si `expiraEn` falta o no tiene ese formato, el login se trata como respuesta inválida.

## 9. Fotos: captura y visualización

### Captura con CameraX y respaldo

```mermaid
flowchart TD
    A["TOMAR FOTO"] --> B{"¿Permiso CAMERA?"}
    B -- No --> C["Se pide el permiso"]
    C -- Concedido --> D["CamaraCaptura (CameraX)"]
    C -- Rechazado --> E["Cámara del sistema (TakePicture)"]
    D --> F{"¿CameraX inicia?"}
    F -- Sí --> G["PreviewView + ImageCapture"]
    F -- No --> E
    G --> H["Archivo en filesDir/fotos"]
    E --> H
```

1. `SelectorFoto` (`ui/components/Fotos.kt`) revisa el permiso `CAMERA`; si falta lo pide con `RequestPermission`.
2. Si se concede, abre `CamaraCaptura` (`ui/components/CamaraCaptura.kt`) en un `Dialog` a pantalla completa. Un `PreviewView` muestra la vista previa y `ImageCapture` guarda el archivo en `filesDir/fotos`.
3. Si se rechaza el permiso, CameraX no está disponible o falla al iniciar, se abre la cámara del sistema con `ActivityResultContracts.TakePicture()` y el `FileProvider`. Así la captura nunca queda bloqueada.
4. En Room solo se guarda la ruta (`fotoUri`); el archivo queda en la carpeta privada de la app.

### Visualización con Coil y zoom

`FotoMuestra` carga el archivo local con **Coil 3** (`AsyncImage`, `model = File(ruta)`): Coil decodifica fuera del hilo principal y reutiliza la caché en memoria y disco. `onError` mantiene el mensaje "No se pudo cargar la foto".

El zoom usa `transformable` (pellizco y arrastre) con escala entre 1x y 5x, aplicada con `graphicsLayer`, que no recompone la imagen en cada frame. `canPan = { escala > 1f }` deja el arrastre de un dedo al scroll de la pantalla cuando la foto está sin ampliar.

---

Más detalle: [contrato de la API](API_CONTRATO.md) · [API de usuarios](API_USUARIOS.md) · [API externa](API_EXTERNA.md) · [instalación](INSTALACION.md) · [índice](README.md)
