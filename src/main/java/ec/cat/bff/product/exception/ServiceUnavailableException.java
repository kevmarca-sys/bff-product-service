package ec.cat.bff.product.exception;

/** Un servicio de negocio no respondió (después de los reintentos): el BFF responde 503. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
