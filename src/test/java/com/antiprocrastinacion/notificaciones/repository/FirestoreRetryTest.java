package com.antiprocrastinacion.notificaciones.repository;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FirestoreRetryTest {

    private final FirestoreRetry retry = new FirestoreRetry(3, 0);

    @Test
    void returnsOnFirstSuccessWithoutRetrying() {
        AtomicInteger calls = new AtomicInteger();

        String result = retry.call("op", () -> { calls.incrementAndGet(); return "ok"; });

        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(1);
    }

    @Test
    void retriesTransientFailureAndThenSucceeds() {
        AtomicInteger calls = new AtomicInteger();

        String result = retry.call("op", () -> {
            if (calls.incrementAndGet() < 3) {
                throw new RuntimeException("timeout");
            }
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(calls).hasValue(3);
    }

    @Test
    void givesUpAfterMaxAttemptsAndPropagates() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> retry.call("op", () -> {
            calls.incrementAndGet();
            throw new RuntimeException("down");
        })).hasMessage("down");

        assertThat(calls).hasValue(3);
    }

    @Test
    void noneMakesASingleAttempt() {
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> FirestoreRetry.none().call("op", () -> {
            calls.incrementAndGet();
            throw new RuntimeException("down");
        })).isInstanceOf(RuntimeException.class);

        assertThat(calls).hasValue(1);
    }
}
