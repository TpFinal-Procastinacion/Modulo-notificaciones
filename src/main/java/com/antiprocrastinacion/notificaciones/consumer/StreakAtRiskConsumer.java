package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.config.QuietHours;
import com.antiprocrastinacion.notificaciones.event.model.StreakAtRiskEvent;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Avisa al usuario que su racha está por perderse.
 *
 * Si el aviso es de un día anterior (por ejemplo, quedó esperando en la cola durante el horario
 * de silencio), ya no tiene sentido: se confirma y se descarta sin notificar.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StreakAtRiskConsumer {

    private final UserNotifier notifier;
    private final ObjectMapper objectMapper;
    private final QuietHours quietHours;

    private static final String EVENT = "streak_at_risk";
    private static final String TITLE = "¡Tu racha está en riesgo!";
    private static final String BODY_TEMPLATE = "Te quedan pocas horas para mantener tu racha de %d días ⏳";

    @RabbitListener(queues = "streak_at_risk")
    public void handle(String payload,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        StreakAtRiskEvent event;
        try {
            event = objectMapper.readValue(payload, StreakAtRiskEvent.class);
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

        LocalDate eventDay = dayOf(event.getTimestamp());
        if (eventDay != null && eventDay.isBefore(quietHours.today())) {
            log.info("{} userId={} expired eventDate={} result=DISCARDED_EXPIRED", EVENT, event.getUserId(), eventDay);
            channel.basicAck(deliveryTag, false);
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

    private LocalDate dayOf(String timestamp) {
        try {
            return timestamp == null ? null : Instant.parse(timestamp).atZone(quietHours.zone()).toLocalDate();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
