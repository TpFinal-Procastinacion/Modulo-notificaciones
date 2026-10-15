package com.antiprocrastinacion.notificaciones.scheduler;

import com.antiprocrastinacion.notificaciones.config.QuietHours;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Durante el horario de silencio detiene los consumidores: los mensajes no se pierden, quedan
 * esperando en RabbitMQ (colas durables) y se procesan cuando termina el horario.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class QuietHoursScheduler {

    private final QuietHours quietHours;
    private final RabbitListenerEndpointRegistry registry;

    private Boolean paused;

    @EventListener(ApplicationReadyEvent.class)
    void onApplicationReady() {
        if (quietHours.enabled()) {
            log.info("Horario de silencio configurado: de {}:00 a {}:00 ({})",
                    quietHours.startHour(), quietHours.endHour(), quietHours.zone());
        }
        apply();
    }

    @Scheduled(fixedDelayString = "${notificaciones.quiet-hours.check-interval-ms:30000}",
               initialDelayString = "${notificaciones.quiet-hours.check-interval-ms:30000}")
    public synchronized void apply() {
        boolean quiet = quietHours.isQuietNow();
        if (quiet) {
            registry.getListenerContainers().forEach(c -> {
                if (c.isRunning()) {
                    c.stop();
                }
            });
        } else {
            registry.getListenerContainers().forEach(c -> {
                if (!c.isRunning()) {
                    c.start();
                }
            });
        }

        if (paused == null || paused != quiet) {
            if (quiet) {
                log.info("Horario de silencio: consumo pausado hasta las {}:00, los mensajes esperan en la cola",
                        quietHours.endHour());
            } else if (paused != null) {
                log.info("Fin del horario de silencio: consumo reanudado");
            }
            paused = quiet;
        }
    }
}
