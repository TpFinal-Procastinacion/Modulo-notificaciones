package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.event.model.StreakMilestoneEvent;
import com.antiprocrastinacion.notificaciones.service.UserNotifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;

/** Felicita al usuario cuando su racha alcanza un hito. */
@Component
@RequiredArgsConstructor
@Slf4j
public class StreakMilestoneConsumer {

    private final UserNotifier notifier;
    private final ObjectMapper objectMapper;

    private static final String EVENT = "streak_milestone";
    private static final String TITLE = "¡Nuevo récord de racha!";
    private static final String BODY_TEMPLATE = "¡Llevas %d días de racha! Sigue así 🔥";

    @RabbitListener(queues = "streak_milestone")
    public void handle(String payload,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        StreakMilestoneEvent event;
        try {
            event = objectMapper.readValue(payload, StreakMilestoneEvent.class);
        } catch (Exception e) {
            log.error("{} payload malformed error={}", EVENT, e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!StringUtils.hasText(event.getUserId()) || event.getStreakDays() == null) {
            log.error("{} userId={} missing required field error=null or blank field", EVENT, event.getUserId());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        try {
            notifier.notify(event.getUserId(), null, EVENT, TITLE,
                    String.format(BODY_TEMPLATE, event.getStreakDays()));
        } catch (RuntimeException e) {
            log.error("{} userId={} Firestore failed error={}", EVENT, event.getUserId(), e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        channel.basicAck(deliveryTag, false);
    }
}
