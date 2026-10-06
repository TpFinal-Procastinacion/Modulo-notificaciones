package com.antiprocrastinacion.notificaciones.repository;

import com.google.api.core.ApiFuture;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QueryDocumentSnapshot;
import com.google.cloud.firestore.QuerySnapshot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SuppressWarnings("unchecked")
class FirestoreReadRepositoryGroupTest {

    private final Firestore firestore = mock(Firestore.class);
    private final FirestoreReadRepository repository = new FirestoreReadRepository(firestore);

    @Test
    void getGroupMemberIds_returnsMemberDocumentIds() throws Exception {
        ApiFuture<QuerySnapshot> future = membersFuture();
        QuerySnapshot snapshot = mock(QuerySnapshot.class);
        QueryDocumentSnapshot a = mock(QueryDocumentSnapshot.class);
        QueryDocumentSnapshot b = mock(QueryDocumentSnapshot.class);
        when(a.getId()).thenReturn("u1");
        when(b.getId()).thenReturn("u2");
        when(snapshot.getDocuments()).thenReturn(List.of(a, b));
        when(future.get()).thenReturn(snapshot);

        assertThat(repository.getGroupMemberIds("g1")).containsExactly("u1", "u2");
    }

    @Test
    void getGroupMemberIds_wrapsFirestoreFailure() throws Exception {
        when(membersFuture().get()).thenThrow(new ExecutionException(new RuntimeException("down")));

        assertThatThrownBy(() -> repository.getGroupMemberIds("g1")).isInstanceOf(RuntimeException.class);
    }

    @Test
    void getDisplayName_returnsNameOrEmpty() throws Exception {
        DocumentSnapshot doc = userDoc("u1");
        when(doc.exists()).thenReturn(true);
        when(doc.getString("displayName")).thenReturn("Ana");
        assertThat(repository.getDisplayName("u1")).contains("Ana");

        when(doc.getString("displayName")).thenReturn("  ");
        assertThat(repository.getDisplayName("u1")).isEmpty();

        when(doc.exists()).thenReturn(false);
        assertThat(repository.getDisplayName("u1")).isEmpty();
    }

    private ApiFuture<QuerySnapshot> membersFuture() {
        CollectionReference groups = mock(CollectionReference.class);
        DocumentReference group = mock(DocumentReference.class);
        CollectionReference members = mock(CollectionReference.class);
        ApiFuture<QuerySnapshot> future = mock(ApiFuture.class);
        when(firestore.collection("groups")).thenReturn(groups);
        when(groups.document("g1")).thenReturn(group);
        when(group.collection("members")).thenReturn(members);
        when(members.get()).thenReturn(future);
        return future;
    }

    private DocumentSnapshot userDoc(String userId) throws Exception {
        CollectionReference users = mock(CollectionReference.class);
        DocumentReference user = mock(DocumentReference.class);
        ApiFuture<DocumentSnapshot> future = mock(ApiFuture.class);
        DocumentSnapshot doc = mock(DocumentSnapshot.class);
        when(firestore.collection("users")).thenReturn(users);
        when(users.document(userId)).thenReturn(user);
        when(user.get()).thenReturn(future);
        when(future.get()).thenReturn(doc);
        return doc;
    }
}
