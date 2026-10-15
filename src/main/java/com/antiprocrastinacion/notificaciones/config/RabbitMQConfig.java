package com.antiprocrastinacion.notificaciones.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
public class RabbitMQConfig {

    /** Sufijo de la cola de fallidos de cada cola: streak_broken → streak_broken.dlq. */
    public static final String DLQ_SUFFIX = ".dlq";

    public static final List<String> EVENT_QUEUES = List.of(
            "ranking_changed", "challenge_ended", "streak_broken",
            "challenge_started", "member_joined", "streak_milestone", "streak_at_risk");

    /**
     * Cola durable cuyos mensajes rechazados (NACK sin reencolar) RabbitMQ mueve solo a {@code <nombre>.dlq}.
     * Debe declararse igual que en el Módulo de eventos: si los argumentos difieren, RabbitMQ
     * rechaza la declaración (PRECONDITION_FAILED).
     */
    static Queue withDeadLetter(String name) {
        return QueueBuilder.durable(name)
                .deadLetterExchange("")
                .deadLetterRoutingKey(name + DLQ_SUFFIX)
                .build();
    }

    @Bean
    public Declarables deadLetterQueues() {
        return new Declarables(EVENT_QUEUES.stream()
                .map(name -> QueueBuilder.durable(name + DLQ_SUFFIX).build())
                .toList());
    }

    @Bean
    public Queue rankingChangedQueue() {
        return withDeadLetter("ranking_changed");
    }

    @Bean
    public Queue challengeEndedQueue() {
        return withDeadLetter("challenge_ended");
    }

    @Bean
    public Queue streakBrokenQueue() {
        return withDeadLetter("streak_broken");
    }

    @Bean
    public Queue challengeStartedQueue() {
        return withDeadLetter("challenge_started");
    }

    @Bean
    public Queue memberJoinedQueue() {
        return withDeadLetter("member_joined");
    }

    @Bean
    public Queue streakMilestoneQueue() {
        return withDeadLetter("streak_milestone");
    }

    @Bean
    public Queue streakAtRiskQueue() {
        return withDeadLetter("streak_at_risk");
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /**
     * Entrega el cuerpo del mensaje como String sin importar el content-type.
     * Los consumidores reciben el JSON crudo (String) y lo parsean con ObjectMapper;
     * con Jackson2JsonMessageConverter un JSON application/json no se puede convertir a String.
     */
    public MessageConverter listenerMessageConverter() {
        return new MessageConverter() {
            @Override
            public Message toMessage(Object object, MessageProperties properties) {
                return new Message(String.valueOf(object).getBytes(StandardCharsets.UTF_8), properties);
            }

            @Override
            public Object fromMessage(Message message) {
                return new String(message.getBody(), StandardCharsets.UTF_8);
            }
        };
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setMessageConverter(listenerMessageConverter());
        // Una excepción no prevista en un consumidor no debe reencolar el mensaje en bucle: va a la DLQ.
        factory.setDefaultRequeueRejected(false);
        return factory;
    }
}
