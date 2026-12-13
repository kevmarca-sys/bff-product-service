package ec.cat.bff.product.service;

import ec.cat.bff.product.domain.Product;
import ec.cat.bff.product.domain.ReadResult;

import java.util.List;

/** Lecturas: solo del principal, con la réplica como fallback (sección 3.2). */
public interface ProductReadService {

    ReadResult<List<Product>> findAll();

    ReadResult<Product> findById(String id);
}
