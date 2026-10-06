package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.repository.FirestoreReadRepository;
import com.antiprocrastinacion.notificaciones.service.UserNotifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MemberJoinedConsumerTest {

    @Mock private FirestoreReadRepository repository;
    @Mock private UserNotifier notifier;
    @Mock private Channel channel;

    private MemberJoinedConsumer consumer;
    private static final long TAG = 1L;
    private static final String PAYLOAD =
            "{\"eventType\":\"member_joined\",\"groupId\":\"g1\",\"userId\":\"nuevo\",\"timestamp\":\"2026-01-01T00:00:00Z\"}";

    @BeforeEach
    void setUp() {
        consumer = new MemberJoinedConsumer(repository, notifier, new ObjectMapper());
    }

    @Test
    void notifiesOtherMembersWithTheNewMembersNameButNotTheNewMember() throws Exception {
        when(repository.getDisplayName("nuevo")).thenReturn(Optional.of("Ana"));
        when(repository.getGroupMemberIds("g1")).thenReturn(List.of("u1", "nuevo"));

        consumer.handle(PAYLOAD, channel, TAG);

        verify(notifier).notify(eq("u1"), eq("g1"), eq("member_joined"), anyString(), eq("Ana se unió a tu grupo 👋"));
        verify(notifier, never()).notify(eq("nuevo"), anyString(), anyString(), anyString(), anyString());
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void usesFallbackNameWhenDisplayNameMissing() throws Exception {
        when(repository.getDisplayName("nuevo")).thenReturn(Optional.empty());
        when(repository.getGroupMemberIds("g1")).thenReturn(List.of("u1"));

        consumer.handle(PAYLOAD, channel, TAG);

        verify(notifier).notify(eq("u1"), eq("g1"), eq("member_joined"), anyString(), eq("Alguien nuevo se unió a tu grupo 👋"));
    }

    @Test
    void nacksWhenFirestoreFails() throws Exception {
        when(repository.getDisplayName("nuevo")).thenThrow(new RuntimeException("down"));

        consumer.handle(PAYLOAD, channel, TAG);

        verify(channel).basicNack(TAG, false, false);
    }

    @Test
    void nacksWhenUserIdMissing() throws Exception {
        consumer.handle("{\"eventType\":\"member_joined\",\"groupId\":\"g1\"}", channel, TAG);

        verify(channel).basicNack(TAG, false, false);
    }
}
