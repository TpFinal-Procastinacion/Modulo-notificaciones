package com.antiprocrastinacion.notificaciones.config;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class QuietHoursTest {

    private static final ZoneId AR = ZoneId.of("America/Argentina/Buenos_Aires");

    private static QuietHours at(int hour, int start, int end, boolean enabled) {
        ZonedDateTime now = ZonedDateTime.of(2026, 10, 15, hour, 30, 0, 0, AR);
        return new QuietHours(enabled, start, end, AR, Clock.fixed(now.toInstant(), AR));
    }

    @Test
    void windowCrossingMidnightIsQuietAtNightAndEarlyMorning() {
        assertThat(at(23, 23, 8, true).isQuietNow()).isTrue();
        assertThat(at(2, 23, 8, true).isQuietNow()).isTrue();
        assertThat(at(7, 23, 8, true).isQuietNow()).isTrue();
    }

    @Test
    void windowCrossingMidnightIsNotQuietDuringTheDay() {
        assertThat(at(8, 23, 8, true).isQuietNow()).isFalse();
        assertThat(at(15, 23, 8, true).isQuietNow()).isFalse();
        assertThat(at(22, 23, 8, true).isQuietNow()).isFalse();
    }

    @Test
    void windowWithinTheSameDay() {
        assertThat(at(14, 13, 15, true).isQuietNow()).isTrue();
        assertThat(at(15, 13, 15, true).isQuietNow()).isFalse();
    }

    @Test
    void disabledOrEmptyWindowIsNeverQuiet() {
        assertThat(at(2, 23, 8, false).isQuietNow()).isFalse();
        assertThat(at(2, 8, 8, true).isQuietNow()).isFalse();
    }

    @Test
    void todayUsesTheConfiguredZone() {
        assertThat(at(23, 23, 8, true).today()).isEqualTo(LocalDate.of(2026, 10, 15));
    }
}
