package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.event.model.MemberJoinedEvent;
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

/** Avisa a los demás miembros del grupo que se sumó alguien (no al que se sumó). */
@Component
@RequiredArgsConstructor
@Slf4j
public class MemberJoinedConsumer {

    private final FirestoreReadRepository repository;
    private final UserNotifier notifier;
    private final ObjectMapper objectMapper;

    private static final String EVENT = "member_joined";
    private static final String TITLE = "Nuevo miembro en tu grupo";
    private static final String BODY_TEMPLATE = "%s se unió a tu grupo 👋";
    private static final String UNKNOWN_NAME = "Alguien nuevo";

    @RabbitListener(queues = "member_joined")
    public void handle(String payload,
                       Channel channel,
                       @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {

        MemberJoinedEvent event;
        try {
            event = objectMapper.readValue(payload, MemberJoinedEvent.class);
        } catch (Exception e) {
            log.error("{} payload malformed error={}", EVENT, e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        if (!StringUtils.hasText(event.getGroupId()) || !StringUtils.hasText(event.getUserId())) {
            log.error("{} groupId={} missing required field error=null or blank field", EVENT, event.getGroupId());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        try {
            String name = repository.getDisplayName(event.getUserId()).orElse(UNKNOWN_NAME);
            String body = String.format(BODY_TEMPLATE, name);
            List<String> members = repository.getGroupMemberIds(event.getGroupId());
            for (String userId : members) {
                if (!userId.equals(event.getUserId())) {
                    notifier.notify(userId, event.getGroupId(), EVENT, TITLE, body);
                }
            }
        } catch (RuntimeException e) {
            log.error("{} userId={} groupId={} Firestore failed error={}",
                    EVENT, event.getUserId(), event.getGroupId(), e.getMessage());
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        channel.basicAck(deliveryTag, false);
    }
}
