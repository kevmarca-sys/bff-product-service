package ec.cat.bff.product.domain;

import lombok.Builder;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Formato de error común a los tres servicios (sección 4.3):
 * { "timestamp", "status", "error", "message", "path" }
 */
@Getter
@Builder
public class ErrorResponse {

    private final String timestamp;
    private final int status;
    private final String error;
    private final String message;
    private final String path;

    public static ErrorResponse of(HttpStatus status, String message, String path) {
        return ErrorResponse.builder()
                .timestamp(Instant.now().truncatedTo(ChronoUnit.SECONDS).toString())
                .status(status.value())
                .error(status.getReasonPhrase())
                .message(message)
                .path(path)
                .build();
    }
}
