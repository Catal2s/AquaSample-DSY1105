# Pruebas: sesión y roles

Evidencia de que la app inicia sesión contra el microservicio de usuarios y de que cada rol ve su nombre, su rol y su propia pantalla inicial.

- **Responsable:** Vicente Barrera (QA / validaciones)
- **Fecha:** 10-12-2026
- **Rama:** `feature/capturas-sesion`
- **Versión de la app:** 1.3.0 (debug)
- **Dispositivo:** teléfono Android físico (Android 16, API 36) conectado por USB
- **Backends:** `backend-usuarios/` en el puerto 8081 y `backend/` (muestras) en el 8082, porque el 8080 estaba ocupado en ese PC. El teléfono llega a ellos con `adb reverse tcp:8081 tcp:8081` y `adb reverse tcp:8082 tcp:8082`
- **Usuarios:** usuarios de prueba del microservicio, clave `1234` (datos ficticios)

## Resultados

| # | Prueba | Resultado esperado | Resultado |
|---|---|---|---|
| 1 | Iniciar sesión con `operador1` | Entra a Inicio. La barra dice "Operador Demo 01 · Operador de muestreo" y la navegación tiene Inicio, Nueva muestra, Historial y Dashboard | ✅ Pasó |
| 2 | Cerrar sesión con el botón de la barra | Vuelve al login | ✅ Pasó |
| 3 | Iniciar sesión con `supervisor1` | Entra a la Bandeja de revisión. La barra dice "Supervisor Demo · Supervisor técnico", la bandeja muestra las 4 muestras por revisar con el nombre de su operador y la navegación tiene Bandeja, Historial y Dashboard | ✅ Pasó |
| 4 | Iniciar sesión con `analista1` | Entra al Dashboard. La barra dice "Analista Demo · Analista de datos" y la navegación solo tiene Historial y Dashboard (no puede crear muestras) | ✅ Pasó |
| 5 | Iniciar sesión con `admin1` | Entra al Historial con todas las muestras. La barra dice "Administrador Demo · Administrador" | ✅ Pasó |

## Errores encontrados

Ninguno.

## Pendiente

La pantalla de Administración de cuentas todavía no está integrada. Mientras tanto el administrador parte en el Historial. Su captura se agregará cuando se integre.

## Capturas

- [Inicio del operador](sesion-operador.png)
- [Bandeja del supervisor](sesion-supervisor.png)
- [Dashboard del analista](sesion-analista.png)
- [Historial del administrador](sesion-admin.png)
