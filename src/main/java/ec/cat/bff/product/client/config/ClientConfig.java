package ec.cat.bff.product.client.config;

import feign.Logger;
import feign.Retryer;
import org.springframework.context.annotation.Bean;

/** Configuración común de los dos clientes Feign. */
public class ClientConfig {

    /**
     * Feign NO reintenta por su cuenta: los reintentos los hace Resilience4j (@Retry "blServices"),
     * que permite elegir exactamente qué se reintenta (timeout, conexión rechazada, 5xx) y qué no (4xx).
     */
    @Bean
    public Retryer retryer() {
        return Retryer.NEVER_RETRY;
    }

    /** Registra en el log cada llamada HTTP (método, URL, código de respuesta y tiempo). */
    @Bean
    public Logger.Level feignLoggerLevel() {
        return Logger.Level.BASIC;
    }
}
