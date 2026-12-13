package ec.cat.bff.product.controller;

import ec.cat.bff.product.domain.Product;
import ec.cat.bff.product.service.ProductWriteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Escrituras del BFF (sección 4.1):
 * POST   /api/products        201 (+ Location) · 400 · 503
 * PUT    /api/products/{id}   200 · 400 · 404 · 503
 * DELETE /api/products/{id}   204 · 404 · 503
 * @Valid: si el cuerpo es inválido responde 400 sin llamar a ningún servicio de negocio.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/products")
public class ProductWriteController {

    private final ProductWriteService productWriteService;

    @PostMapping
    public ResponseEntity<Product> create(@Valid @RequestBody Product product) {
        Product created = productWriteService.create(product);
        return ResponseEntity.created(URI.create("/api/products/" + created.getId())).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Product> update(@PathVariable String id, @Valid @RequestBody Product product) {
        return ResponseEntity.ok(productWriteService.update(id, product));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id) {
        productWriteService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
