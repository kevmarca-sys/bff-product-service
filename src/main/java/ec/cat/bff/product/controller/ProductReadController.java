package ec.cat.bff.product.controller;

import ec.cat.bff.product.domain.Product;
import ec.cat.bff.product.domain.ReadResult;
import ec.cat.bff.product.service.ProductReadService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Lecturas del BFF (sección 4.1):
 * GET /api/products        200 (lista, puede ser []) · 503
 * GET /api/products/{id}   200 · 404 · 503
 * Toda respuesta de lectura lleva la cabecera X-Data-Source: principal | replica.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/products")
public class ProductReadController {

    private static final String DATA_SOURCE_HEADER = "X-Data-Source";

    private final ProductReadService productReadService;

    @GetMapping
    public ResponseEntity<List<Product>> findAll() {
        ReadResult<List<Product>> result = productReadService.findAll();
        return ResponseEntity.ok().header(DATA_SOURCE_HEADER, result.source()).body(result.data());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Product> findById(@PathVariable String id) {
        ReadResult<Product> result = productReadService.findById(id);
        return ResponseEntity.ok().header(DATA_SOURCE_HEADER, result.source()).body(result.data());
    }
}
