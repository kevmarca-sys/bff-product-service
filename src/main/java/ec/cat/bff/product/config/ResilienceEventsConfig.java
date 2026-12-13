package ec.cat.bff.product.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.registry.EntryAddedEvent;
import io.github.resilience4j.core.registry.EntryRemovedEvent;
import io.github.resilience4j.core.registry.EntryReplacedEvent;
import io.github.resilience4j.core.registry.RegistryEventConsumer;
import io.github.resilience4j.retry.Retry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Deja en el log lo que hacen las resiliencias (evidencias E3, E6, E7 y E8):
 * cada reintento, los reintentos agotados, los cambios de estado del circuito
 * y las llamadas rechazadas con el circuito abierto.
 */
@Slf4j
@Configuration
public class ResilienceEventsConfig {

    @Bean
    public RegistryEventConsumer<Retry> retryEventLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<Retry> event) {
                logRetry(event.getAddedEntry());
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<Retry> event) {
                // nada que registrar
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<Retry> event) {
                logRetry(event.getNewEntry());
            }
        };
    }

    @Bean
    public RegistryEventConsumer<CircuitBreaker> circuitBreakerEventLogger() {
        return new RegistryEventConsumer<>() {
            @Override
            public void onEntryAddedEvent(EntryAddedEvent<CircuitBreaker> event) {
                logCircuitBreaker(event.getAddedEntry());
            }

            @Override
            public void onEntryRemovedEvent(EntryRemovedEvent<CircuitBreaker> event) {
                // nada que registrar
            }

            @Override
            public void onEntryReplacedEvent(EntryReplacedEvent<CircuitBreaker> event) {
                logCircuitBreaker(event.getNewEntry());
            }
        };
    }

    private static void logRetry(Retry retry) {
        int maxAttempts = retry.getRetryConfig().getMaxAttempts();
        retry.getEventPublisher()
                .onRetry(e -> log.warn("Retry '{}': intento {}/{} falló ({}). Se reintenta en {} ms",
                        e.getName(), e.getNumberOfRetryAttempts(), maxAttempts,
                        e.getLastThrowable().getClass().getSimpleName(), e.getWaitInterval().toMillis()))
                .onError(e -> log.error("Retry '{}': se agotaron los {} intentos ({})",
                        e.getName(), e.getNumberOfRetryAttempts(),
                        e.getLastThrowable().getClass().getSimpleName()));
    }

    private static void logCircuitBreaker(CircuitBreaker circuitBreaker) {
        circuitBreaker.getEventPublisher()
                .onStateTransition(e -> log.warn("Circuit breaker '{}' cambió de estado: {} -> {}",
                        e.getCircuitBreakerName(),
                        e.getStateTransition().getFromState(),
                        e.getStateTransition().getToState()))
                .onCallNotPermitted(e -> log.warn(
                        "Circuit breaker '{}' ABIERTO: llamada rechazada sin contactar al principal (no se espera el timeout)",
                        e.getCircuitBreakerName()));
    }
}
