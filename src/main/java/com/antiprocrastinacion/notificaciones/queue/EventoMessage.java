package com.antiprocrastinacion.notificaciones.queue;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/** Payload JSON que viaja por la cola eventos.notificaciones. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class EventoMessage {
    private String eventId;
    private String eventType;
    private String groupId;
    private String userId;
    private Map<String, Object> data;
    private String timestamp;
}
