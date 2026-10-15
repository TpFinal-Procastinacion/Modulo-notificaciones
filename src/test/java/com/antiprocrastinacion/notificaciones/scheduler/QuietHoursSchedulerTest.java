package com.antiprocrastinacion.notificaciones.scheduler;

import com.antiprocrastinacion.notificaciones.config.QuietHours;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuietHoursSchedulerTest {

    private QuietHours quietHours;
    private MessageListenerContainer container;
    private QuietHoursScheduler scheduler;

    @BeforeEach
    void setUp() {
        quietHours = mock(QuietHours.class);
        container = mock(MessageListenerContainer.class);
        RabbitListenerEndpointRegistry registry = mock(RabbitListenerEndpointRegistry.class);
        when(registry.getListenerContainers()).thenReturn(List.of(container));
        scheduler = new QuietHoursScheduler(quietHours, registry);
    }

    @Test
    void stopsRunningConsumersDuringQuietHours() {
        when(quietHours.isQuietNow()).thenReturn(true);
        when(container.isRunning()).thenReturn(true);

        scheduler.apply();

        verify(container).stop();
    }

    @Test
    void restartsStoppedConsumersWhenQuietHoursEnd() {
        when(quietHours.isQuietNow()).thenReturn(false);
        when(container.isRunning()).thenReturn(false);

        scheduler.apply();

        verify(container).start();
    }

    @Test
    void leavesRunningConsumersAloneOutsideQuietHours() {
        when(quietHours.isQuietNow()).thenReturn(false);
        when(container.isRunning()).thenReturn(true);

        scheduler.apply();

        verify(container, never()).stop();
        verify(container, never()).start();
    }
}
