package com.antiprocrastinacion.notificaciones.consumer;

import com.antiprocrastinacion.notificaciones.config.QuietHours;
import com.antiprocrastinacion.notificaciones.service.UserNotifier;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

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
    private static final ZoneId AR = ZoneId.of("America/Argentina/Buenos_Aires");
    // 15/10/2026 21:00 en Argentina
    private static final Instant NOW = Instant.parse("2026-10-16T00:00:00Z");

    private static String payload(String timestamp) {
        return "{\"eventType\":\"streak_at_risk\",\"userId\":\"u1\",\"streakDays\":7,\"timestamp\":\"" + timestamp + "\"}";
    }

    @BeforeEach
    void setUp() {
        QuietHours quietHours = new QuietHours(true, 23, 8, AR, Clock.fixed(NOW, AR));
        consumer = new StreakAtRiskConsumer(notifier, new ObjectMapper(), quietHours);
    }

    @Test
    void notifiesTheUserWithTheStreakDaysAndAcks() throws Exception {
        consumer.handle(payload("2026-10-15T23:00:00Z"), channel, TAG);

        verify(notifier).notify(eq("u1"), isNull(), eq("streak_at_risk"), anyString(),
                eq("Te quedan pocas horas para mantener tu racha de 7 días ⏳"));
        verify(channel).basicAck(TAG, false);
    }

    @Test
    void discardsAndAcksAWarningFromAPreviousDay() throws Exception {
        consumer.handle(payload("2026-10-14T23:00:00Z"), channel, TAG);

        verifyNoInteractions(notifier);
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

        consumer.handle(payload("2026-10-15T23:00:00Z"), channel, TAG);

        verify(channel).basicNack(TAG, false, false);
        verify(channel, never()).basicAck(TAG, false);
    }
}
