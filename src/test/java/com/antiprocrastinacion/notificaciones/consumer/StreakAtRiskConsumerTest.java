package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.service.UserNotifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class StreakAtRiskConsumerTest {

    @Mock private UserNotifier notifier;
    @Mock private Channel channel;

    private StreakAtRiskConsumer consumer;
    private static final long TAG = 1L;
    private static final String PAYLOAD =
            "{\"eventType\":\"streak_at_risk\",\"userId\":\"u1\",\"streakDays\":7,\"timestamp\":\"2026-01-01T00:00:00Z\"}";

    @BeforeEach
    void setUp() {
        consumer = new StreakAtRiskConsumer(notifier, new ObjectMapper());
    }

    @Test
    void notifiesTheUserWithTheStreakDaysAndAcks() throws Exception {
        consumer.handle(PAYLOAD, channel, TAG);

        verify(notifier).notify(eq("u1"), isNull(), eq("streak_at_risk"), anyString(), eq("Te quedan pocas horas para mantener tu racha de 7 días ⏳"));
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void nacksWhenStreakDaysMissing() throws Exception {
        consumer.handle("{\"eventType\":\"streak_at_risk\",\"userId\":\"u1\"}", channel, TAG);

        verify(channel).basicNack(TAG, false, false);
        verifyNoInteractions(notifier);
    }

    @Test
    void nacksOnMalformedPayload() throws Exception {
        consumer.handle("no es json", channel, TAG);

        verify(channel).basicNack(TAG, false, false);
    }

    @Test
    void nacksWhenFirestoreFails() throws Exception {
        doThrow(new RuntimeException("down")).when(notifier).notify(any(), any(), any(), any(), any());

        consumer.handle(PAYLOAD, channel, TAG);

        verify(channel).basicNack(TAG, false, false);
        verify(channel, never()).basicAck(TAG, false);
    }
}
