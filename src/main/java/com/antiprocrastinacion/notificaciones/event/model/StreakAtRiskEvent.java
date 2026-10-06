package com.antiprocrastinacion.notificaciones.event.model;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class StreakAtRiskEvent {
    private String eventType;
    private String userId;
    private Integer streakDays;
    private String timestamp;
}
