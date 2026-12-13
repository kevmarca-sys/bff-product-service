package ec.cat.bff.product.domain;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.math.BigDecimal;

/**
 * Producto (sección 2 y 4.3 del enunciado).
 * El BFF valida estas reglas ANTES de llamar a cualquier servicio de negocio.
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    /** UUID: lo genera el BFF al crear y es el mismo en las dos bases. */
    private String id;

    @NotBlank(message = "es obligatorio")
    @Size(min = 1, max = 100, message = "debe tener entre 1 y 100 caracteres")
    private String nombre;

    @Size(max = 500, message = "debe tener máximo 500 caracteres")
    private String descripcion;

    @NotNull(message = "es obligatorio")
    @DecimalMin(value = "0.0", inclusive = false, message = "debe ser mayor que 0")
    @Digits(integer = 10, fraction = 2, message = "debe tener máximo 2 decimales")
    private BigDecimal precio;

    @NotNull(message = "es obligatorio")
    @Min(value = 0, message = "debe ser mayor o igual a 0")
    private Integer stock;

    /** Copia del producto (para guardar el estado anterior y poder deshacer). */
    public Product copy() {
        return new Product(id, nombre, descripcion, precio, stock);
    }
}
