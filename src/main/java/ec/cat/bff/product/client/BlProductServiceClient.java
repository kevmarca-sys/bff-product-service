package ec.cat.bff.product.client;

import ec.cat.bff.product.client.config.ClientConfig;
import ec.cat.bff.product.domain.Product;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/** Cliente HTTP del servicio de negocio PRINCIPAL (bl-product-service, puerto 8081). */
@FeignClient(name = "blProductServiceClient", url = "${client.bl-product-service.url}",
        configuration = ClientConfig.class)
public interface BlProductServiceClient {

    @PostMapping
    Product create(@RequestBody Product product);

    @GetMapping
    List<Product> findAll();

    @GetMapping("/{id}")
    Product findById(@PathVariable("id") String id);

    @PutMapping("/{id}")
    Product update(@PathVariable("id") String id, @RequestBody Product product);

    @DeleteMapping("/{id}")
    void delete(@PathVariable("id") String id);
}
