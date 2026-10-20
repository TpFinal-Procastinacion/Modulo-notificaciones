package com.antiprocrastinacion.notificaciones.repository;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@SuppressWarnings("unchecked")
class FirestoreReadRepositoryTest {

    @Mock private Firestore firestore;

    // ── getFcmToken mocks ────────────────────────────────────────────────────
    @Mock private CollectionReference usersCollection;
    @Mock private DocumentReference   userDoc;
    @Mock private ApiFuture<DocumentSnapshot> userFuture;
    @Mock private DocumentSnapshot    userSnapshot;

    // ── getChallengeWinner mocks ─────────────────────────────────────────────
    @Mock private CollectionReference groupsCollection;
    @Mock private DocumentReference   groupDoc;
    @Mock private CollectionReference challengesCollection;
    @Mock private DocumentReference   challengeDoc;
    @Mock private ApiFuture<DocumentSnapshot> challengeFuture;
    @Mock private DocumentSnapshot    challengeSnapshot;

    private FirestoreReadRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        repository = new FirestoreReadRepository(firestore);

        // getFcmToken chain
        when(firestore.collection("users")).thenReturn(usersCollection);
        when(usersCollection.document(anyString())).thenReturn(userDoc);
        when(userDoc.get()).thenReturn(userFuture);
        when(userFuture.get()).thenReturn(userSnapshot);

