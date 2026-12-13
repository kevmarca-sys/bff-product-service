# bff-product-service

**Backend For Frontend** del catálogo de productos resiliente.
Es la única puerta de entrada del cliente: valida, genera el id (UUID), orquesta las llamadas a los dos
servicios de negocio y aplica **timeout, reintentos y circuit breaker**. No tiene base de datos.

| Dato | Valor |
|---|---|
| Puerto | `8080` |
| API | `/api/products` |
| Circuit breaker | http://localhost:8080/actuator/circuitbreakers |
| Tecnología | Java 17+, Spring Boot 3, Spring Cloud OpenFeign, Resilience4j, Lombok, Gradle |

## Repositorios del sistema

| Servicio | Puerto | Repositorio |
|---|---|---|
| bff-product-service | 8080 | https://github.com/kevmarca-sys/bff-product-service |
| bl-product-service (principal) | 8081 | https://github.com/kevmarca-sys/bl-product-service |
| bl-product-service-replicate (réplica) | 8082 | https://github.com/kevmarca-sys/bl-product-service-replicate |

## Cómo levantar los tres servicios (en este orden)

Requisitos: Java 17 o superior. Cada servicio en su propia terminal o en IntelliJ.

1. **bl-product-service** (8081): `gradlew.bat bootRun` → esperar `Tomcat started on port 8081`
2. **bl-product-service-replicate** (8082): `gradlew.bat bootRun` → esperar `Tomcat started on port 8082`
3. **bff-product-service** (8080): `gradlew.bat bootRun` → esperar `Tomcat started on port 8080`

En Linux/macOS usar `./gradlew bootRun`. En IntelliJ: ejecutar la clase `...Application` de cada proyecto.

Para probar el timeout (escenario E8), levantar el principal con retardo:

```bash
gradlew.bat bootRun --args="--app.delay-ms=3000"
```

## Endpoints

| Endpoint | Caso | HTTP |
|---|---|---|
| `POST /api/products` | Creado en las dos bases | 201 + `Location` |
| | Cuerpo inválido | 400 |
| | Falla el principal, o falla la réplica (se deshizo el principal) | 503 |
| `GET /api/products` | Desde el principal o la réplica (`X-Data-Source`) | 200 |
| | Fallan el principal y la réplica | 503 |
| `GET /api/products/{id}` | Encontrado (`X-Data-Source`) | 200 |
| | No existe | 404 |
| | Fallan el principal y la réplica | 503 |
| `PUT /api/products/{id}` | Actualizado en las dos bases | 200 |
| | Cuerpo inválido / No existe | 400 / 404 |
| | Falla el principal, o falla la réplica (se restauró el principal) | 503 |
| `DELETE /api/products/{id}` | Eliminado en las dos bases | 204 |
| | No existe | 404 |
| | Falla el principal, o falla la réplica (se restauró el principal) | 503 |

## Resiliencias

| Resiliencia | Dónde | Configuración |
|---|---|---|
| Timeout | Todas las llamadas a los dos servicios | 2 s por intento (`connectTimeout`/`readTimeout` de Feign) |
| Reintentos | Todas las llamadas a los dos servicios | 3 intentos, 500 ms entre intentos; solo timeout, conexión rechazada o 5xx; nunca 4xx (`blServices`) |
| Circuit breaker | Lecturas al principal | Ventana 10, mínimo 5, 50 % de fallas, 10 s abierto, 3 llamadas en semiabierto (`blPrincipal`) |

Orden en que se aplican: **Reintentos → Circuit breaker → llamada con timeout**.

## Estructura

```
ec.cat.bff.product
├── client         BlProductServiceClient, BlProductServiceReplicateClient (OpenFeign)
│   ├── config     ClientConfig
│   └── resilience ProductServiceCalls (@Retry)
├── config         ResilienceEventsConfig (logs de reintentos y del circuito)
├── controller     ProductWriteController, ProductReadController
├── domain         Product, ErrorResponse, ReadResult
├── exception      GlobalExceptionHandler, ServiceUnavailableException
└── service        ProductWriteService, ProductReadService
    └── impl       ProductWriteServiceImpl (escrituras + deshacer), ProductReadServiceImpl (lecturas + fallback)
```

## Documentación (`docs/`)

- `arquitectura.drawio`, `secuencias.drawio`, `c4.drawio`
- `adr/ADR-001-timeout.md`, `adr/ADR-002-reintentos.md`, `adr/ADR-003-circuit-breaker.md`
- `coleccion.postman_collection.json` (escenarios E1 a E10)
