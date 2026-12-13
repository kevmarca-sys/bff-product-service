package ec.cat.bff.product.client.resilience;

import ec.cat.bff.product.client.BlProductServiceClient;
import ec.cat.bff.product.client.BlProductServiceReplicateClient;
import ec.cat.bff.product.domain.Product;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Llamadas a los servicios de negocio con REINTENTOS (Resilience4j, instancia "blServices"):
 * 3 intentos en total con 500 ms de espera, solo ante timeout, conexión rechazada o 5xx.
 * El timeout de 2 s por intento lo aplica el cliente Feign (application.yaml).
 * Cada método se reintenta por separado; el log muestra cada intento.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProductServiceCalls {

    private static final String RETRY = "blServices";

    private final BlProductServiceClient principalClient;
    private final BlProductServiceReplicateClient replicaClient;

    // ---------- PRINCIPAL ----------

    @Retry(name = RETRY)
    public Product principalCreate(Product product) {
        log.info("-> principal POST /products id={}", product.getId());
        return principalClient.create(product);
    }

    @Retry(name = RETRY)
    public Product principalFindById(String id) {
        log.info("-> principal GET /products/{}", id);
        return principalClient.findById(id);
    }

    @Retry(name = RETRY)
    public Product principalUpdate(String id, Product product) {
        log.info("-> principal PUT /products/{}", id);
        return principalClient.update(id, product);
    }

    @Retry(name = RETRY)
    public void principalDelete(String id) {
        log.info("-> principal DELETE /products/{}", id);
        principalClient.delete(id);
    }

    // ---------- RÉPLICA ----------

    @Retry(name = RETRY)
    public Product replicaCreate(Product product) {
        log.info("-> réplica POST /products id={}", product.getId());
        return replicaClient.create(product);
    }

    @Retry(name = RETRY)
    public List<Product> replicaFindAll() {
        log.info("-> réplica GET /products");
        return replicaClient.findAll();
    }

    @Retry(name = RETRY)
    public Product replicaFindById(String id) {
        log.info("-> réplica GET /products/{}", id);
        return replicaClient.findById(id);
    }

    @Retry(name = RETRY)
    public Product replicaUpdate(String id, Product product) {
        log.info("-> réplica PUT /products/{}", id);
        return replicaClient.update(id, product);
    }

    @Retry(name = RETRY)
    public void replicaDelete(String id) {
        log.info("-> réplica DELETE /products/{}", id);
        replicaClient.delete(id);
    }
}
