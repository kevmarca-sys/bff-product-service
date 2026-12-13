# ADR-001: Timeout de 2 segundos en las llamadas del BFF

**Estado:** Aceptado
**Fecha:** 2026-12-12

## Contexto

El `bff-product-service` llama por HTTP a `bl-product-service` (principal, 8081) y a `bl-product-service-replicate` (réplica, 8082) en **todas** sus operaciones: cada escritura llama a los dos, y cada lectura llama al principal y, si falla, a la réplica.

Sin timeout, si el principal se queda colgado (por ejemplo, con `app.delay-ms=3000` o con la base H2 bloqueada), el hilo del BFF que atiende la petición queda esperando indefinidamente. El cliente (Postman) no recibe respuesta, el fallback a la réplica nunca llega a ejecutarse porque la llamada "no ha fallado" y, con varias peticiones a la vez, el pool de hilos de Tomcat del BFF se agota y el BFF deja de responder también para las operaciones que sí podrían funcionar. Un servicio de negocio lento termina tumbando al BFF completo.

## Decisión

Configurar un **timeout de 2 segundos por intento** en los dos clientes OpenFeign (`connectTimeout: 2000` y `readTimeout: 2000` en `application.yaml`, configuración `default`). Aplica a **escrituras y lecturas**, al principal y a la réplica.

Cuando se supera, Feign lanza `RetryableException`, que el reintento (ADR-002) sí reintenta y que el circuit breaker (ADR-003) cuenta como falla.

## Alternativas consideradas

1. **Timeout de 5 segundos o más.** Descartado: con 3 intentos y 500 ms de espera, una petición podría tardar más de 16 s antes del fallback. Los servicios de negocio son CRUD sobre H2 local y responden en milisegundos; 5 s no aporta tolerancia real, solo más espera.
2. **Timeout de 500 ms.** Descartado: el primer acceso a H2 en archivo y el arranque en frío de la JVM pueden tardar más de 500 ms, y se producirían fallas falsas que abrirían el circuito sin que el servicio esté caído.
3. **`TimeLimiter` de Resilience4j en lugar del timeout de Feign.** Descartado: el `TimeLimiter` exige llamadas asíncronas (`CompletableFuture`) y no cancela la petición HTTP en curso. El timeout del cliente HTTP corta la conexión de verdad y funciona igual con el código síncrono.

## Consecuencias

**Lo que se gana**
- Ninguna llamada a un servicio de negocio bloquea al BFF más de 2 s por intento.
- Un servicio lento se trata igual que uno caído: se reintenta y, en lecturas, se va a la réplica (escenario E8).

**Lo que se pierde o se complica**
- **Tiempo máximo de una petición:** 3 intentos × 2 s + 2 esperas × 0,5 s = **7 s** por servicio. En una escritura con la réplica lenta: 7 s (réplica) + el deshacer en el principal (hasta 7 s más) ≈ **14 s** en el peor caso.
- Una respuesta que llega a los 2,1 s se descarta aunque fuera válida. En una escritura, el servicio de negocio pudo haberla guardado igual; por eso los servicios de negocio tratan el id repetido como "ya existe igual" (200) y no lo duplican.
- El valor queda fijo en la configuración; si los servicios de negocio se mueven a otra red con más latencia, hay que revisarlo.
