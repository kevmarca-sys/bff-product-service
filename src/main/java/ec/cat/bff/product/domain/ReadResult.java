package ec.cat.bff.product.domain;

/**
 * Resultado de una lectura con el origen del dato, para la cabecera X-Data-Source.
 *
 * @param data   el producto o la lista de productos
 * @param source "principal" o "replica"
 */
public record ReadResult<T>(T data, String source) {

    public static final String PRINCIPAL = "principal";
    public static final String REPLICA = "replica";

    public static <T> ReadResult<T> fromPrincipal(T data) {
        return new ReadResult<>(data, PRINCIPAL);
    }

    public static <T> ReadResult<T> fromReplica(T data) {
        return new ReadResult<>(data, REPLICA);
    }
}
