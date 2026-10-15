package com.antiprocrastinacion.notificaciones.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Horario en el que no se envían notificaciones (por defecto de 23 a 8, hora de Argentina).
 * Si el inicio es mayor que el fin, el horario cruza la medianoche.
 */
@Component
public class QuietHours {

    private final boolean enabled;
    private final int startHour;
    private final int endHour;
    private final ZoneId zone;
    private final Clock clock;

    @Autowired
    public QuietHours(@Value("${notificaciones.quiet-hours.enabled:true}") boolean enabled,
                      @Value("${notificaciones.quiet-hours.start:23}") int startHour,
                      @Value("${notificaciones.quiet-hours.end:8}") int endHour,
                      @Value("${notificaciones.quiet-hours.zone:America/Argentina/Buenos_Aires}") String zone) {
        this(enabled, startHour, endHour, ZoneId.of(zone), Clock.systemUTC());
    }

    public QuietHours(boolean enabled, int startHour, int endHour, ZoneId zone, Clock clock) {
        this.enabled = enabled;
        this.startHour = startHour;
        this.endHour = endHour;
        this.zone = zone;
        this.clock = clock;
    }

    public boolean isQuietNow() {
        if (!enabled || startHour == endHour) {
            return false;
        }
        int hour = ZonedDateTime.now(clock).withZoneSameInstant(zone).getHour();
        return startHour < endHour
                ? hour >= startHour && hour < endHour
                : hour >= startHour || hour < endHour;
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    public ZoneId zone() {
        return zone;
    }

    public int startHour() {
        return startHour;
    }

    public int endHour() {
        return endHour;
    }

    public boolean enabled() {
        return enabled;
    }
}
