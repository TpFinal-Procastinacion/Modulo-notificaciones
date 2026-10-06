package com.antiprocrastinacion.notificaciones.event.model;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class MemberJoinedEvent {
    private String eventType;
    private String groupId;
    private String userId;
    private String timestamp;
}
