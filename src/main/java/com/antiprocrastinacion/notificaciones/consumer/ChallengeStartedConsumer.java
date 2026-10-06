package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.event.model.ChallengeStartedEvent;
import com.antiprocrastinacion.notificaciones.repository.FirestoreReadRepository;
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
import java.util.List;

/** Avisa a todos los miembros del grupo que empezó un desafío. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ChallengeStartedConsumer {

    private final FirestoreReadRepository repository;
    private final UserNotifier notifier;
    private final ObjectMapper objectMapper;

    private static final String EVENT = "challenge_started";
    private static final String TITLE = "¡Nuevo desafío!";
    private static final String BODY  = "Empezó un desafío en tu grupo. ¡A dar lo mejor! 💪";

    @RabbitListener(queues = "challenge_started")
    public void handle(String payload,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        ChallengeStartedEvent event;
        try {
            event = objectMapper.readValue(payload, ChallengeStartedEvent.class);
        } catch (Exception e) {
            log.error("{} payload malformed error={}", EVENT, e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!StringUtils.hasText(event.getGroupId()) || !StringUtils.hasText(event.getChallengeId())) {
            log.error("{} groupId={} missing required field error=null or blank field", EVENT, event.getGroupId());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        try {
            List<String> members = repository.getGroupMemberIds(event.getGroupId());
            for (String userId : members) {
                notifier.notify(userId, event.getGroupId(), EVENT, TITLE, BODY);
            }
        } catch (RuntimeException e) {
            log.error("{} groupId={} challengeId={} Firestore failed error={}",
                    EVENT, event.getGroupId(), event.getChallengeId(), e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        channel.basicAck(deliveryTag, false);
    }
}
