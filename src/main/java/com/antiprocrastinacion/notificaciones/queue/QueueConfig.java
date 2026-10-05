package com.antiprocrastinacion.notificaciones.queue;

import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topología de la cola que conecta Módulo de eventos (productor) con
 * Módulo de notificaciones (consumidor). Ambos módulos deben declararla igual,
 * si no RabbitMQ rechaza la redeclaración (PRECONDITION_FAILED).
 *
 * Se usa el exchange por defecto: routing key == nombre de la cola.
 * Los mensajes rechazados (nack sin requeue) van a la dead-letter queue.
 */
@Configuration
public class QueueConfig {

    public static final String EVENTS_QUEUE = "eventos.notificaciones";
    public static final String EVENTS_DLQ   = "eventos.notificaciones.dlq";

    @Bean
    public Queue eventosNotificacionesQueue() {
        return QueueBuilder.durable(EVENTS_QUEUE)
                .withArgument("x-dead-letter-exchange", "")
                .withArgument("x-dead-letter-routing-key", EVENTS_DLQ)
                .build();
    }

    @Bean
    public Queue eventosNotificacionesDlq() {
        return QueueBuilder.durable(EVENTS_DLQ).build();
    }
}
