package ec.cat.bff.product.service;

import ec.cat.bff.product.domain.Product;

/** Escrituras: se escribe en el principal y en la réplica (sección 3.1). */
public interface ProductWriteService {

    Product create(Product product);

    Product update(String id, Product product);

    void delete(String id);
}
