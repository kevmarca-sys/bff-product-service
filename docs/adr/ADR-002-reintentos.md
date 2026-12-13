# ADR-002: Reintentos en las llamadas a los servicios de negocio

**Estado:** Aceptado
**Fecha:** 2026-12-12

## Contexto

Las fallas entre el BFF y los servicios de negocio no siempre son definitivas: un servicio que se está reiniciando rechaza conexiones durante unos segundos, un pico de carga provoca un timeout aislado o un error 5xx momentáneo. Sin reintentos, cualquiera de esos fallos transitorios se convierte directamente en un error para el cliente:

- En una **escritura**, un fallo momentáneo de la réplica obliga a deshacer lo hecho en el principal y responder 503, aunque una segunda llamada 500 ms después habría funcionado.
- En una **lectura**, un fallo puntual del principal manda la petición a la réplica y suma fallas al circuit breaker sin que el principal esté realmente caído.

A la vez, reintentar todo es peligroso: un 400 (datos inválidos) o un 404 (no existe) van a responder igual en cada intento, y reintentarlos solo multiplica la carga y la espera.

## Decisión

Aplicar **reintentos con Resilience4j** (`@Retry(name = "blServices")`) en **todas** las llamadas del BFF a los dos servicios de negocio, escrituras y lecturas:

- `max-attempts: 3`: 3 intentos en total (el original + 2 reintentos).
- `wait-duration: 500ms` entre intentos.
- Se reintenta **solo** ante `feign.RetryableException` (timeout o conexión rechazada) y `FeignServerException` (5xx).
- **Nunca** se reintenta un 4xx (`ignore-exceptions: FeignClientException`).
- El cliente Feign tiene `Retryer.NEVER_RETRY`, para que no haya reintentos duplicados.

Como un reintento puede llegar después de que el primer intento sí se guardó, los servicios de negocio responden 200 (no 201) cuando reciben un id que ya existe con los mismos datos, y 409 si existe con datos distintos.

## Alternativas consideradas

1. **Reintentos sin espera.** Descartado: si el servicio se está reiniciando, los 3 intentos ocurren en el mismo segundo y fallan todos; además, golpean de inmediato a un servicio que ya está con problemas.
2. **`Retryer` propio de Feign** (como en el ejemplo de clase). Descartado: reintenta solo `RetryableException` y no distingue 5xx de 4xx sin un `ErrorDecoder` adicional; Resilience4j permite declarar qué se reintenta y qué no en el yaml y expone las métricas en `/actuator/retries`.
3. **Más intentos (5) o espera exponencial.** Descartado: con el timeout de 2 s, 5 intentos llevan una petición a más de 12 s solo en el principal; para un CRUD interno, 3 intentos cubren los fallos transitorios sin alargar demasiado la respuesta.

## Consecuencias

**Lo que se gana**
- Los fallos transitorios (reinicio, pico, timeout aislado) no llegan al cliente ni provocan un deshacer innecesario.
- Los 4xx responden de inmediato con su código (E9: el 404 no se reintenta).

**Lo que se pierde o se complica**
- Cuando un servicio está realmente caído, la petición tarda más antes de fallar: hasta **7 s** por servicio (3 × 2 s de timeout + 2 × 0,5 s de espera), y el cliente espera todo ese tiempo antes del 503 o del fallback.
- Un servicio caído recibe el triple de llamadas (3 por petición), lo que también hace que el circuit breaker se abra más rápido: 2 peticiones fallidas ya suman 6 llamadas fallidas.
- Las escrituras dejan de ser "una sola llamada": se necesita que la creación en los servicios de negocio sea idempotente (201/200/409) para no duplicar productos.
