package com.antiprocrastinacion.notificaciones.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.AcknowledgeMode;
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

@Configuration
public class RabbitMQConfig {

    @Bean
    public Queue rankingChangedQueue() {
        return QueueBuilder.durable("ranking_changed").build();
    }

    @Bean
    public Queue challengeEndedQueue() {
        return QueueBuilder.durable("challenge_ended").build();
    }

    @Bean
    public Queue streakBrokenQueue() {
        return QueueBuilder.durable("streak_broken").build();
    }

    @Bean
    public Queue challengeStartedQueue() {
        return QueueBuilder.durable("challenge_started").build();
    }

    @Bean
    public Queue memberJoinedQueue() {
        return QueueBuilder.durable("member_joined").build();
    }

    @Bean
    public Queue streakMilestoneQueue() {
        return QueueBuilder.durable("streak_milestone").build();
    }

    @Bean
    public Queue streakAtRiskQueue() {
        return QueueBuilder.durable("streak_at_risk").build();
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
        return factory;
    }
}
