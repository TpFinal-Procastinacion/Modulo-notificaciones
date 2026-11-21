package com.antiprocrastinacion.notificaciones.repository;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutionException;

@Repository
@Slf4j
public class FirestoreReadRepository {

    private final Firestore firestore;
    private final FirestoreRetry retry;

    @Autowired
    public FirestoreReadRepository(Firestore firestore, FirestoreRetry retry) {
        this.firestore = firestore;
        this.retry = retry;
    }

    /** Sin reintentos (lo usan los tests). */
    public FirestoreReadRepository(Firestore firestore) {
        this(firestore, FirestoreRetry.none());
    }

    public Optional<String> getFcmToken(String userId) {
        return retry.call("getFcmToken userId=" + userId, () -> readFcmToken(userId));
    }

    public Optional<String> getChallengeWinner(String groupId, String challengeId) {
        return retry.call("getChallengeWinner groupId=" + groupId + " challengeId=" + challengeId,
                () -> readChallengeWinner(groupId, challengeId));
    }

    public List<String> getGroupMemberIds(String groupId) {
        return retry.call("getGroupMemberIds groupId=" + groupId, () -> readGroupMemberIds(groupId));
    }

    public Optional<String> getDisplayName(String userId) {
        return retry.call("getDisplayName userId=" + userId, () -> readDisplayName(userId));
    }

    private Optional<String> readFcmToken(String userId) {
        try {
            DocumentSnapshot doc = firestore
                    .collection("users")
                    .document(userId)
                    .get().get();

            if (!doc.exists()) {
                log.warn("Firestore document not found userId={}", userId);
                return Optional.empty();
            }

            String token = doc.getString("fcmToken");

            if (token == null && !doc.contains("fcmToken")) {
                log.warn("FCM token absent userId={}", userId);
                return Optional.empty();
            }

            if (!StringUtils.hasText(token)) {
                log.warn("FCM token blank userId={}", userId);
                return Optional.empty();
            }

            return Optional.of(token);

        } catch (ExecutionException e) {
            throw new RuntimeException("Firestore read failed userId=" + userId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Firestore read interrupted userId=" + userId, e);
        }
    }

    private Optional<String> readChallengeWinner(String groupId, String challengeId) {
        try {
            DocumentSnapshot doc = firestore
                    .collection("groups")
                    .document(groupId)
                    .collection("challenges")
                    .document(challengeId)
                    .get().get();

            if (!doc.exists()) {
                log.warn("Firestore challenge not found groupId={} challengeId={}", groupId, challengeId);
                return Optional.empty();
            }

            String winner = doc.getString("winner");

            if (StringUtils.hasText(winner)) {
                return Optional.of(winner);
            }

            // El esquema real de Firestore no guarda "winner" en el desafío (este servicio no
            // modifica Firestore): el ganador es el miembro del grupo con rank 1.
            log.info("Challenge winner field absent, using rank 1 member groupId={} challengeId={}",
                    groupId, challengeId);
            List<QueryDocumentSnapshot> top = firestore
                    .collection("groups")
                    .document(groupId)
                    .collection("members")
                    .whereEqualTo("rank", 1)
                    .limit(1)
                    .get().get()
                    .getDocuments();

            if (top == null || top.isEmpty()) {
                log.warn("Challenge winner absent groupId={} challengeId={}", groupId, challengeId);
                return Optional.empty();
            }
            return Optional.of(top.get(0).getId());

        } catch (ExecutionException e) {
            throw new RuntimeException(
                    "Firestore read failed groupId=" + groupId + " challengeId=" + challengeId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException(
                    "Firestore read interrupted groupId=" + groupId + " challengeId=" + challengeId, e);
        }
    }

    private List<String> readGroupMemberIds(String groupId) {
        try {
            DocumentReference group = firestore.collection("groups").document(groupId);
            Object participants = group.get().get().get("participants");
            if (participants instanceof List<?> references) {
                return references.stream()
                        .filter(DocumentReference.class::isInstance)
                        .map(DocumentReference.class::cast)
                        .map(DocumentReference::getId)
                        .distinct()
                        .toList();
            }
            return group.collection("members")
                    .get().get()
                    .getDocuments().stream()
                    .map(DocumentSnapshot::getId)
                    .toList();
        } catch (ExecutionException e) {
            throw new RuntimeException("Firestore read failed groupId=" + groupId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Firestore read interrupted groupId=" + groupId, e);
        }
    }

    private Optional<String> readDisplayName(String userId) {
        try {
            DocumentSnapshot doc = firestore
                    .collection("users")
                    .document(userId)
                    .get().get();

            if (!doc.exists()) {
                return Optional.empty();
            }
            String name = doc.getString("displayName");
            return StringUtils.hasText(name) ? Optional.of(name) : Optional.empty();

        } catch (ExecutionException e) {
            throw new RuntimeException("Firestore read failed userId=" + userId, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Firestore read interrupted userId=" + userId, e);
        }
    }
}
