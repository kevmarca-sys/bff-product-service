package ec.cat.bff.product.service.impl;

import ec.cat.bff.product.client.resilience.ProductServiceCalls;
import ec.cat.bff.product.domain.Product;
import ec.cat.bff.product.exception.ServiceUnavailableException;
import ec.cat.bff.product.service.ProductWriteService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Escrituras con réplica (sección 3.1):
 * 1. Escribe primero en el principal. Si falla (después de los reintentos) -> 503 y NO llama a la réplica.
 *    Si el principal responde 400 o 404 -> se devuelve ese mismo código y no se llama a la réplica.
 * 2. Si el principal respondió bien, escribe en la réplica.
 * 3. Si la réplica falla (después de los reintentos) -> se deshace lo hecho en el principal y se responde 503.
 * 4. Si el deshacer también falla -> log de error con el id y el texto INCONSISTENCIA, y 503.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductWriteServiceImpl implements ProductWriteService {

    private final ProductServiceCalls calls;

    @Override
    public Product create(Product product) {
        // El id lo genera el BFF, una sola vez: así es el mismo en las dos bases.
        String id = UUID.randomUUID().toString();
        product.setId(id);
        log.info("CREAR id={}: escribiendo en el principal", id);

        Product created = onPrincipal(() -> calls.principalCreate(product),
                "No se pudo crear el producto en el servicio principal");

        try {
            calls.replicaCreate(product);
            log.info("CREAR id={}: guardado en el principal y en la réplica (201)", id);
            return created;
        } catch (Exception replicaError) {
            log.error("CREAR id={}: la réplica falló después de los reintentos ({}). Deshaciendo en el principal...",
                    id, replicaError.getMessage());
            undo(id, () -> calls.principalDelete(id), "eliminar el producto recién creado");
            throw new ServiceUnavailableException("No se pudo replicar el producto; la operación se revirtió");
        }
    }

    @Override
    public Product update(String id, Product product) {
        product.setId(id);
        log.info("ACTUALIZAR id={}: leyendo el producto actual del principal", id);
        Product previous = onPrincipal(() -> calls.principalFindById(id),
                "No se pudo leer el producto en el servicio principal").copy();

        Product updated = onPrincipal(() -> calls.principalUpdate(id, product),
                "No se pudo actualizar el producto en el servicio principal");

        try {
            calls.replicaUpdate(id, product);
            log.info("ACTUALIZAR id={}: actualizado en el principal y en la réplica (200)", id);
            return updated;
        } catch (Exception replicaError) {
            log.error("ACTUALIZAR id={}: la réplica falló después de los reintentos ({}). Restaurando valores anteriores en el principal...",
                    id, replicaError.getMessage());
            undo(id, () -> calls.principalUpdate(id, previous), "restaurar los valores anteriores");
            throw new ServiceUnavailableException("No se pudo replicar la actualización; la operación se revirtió");
        }
    }

    @Override
    public void delete(String id) {
        log.info("ELIMINAR id={}: leyendo el producto actual del principal", id);
        Product previous = onPrincipal(() -> calls.principalFindById(id),
                "No se pudo leer el producto en el servicio principal").copy();

        onPrincipal(() -> {
            calls.principalDelete(id);
            return null;
        }, "No se pudo eliminar el producto en el servicio principal");

        try {
            calls.replicaDelete(id);
            log.info("ELIMINAR id={}: eliminado en el principal y en la réplica (204)", id);
        } catch (FeignException.NotFound alreadyGone) {
            // La réplica ya no lo tenía: el resultado final es el mismo (no existe en ninguna base).
            log.warn("ELIMINAR id={}: la réplica respondió 404, ya no existía allí", id);
        } catch (Exception replicaError) {
            log.error("ELIMINAR id={}: la réplica falló después de los reintentos ({}). Volviendo a crear el producto en el principal...",
                    id, replicaError.getMessage());
            undo(id, () -> calls.principalCreate(previous), "volver a crear el producto con el mismo id y valores");
            throw new ServiceUnavailableException("No se pudo replicar la eliminación; la operación se revirtió");
        }
    }

    /**
     * Ejecuta una operación en el principal.
     * - 4xx (400, 404, 409): se propaga tal cual para devolver el mismo código al cliente.
     * - Cualquier otra falla (timeout, conexión rechazada, 5xx, ya reintentada): 503 sin tocar la réplica.
     */
    private <T> T onPrincipal(PrincipalCall<T> call, String errorMessage) {
        try {
            return call.run();
        } catch (FeignException.FeignClientException clientError) {
            log.info("El principal respondió {}: se devuelve el mismo código y no se llama a la réplica",
                    clientError.status());
            throw clientError;
        } catch (Exception principalError) {
            log.error("{} después de los reintentos ({}). No se llama a la réplica -> 503",
                    errorMessage, principalError.getMessage());
            throw new ServiceUnavailableException(errorMessage, principalError);
        }
    }

    /** Deshace en el principal. Si también falla, deja constancia de la INCONSISTENCIA. */
    private void undo(String id, Runnable compensation, String description) {
        try {
            compensation.run();
            log.info("DESHACER id={}: se pudo {} en el principal. Las dos bases quedan iguales.", id, description);
        } catch (Exception undoError) {
            log.error("INCONSISTENCIA id={}: no se pudo {} en el principal ({}). El producto quedó distinto entre principal y réplica.",
                    id, description, undoError.getMessage());
        }
    }

    @FunctionalInterface
    private interface PrincipalCall<T> {
        T run();
    }
}
