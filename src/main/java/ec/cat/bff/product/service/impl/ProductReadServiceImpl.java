package ec.cat.bff.product.service.impl;

import ec.cat.bff.product.client.BlProductServiceClient;
import ec.cat.bff.product.client.resilience.ProductServiceCalls;
import ec.cat.bff.product.domain.Product;
import ec.cat.bff.product.domain.ReadResult;
import ec.cat.bff.product.service.ProductReadService;
import feign.FeignException;
import feign.RetryableException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Lecturas (sección 3.2):
 * 1. Se lee SOLO del principal, a través del circuit breaker "blPrincipal".
 * 2. Si el principal falla (timeout, conexión rechazada o 5xx después de los 3 intentos)
 *    o el circuito está abierto, se lee de la réplica (fallback).
 * 3. Si la réplica también falla -> 503 (GlobalExceptionHandler).
 * 4. Un 404 del principal NO es una falla: no hay fallback (ningún método de fallback recibe un 4xx)
 *    y el circuit breaker lo ignora (ignore-exceptions en application.yaml).
 *
 * Orden de las resiliencias (por defecto en Resilience4j): Retry ( CircuitBreaker ( llamada con timeout de 2 s ) ).
 * El fallback está en @Retry: primero se agotan los 3 intentos al principal y recién después se va a la réplica.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductReadServiceImpl implements ProductReadService {

    private static final String RETRY = "blServices";
    private static final String CIRCUIT_BREAKER = "blPrincipal";

    private final BlProductServiceClient principalClient;
    private final ProductServiceCalls calls;

    // ---------------- LISTAR ----------------

    @Override
    @Retry(name = RETRY, fallbackMethod = "findAllFromReplica")
    @CircuitBreaker(name = CIRCUIT_BREAKER)
    public ReadResult<List<Product>> findAll() {
        log.info("-> principal GET /products");
        return ReadResult.fromPrincipal(principalClient.findAll());
    }

    private ReadResult<List<Product>> findAllFromReplica(CallNotPermittedException e) {
        log.warn("LISTAR: circuito abierto, se lee directo de la réplica");
        return ReadResult.fromReplica(calls.replicaFindAll());
    }

    private ReadResult<List<Product>> findAllFromReplica(RetryableException e) {
        log.warn("LISTAR: el principal no respondió después de los reintentos ({}). Fallback a la réplica", e.getMessage());
        return ReadResult.fromReplica(calls.replicaFindAll());
    }

    private ReadResult<List<Product>> findAllFromReplica(FeignException.FeignServerException e) {
        log.warn("LISTAR: el principal respondió {} después de los reintentos. Fallback a la réplica", e.status());
        return ReadResult.fromReplica(calls.replicaFindAll());
    }

    // ---------------- OBTENER POR ID ----------------

    @Override
    @Retry(name = RETRY, fallbackMethod = "findByIdFromReplica")
    @CircuitBreaker(name = CIRCUIT_BREAKER)
    public ReadResult<Product> findById(String id) {
        log.info("-> principal GET /products/{}", id);
        return ReadResult.fromPrincipal(principalClient.findById(id));
    }

    private ReadResult<Product> findByIdFromReplica(String id, CallNotPermittedException e) {
        log.warn("OBTENER id={}: circuito abierto, se lee directo de la réplica", id);
        return ReadResult.fromReplica(calls.replicaFindById(id));
    }

    private ReadResult<Product> findByIdFromReplica(String id, RetryableException e) {
        log.warn("OBTENER id={}: el principal no respondió después de los reintentos ({}). Fallback a la réplica",
                id, e.getMessage());
        return ReadResult.fromReplica(calls.replicaFindById(id));
    }

    private ReadResult<Product> findByIdFromReplica(String id, FeignException.FeignServerException e) {
        log.warn("OBTENER id={}: el principal respondió {} después de los reintentos. Fallback a la réplica",
                id, e.status());
        return ReadResult.fromReplica(calls.replicaFindById(id));
    }
}