        // getChallengeWinner chain
        when(firestore.collection("groups")).thenReturn(groupsCollection);
        when(groupsCollection.document(anyString())).thenReturn(groupDoc);
        when(groupDoc.collection("challenges")).thenReturn(challengesCollection);
        when(challengesCollection.document(anyString())).thenReturn(challengeDoc);
        when(challengeDoc.get()).thenReturn(challengeFuture);
        when(challengeFuture.get()).thenReturn(challengeSnapshot);
    }

    // ── getFcmToken — los tres casos de ausencia ─────────────────────────────

    @Test
    void getFcmToken_returnsEmpty_whenDocumentDoesNotExist() {
        when(userSnapshot.exists()).thenReturn(false);

        Optional<String> result = repository.getFcmToken("uid1");

        assertThat(result).isEmpty();
    }

    @Test
    void getFcmToken_returnsEmpty_whenFieldDoesNotExistInDocument() {
        when(userSnapshot.exists()).thenReturn(true);
        when(userSnapshot.getString("fcmToken")).thenReturn(null);
        when(userSnapshot.contains("fcmToken")).thenReturn(false);

        Optional<String> result = repository.getFcmToken("uid1");

        assertThat(result).isEmpty();
    }

    @Test
    void getFcmToken_returnsEmpty_whenFieldIsBlank() {
        when(userSnapshot.exists()).thenReturn(true);
        when(userSnapshot.getString("fcmToken")).thenReturn("   ");
        when(userSnapshot.contains("fcmToken")).thenReturn(true);

        Optional<String> result = repository.getFcmToken("uid1");

        assertThat(result).isEmpty();
    }

    // ── getFcmToken — caso exitoso ───────────────────────────────────────────

    @Test
    void getFcmToken_returnsToken_whenValueExists() {
        when(userSnapshot.exists()).thenReturn(true);
        when(userSnapshot.getString("fcmToken")).thenReturn("token-real");

        Optional<String> result = repository.getFcmToken("uid1");

        assertThat(result).contains("token-real");
        // verifica que no se invocó ningún método de escritura sobre Firestore
        verify(firestore, never()).batch();
    }

    // ── getFcmToken — falla de infraestructura ───────────────────────────────

    @Test
    void getFcmToken_propagatesRuntimeException_whenFirestoreThrowsExecutionException()
            throws Exception {
        when(userFuture.get()).thenThrow(new ExecutionException("connection failed", new RuntimeException()));

        assertThatThrownBy(() -> repository.getFcmToken("uid1"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("uid1");
    }

    @Test
    void getFcmToken_propagatesRuntimeException_andSetsInterruptFlag_whenInterrupted()
            throws Exception {
        when(userFuture.get()).thenThrow(new InterruptedException("interrupted"));

        try {
            assertThatThrownBy(() -> repository.getFcmToken("uid1"))
                    .isInstanceOf(RuntimeException.class)
                    .hasMessageContaining("uid1");
        } finally {
            Thread.interrupted(); // limpia el flag para no contaminar otros tests
        }
    }

    // ── getChallengeWinner — los tres casos de ausencia ──────────────────────

    @Test
    void getChallengeWinner_returnsEmpty_whenDocumentDoesNotExist() {
        when(challengeSnapshot.exists()).thenReturn(false);

        Optional<String> result = repository.getChallengeWinner("grp1", "ch1");

        assertThat(result).isEmpty();
    }

    @Test
    void getChallengeWinner_returnsEmpty_whenNoWinnerFieldAndNoRank1Member() throws Exception {
        when(challengeSnapshot.exists()).thenReturn(true);
        when(challengeSnapshot.getString("winner")).thenReturn(null);
        mockTopMember(null);

        Optional<String> result = repository.getChallengeWinner("grp1", "ch1");

        assertThat(result).isEmpty();
    }

    @Test
    void getChallengeWinner_fallsBackToRank1Member_whenWinnerFieldAbsent() throws Exception {
        when(challengeSnapshot.exists()).thenReturn(true);
        when(challengeSnapshot.getString("winner")).thenReturn(null);
        mockTopMember("uid-rank1");

        Optional<String> result = repository.getChallengeWinner("grp1", "ch1");

        assertThat(result).contains("uid-rank1");
    }

    @Test
    void getChallengeWinner_fallsBackToRank1Member_whenWinnerFieldBlank() throws Exception {
        when(challengeSnapshot.exists()).thenReturn(true);
        when(challengeSnapshot.getString("winner")).thenReturn("  ");
        mockTopMember("uid-rank1");

        Optional<String> result = repository.getChallengeWinner("grp1", "ch1");

        assertThat(result).contains("uid-rank1");
    }

    private void mockTopMember(String memberId) throws Exception {
        CollectionReference members = org.mockito.Mockito.mock(CollectionReference.class);
        Query query = org.mockito.Mockito.mock(Query.class);
        ApiFuture<QuerySnapshot> future = org.mockito.Mockito.mock(ApiFuture.class);
        QuerySnapshot snapshot = org.mockito.Mockito.mock(QuerySnapshot.class);
        when(groupDoc.collection("members")).thenReturn(members);
        when(members.whereEqualTo("rank", 1)).thenReturn(query);
        when(query.limit(1)).thenReturn(query);
        when(query.get()).thenReturn(future);
        when(future.get()).thenReturn(snapshot);
        if (memberId == null) {
            when(snapshot.getDocuments()).thenReturn(java.util.List.of());
        } else {
            QueryDocumentSnapshot member = org.mockito.Mockito.mock(QueryDocumentSnapshot.class);
            when(member.getId()).thenReturn(memberId);
            when(snapshot.getDocuments()).thenReturn(java.util.List.of(member));
        }
    }

    // ── getChallengeWinner — caso exitoso ────────────────────────────────────

    @Test
    void getChallengeWinner_returnsWinnerId_whenValueExists() {
        when(challengeSnapshot.exists()).thenReturn(true);
        when(challengeSnapshot.getString("winner")).thenReturn("uid-winner");

        Optional<String> result = repository.getChallengeWinner("grp1", "ch1");

        assertThat(result).contains("uid-winner");
        verify(firestore, never()).batch();
    }

    // ── getChallengeWinner — falla de infraestructura ────────────────────────

    @Test
    void getChallengeWinner_propagatesRuntimeException_whenFirestoreThrowsExecutionException()
            throws Exception {
        when(challengeFuture.get())
                .thenThrow(new ExecutionException("connection failed", new RuntimeException()));

        assertThatThrownBy(() -> repository.getChallengeWinner("grp1", "ch1"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("grp1")
                .hasMessageContaining("ch1");
    }
}
