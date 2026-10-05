package com.antiprocrastinacion.notificaciones.queue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;

/**
 * Consume eventos.notificaciones con ACK manual (ver RabbitMQConfig).
 *  - OK                -> ACK
 *  - JSON/campos mal   -> NACK sin requeue (va a la DLQ)
 *  - fallo al procesar -> NACK con requeue una vez; si ya era reentrega, NACK sin requeue (DLQ)
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventoConsumer {

    private final ObjectMapper objectMapper;

    @RabbitListener(queues = QueueConfig.EVENTS_QUEUE)
    public void handle(Message message,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        EventoMessage evento;
        try {
            evento = objectMapper.readValue(message.getBody(), EventoMessage.class);
        } catch (Exception e) {
            log.error("evento payload malformed error={}", e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!StringUtils.hasText(evento.getEventType())) {
            log.error("evento missing eventType eventId={}", evento.getEventId());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        try {
            procesar(evento);
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            boolean reentregado = message.getMessageProperties().isRedelivered();
            log.error("evento={} eventId={} processing failed redelivered={} error={}",
                    evento.getEventType(), evento.getEventId(), reentregado, e.getMessage());
            channel.basicNack(deliveryTag, false, !reentregado);
        }
    }

    /** Simulación del envío de la notificación. */
    void procesar(EventoMessage evento) throws InterruptedException {
        log.info("Procesando evento={} eventId={} userId={} groupId={} data={}",
                evento.getEventType(), evento.getEventId(), evento.getUserId(),
                evento.getGroupId(), evento.getData());
        Thread.sleep(200);
        log.info("Notificación simulada enviada evento={} eventId={}",
                evento.getEventType(), evento.getEventId());
    }
}
