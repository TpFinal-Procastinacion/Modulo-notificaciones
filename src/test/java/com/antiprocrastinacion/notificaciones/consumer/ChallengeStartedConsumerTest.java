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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChallengeStartedConsumerTest {

    @Mock private FirestoreReadRepository repository;
    @Mock private UserNotifier notifier;
    @Mock private Channel channel;

    private ChallengeStartedConsumer consumer;
    private static final long TAG = 1L;
    private static final String PAYLOAD =
            "{\"eventType\":\"challenge_started\",\"groupId\":\"g1\",\"challengeId\":\"c1\",\"timestamp\":\"2026-01-01T00:00:00Z\"}";

    @BeforeEach
    void setUp() {
        consumer = new ChallengeStartedConsumer(repository, notifier, new ObjectMapper());
    }

    @Test
    void notifiesEveryMemberAndAcks() throws Exception {
        when(repository.getGroupMemberIds("g1")).thenReturn(List.of("u1", "u2"));

        consumer.handle(PAYLOAD, channel, TAG);

        verify(notifier).notify(eq("u1"), eq("g1"), eq("challenge_started"), anyString(), anyString());
        verify(notifier).notify(eq("u2"), eq("g1"), eq("challenge_started"), anyString(), anyString());
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void nacksOnMalformedPayload() throws Exception {
        consumer.handle("no es json", channel, TAG);

        verify(channel).basicNack(TAG, false, false);
        verify(channel, never()).basicAck(TAG, false);
    }

    @Test
    void nacksWhenChallengeIdMissing() throws Exception {
        consumer.handle("{\"eventType\":\"challenge_started\",\"groupId\":\"g1\"}", channel, TAG);

        verify(channel).basicNack(TAG, false, false);
    }

    @Test
    void nacksWhenFirestoreFails() throws Exception {
        when(repository.getGroupMemberIds("g1")).thenReturn(List.of("u1"));
        doThrow(new RuntimeException("down")).when(notifier).notify(any(), any(), any(), any(), any());

        consumer.handle(PAYLOAD, channel, TAG);

        verify(channel).basicNack(TAG, false, false);
        verify(channel, never()).basicAck(TAG, false);
    }
}
