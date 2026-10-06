package com.antiprocrastinacion.notificaciones.service;

import com.antiprocrastinacion.notificaciones.repository.FirestoreReadRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Busca el fcmToken de un usuario y le envía la notificación, logueando el resultado
 * con el mismo formato que los consumidores existentes.
 *
 * Un fallo de Firestore se propaga (RuntimeException) para que el consumidor haga NACK.
 * Token ausente o inválido no es un error: se loguea y se sigue.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UserNotifier {

    private final FirestoreReadRepository repository;
    private final FcmNotificationService fcmService;

    public void notify(String userId, String groupId, String event, String title, String body) {
        Optional<String> tokenOpt = repository.getFcmToken(userId);

        if (tokenOpt.isEmpty()) {
            log.warn("FCM userId={} groupId={} event={} result=SKIPPED_NO_TOKEN", userId, groupId, event);
            return;
        }

        if (fcmService.send(tokenOpt.get(), title, body)) {
            log.info("FCM userId={} groupId={} event={} result=SENT", userId, groupId, event);
        } else {
            log.warn("FCM userId={} groupId={} event={} result=SKIPPED_INVALID_TOKEN", userId, groupId, event);
        }
    }
}
