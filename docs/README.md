# Documentación técnica de AquaSample

| Documento | Qué contiene |
|---|---|
| [Arquitectura](ARQUITECTURA.md) | Diagramas de la app, los dos microservicios, la sincronización, los estados, los datos y la jerarquía de roles |
| [Instalación](INSTALACION.md) | Ejecutar los dos microservicios y la app en Windows, pruebas y problemas comunes |
| [Contrato de la API](API_CONTRATO.md) | Endpoints, JSON, roles y errores del microservicio de muestras |
| [API de usuarios](API_USUARIOS.md) | Registro, login con token, recuperación de clave, perfil y administración: JSON, validaciones y errores |
| [API externa](API_EXTERNA.md) | Open-Meteo Marine: parámetros, ejemplo real y captura |
| [Backend](../backend/README.md) | Microservicio de muestras (puerto 8080): ejecución, Swagger, base H2 y pruebas |
| [Backend de usuarios](../backend-usuarios/README.md) | Microservicio de usuarios (puerto 8081): usuarios demo, endpoints, seguridad, POO y límites |
| [Evidencias del backend](capturas/backend/README.md) | Capturas de Swagger y [pruebas con curl](capturas/backend/pruebas-curl.md) |

Con los microservicios levantados, Swagger está en `http://localhost:8080/swagger-ui.html` (muestras) y `http://localhost:8081/swagger-ui.html` (usuarios).

Todos los datos son ficticios.
