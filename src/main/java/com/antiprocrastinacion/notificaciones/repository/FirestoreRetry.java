package com.antiprocrastinacion.notificaciones.repository;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * Reintenta una lectura de Firestore ante fallos pasajeros (red, timeout, servicio no disponible),
 * con espera creciente: 500 ms, 1 s, 2 s...
 *
 * Si se agotan los intentos se propaga la excepción y el consumidor hace NACK: el mensaje
 * termina en la cola de fallidos (.dlq) en vez de perderse.
 */
@Component
@Slf4j
public class FirestoreRetry {

    private final int maxAttempts;
    private final long initialBackoffMs;

    public FirestoreRetry(@Value("${notificaciones.retry.max-attempts:3}") int maxAttempts,
                          @Value("${notificaciones.retry.initial-backoff-ms:500}") long initialBackoffMs) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.initialBackoffMs = Math.max(0, initialBackoffMs);
    }

    /** Sin reintentos: un solo intento. */
    public static FirestoreRetry none() {
        return new FirestoreRetry(1, 0);
    }

    public <T> T call(String operation, Supplier<T> read) {
        long backoffMs = initialBackoffMs;
        for (int attempt = 1; ; attempt++) {
            try {
                return read.get();
            } catch (RuntimeException e) {
                if (attempt >= maxAttempts || Thread.currentThread().isInterrupted()) {
                    throw e;
                }
                log.warn("Firestore transient failure {} attempt={}/{} retryInMs={} error={}",
                        operation, attempt, maxAttempts, backoffMs, e.getMessage());
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
                backoffMs *= 2;
            }
        }
    }
}
