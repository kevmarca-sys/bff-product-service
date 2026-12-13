package ec.cat.bff.product.exception;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ec.cat.bff.product.domain.ErrorResponse;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * Traduce cada falla al código HTTP del contrato (sección 4.1) con el formato de error común.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final ObjectMapper objectMapper;

    /** 400: el cuerpo no cumple las reglas. El BFF NO llama a ningún servicio de negocio (E2). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        log.warn("{} {} -> 400 cuerpo inválido ({}). No se llama a ningún servicio de negocio.",
                req.getMethod(), req.getRequestURI(), message);
        return build(HttpStatus.BAD_REQUEST, message, req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        log.warn("{} {} -> 400 JSON inválido. No se llama a ningún servicio de negocio.",
                req.getMethod(), req.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "El cuerpo de la petición no es un JSON válido", req);
    }

    /** 4xx del servicio de negocio (400, 404, 409): se devuelve el mismo código al cliente. */
    @ExceptionHandler(FeignException.FeignClientException.class)
    public ResponseEntity<ErrorResponse> handleDownstreamClientError(FeignException.FeignClientException ex,
                                                                     HttpServletRequest req) {
        HttpStatus status = HttpStatus.valueOf(ex.status());
        return build(status, downstreamMessage(ex, status), req);
    }

    /** 503: el servicio de negocio no respondió y no hubo alternativa (escrituras, o principal y réplica caídos). */
    @ExceptionHandler(ServiceUnavailableException.class)
    public ResponseEntity<ErrorResponse> handleUnavailable(ServiceUnavailableException ex, HttpServletRequest req) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req);
    }

    /** 503: falla de red, timeout o 5xx que llegó hasta aquí (por ejemplo, la réplica también cayó en una lectura). */
    @ExceptionHandler({FeignException.class, CallNotPermittedException.class})
    public ResponseEntity<ErrorResponse> handleDownstreamDown(Exception ex, HttpServletRequest req) {
        log.error("{} {} -> 503: {}", req.getMethod(), req.getRequestURI(), ex.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE,
                "Los servicios de negocio no están disponibles en este momento", req);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Ruta no encontrada", req);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Error inesperado en {} {}", req.getMethod(), req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del BFF", req);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message, HttpServletRequest req) {
        return ResponseEntity.status(status).body(ErrorResponse.of(status, message, req.getRequestURI()));
    }

    /** Toma el "message" del error que devolvió el servicio de negocio (mismo formato de error). */
    private String downstreamMessage(FeignException ex, HttpStatus status) {
        try {
            JsonNode body = objectMapper.readTree(ex.contentUTF8());
            if (body != null && body.hasNonNull("message")) {
                return body.get("message").asText();
            }
        } catch (Exception ignored) {
            // el cuerpo no era JSON: se usa el mensaje genérico
        }
        return status.getReasonPhrase();
    }
}
