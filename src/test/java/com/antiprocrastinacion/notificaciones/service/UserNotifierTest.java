package com.antiprocrastinacion.notificaciones.service;

import com.antiprocrastinacion.notificaciones.repository.FirestoreReadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserNotifierTest {

    @Mock private FirestoreReadRepository repository;
    @Mock private FcmNotificationService fcmService;

    private UserNotifier notifier;

    @BeforeEach
    void setUp() {
        notifier = new UserNotifier(repository, fcmService);
    }

    @Test
    void sendsWhenUserHasToken() {
        when(repository.getFcmToken("u1")).thenReturn(Optional.of("tok"));
        when(fcmService.send("tok", "T", "B")).thenReturn(true);

        notifier.notify("u1", "g1", "ev", "T", "B");

        verify(fcmService).send("tok", "T", "B");
    }

    @Test
    void skipsWhenUserHasNoToken() {
        when(repository.getFcmToken("u1")).thenReturn(Optional.empty());

        notifier.notify("u1", "g1", "ev", "T", "B");

        verify(fcmService, never()).send(anyString(), anyString(), anyString());
    }

    @Test
    void propagatesFirestoreFailure() {
        when(repository.getFcmToken("u1")).thenThrow(new RuntimeException("down"));

        assertThatThrownBy(() -> notifier.notify("u1", "g1", "ev", "T", "B"))
                .isInstanceOf(RuntimeException.class);
    }
}
