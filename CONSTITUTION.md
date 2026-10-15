# CONSTITUTION.md — Módulo de Notificaciones

Referencia obligatoria de este repositorio.
Ante conflicto entre este documento y el código, **gana este documento**: el código se corrige.

---

## 1. Alcance

### Qué hace este servicio

Consumir eventos de dominio desde RabbitMQ y enviar notificaciones push a
dispositivos Android vía Firebase Cloud Messaging (FCM).

Es el único servicio de este repositorio. Vive en su propio repo, se despliega
de forma independiente y no comparte código con ningún otro servicio.

### Qué NO hace este servicio

- No expone endpoints HTTP de ningún tipo
- No escribe en Firestore
- No publica eventos en RabbitMQ
- No calcula rankings ni gestiona rachas
- No reintenta envíos ante token inválido o ausente

### Fuera del alcance de este repo

La API REST, la app Android, el panel admin y el Módulo de Eventos son
responsabilidad de otros repositorios. No dependemos de su código, solo del
contrato de mensajes de la Sección 4.

---

## 2. Ubicación en la arquitectura

```
Firestore → [Módulo de Eventos] → RabbitMQ → [ESTE SERVICIO] → FCM → celular
```

- El **Módulo de Eventos** (otro repositorio, otro compañero) escucha Firestore
  y publica eventos en RabbitMQ.
- **Este servicio** consume esas colas, resuelve los destinatarios leyendo
  Firestore, y envía el push por FCM.
- Cada mensaje se confirma (ACK) solo tras procesamiento exitoso end-to-end.

La comunicación con el Módulo de Eventos es **exclusivamente a través de
RabbitMQ**. No hay llamadas HTTP, RPC ni dependencias de código entre los dos
repositorios.

---

## 3. Stack y dependencias

Cerrado, no negociable:

| Pieza | Elección |
|---|---|
| Lenguaje / runtime | Java 17 |
| Framework | Spring Boot (Maven) |
| Mensajería | RabbitMQ |
| Push notifications | Firebase Admin SDK para Java — `FirebaseMessaging` |
| Lectura de datos | Firebase Admin SDK para Java — Firestore (solo lectura) |
| Hosting | Railway — un `Dockerfile`, sin `docker-compose` |
| Boilerplate | Lombok |
| Tipo de servicio | Headless: sin endpoints HTTP, sin servidor web embebido |

---

## 4. Contrato de mensajes

Acordado con el Módulo de Eventos. Es **idéntico en ambos repos**.
Si cambia, se cambia **en los dos a la vez**, coordinado entre las dos personas.
**Nunca modificar unilateralmente.**

Reglas generales:
- Serialización JSON, nombres de campo en camelCase
- Sin campos extra fuera de los listados
- Fechas siempre ISO-8601 en UTC
- Este servicio solo **consume** de estas colas, **nunca publica** en ellas

Siete colas, todas **durables**, mensajes **persistentes**.

Cada cola tiene su **cola de fallidos** `<nombre>.dlq` (por ejemplo `streak_broken.dlq`):
la cola principal se declara con `x-dead-letter-exchange: ""` y
`x-dead-letter-routing-key: <nombre>.dlq`, así que todo mensaje que el consumidor
rechaza (NACK sin requeue) RabbitMQ lo mueve solo a su `.dlq` en vez de borrarlo.
**Ambos servicios deben declarar las colas con exactamente esos argumentos**; si
difieren, RabbitMQ rechaza la declaración (`PRECONDITION_FAILED`).
El nombre de la cola es igual al `eventType`.

### `ranking_changed`

```json
{
  "eventType": "ranking_changed",
  "groupId": "string",
  "previousRanking": [{ "userId": "string", "rank": 1 }],
  "newRanking":      [{ "userId": "string", "rank": 1 }],
  "timestamp": "ISO-8601"
}
```

### `challenge_ended`

```json
{
  "eventType": "challenge_ended",
  "groupId": "string",
  "challengeId": "string",
  "timestamp": "ISO-8601"
}
```

### `streak_broken`

```json
{
  "eventType": "streak_broken",
  "userId": "string",
  "groupId": "string",
  "timestamp": "ISO-8601"
}
```

### `challenge_started`

Se publica cuando un desafío pasa a `status: "active"` (creado ya activo, o
cambiado a activo). Destinatarios: todos los miembros del grupo.

```json
{
  "eventType": "challenge_started",
  "groupId": "string",
  "challengeId": "string",
  "timestamp": "ISO-8601"
}
```

### `member_joined`

Se publica cuando aparece un documento nuevo en `/groups/{groupId}/members`
(no en la carga inicial). Destinatarios: los demás miembros del grupo.

```json
{
  "eventType": "member_joined",
  "groupId": "string",
  "userId": "string",
  "timestamp": "ISO-8601"
}
```

### `streak_milestone`

Se publica cuando `streakDays` de un usuario alcanza 7, 30, 100 o 365 (si un
cambio cruza varios, solo el mayor). Destinatario: el propio usuario.

```json
{
  "eventType": "streak_milestone",
  "userId": "string",
  "streakDays": 7,
  "timestamp": "ISO-8601"
}
```

### `streak_at_risk`

No nace de un cambio en Firestore sino de un chequeo periódico: desde la hora
configurada (`STREAK_AT_RISK_HOUR`, por defecto 20 en
`America/Argentina/Buenos_Aires`), todo usuario con `streakDays > 0` cuyo
`lastUsageAt` no sea de hoy. Máximo una vez por usuario por día.
**Desactivado por defecto** (`STREAK_AT_RISK_ENABLED=true` para activarlo).
Destinatario: el propio usuario.

```json
{
  "eventType": "streak_at_risk",
  "userId": "string",
  "streakDays": 5,
  "timestamp": "ISO-8601"
}
```

---

## 5. Modelo de datos en Firestore

Este servicio **nunca escribe** en Firestore. Solo lee los siguientes campos:

```
/users/{userId}
  fcmToken        → token del dispositivo para enviar el push
  displayName     → para logging legible

/groups/{groupId}/challenges/{challengeId}
  winner          → userId del ganador del desafío
```

---

## 6. Notificaciones que envía

| Evento consumido | Destinatario | Título | Cuerpo |
|---|---|---|---|
| `ranking_changed` | usuarios que bajaron de posición | `"Ranking del grupo"` | `"Te pasaron en el ranking 📉"` |
| `challenge_ended` | el `winner` del desafío | `"¡Desafío finalizado!"` | `"¡Ganaste el desafío! 🏆"` |
| `streak_broken` | el `userId` del evento | `"¡Tu racha se interrumpió!"` | `"Perdiste tu racha 😔"` |
| `challenge_started` | todos los miembros del grupo | `"¡Nuevo desafío!"` | `"Empezó un desafío en tu grupo. ¡A dar lo mejor! 💪"` |
| `member_joined` | los demás miembros del grupo | `"Nuevo miembro en tu grupo"` | `"{displayName} se unió a tu grupo 👋"` |
| `streak_milestone` | el `userId` del evento | `"¡Nuevo récord de racha!"` | `"¡Llevas {streakDays} días de racha! Sigue así 🔥"` |
| `streak_at_risk` | el `userId` del evento | `"¡Tu racha está en riesgo!"` | `"Te quedan pocas horas para mantener tu racha de {streakDays} días ⏳"` |

Para `ranking_changed`: se comparan `previousRanking` y `newRanking` para
identificar qué usuarios bajaron de posición (su `rank` aumentó); solo ellos
reciben la notificación.

---

## 7. Reglas de procesamiento y manejo de errores

**ACK manual siempre.** El mensaje se confirma (`ack`) solo tras completar el
procesamiento.

| Situación | Acción |
|---|---|
| Procesamiento exitoso (push enviado) | ACK |
| Token ausente o vacío en Firestore | Log WARN + ACK (no reintentar) |
| Token rechazado por FCM | Log WARN + ACK (no reintentar) |
| Falla de Firestore al resolver destinatario | Hasta 3 intentos con espera creciente (500 ms, 1 s); si sigue fallando, NACK sin requeue → `.dlq` |
| Payload malformado o campos faltantes | Log ERROR + NACK sin requeue → `.dlq` |
| Excepción no prevista en el consumidor | El contenedor rechaza sin reencolar → `.dlq` |
| `streak_at_risk` de un día anterior | Log INFO `result=DISCARDED_EXPIRED` + ACK (ya no tiene sentido) |

Reglas adicionales:
- **Horario de silencio** (por defecto de 23 a 8, hora de Argentina): los consumidores se
  detienen y los mensajes esperan en la cola; se procesan al terminar el horario. Configurable con
  `QUIET_HOURS_ENABLED`, `QUIET_HOURS_START`, `QUIET_HOURS_END` y `QUIET_HOURS_ZONE`.
- Los mensajes de una `.dlq` se pueden reprocesar devolviéndolos a su cola original
  (el panel de pruebas de `broker-dev` tiene un botón para eso).
- Un token inválido **no es motivo de NACK**: reintentarlo no lo va a arreglar.
- Las excepciones de FCM **nunca se propagan** fuera del consumidor.
- Nunca exponer stack traces ni credenciales en logs.
- Todo valor sensible viene de variables de entorno, nunca hardcodeado.

---

## 8. Logging

Formato consistente en todos los consumidores. Incluir siempre `userId` y
`groupId` cuando estén disponibles.

```
[INFO] FCM userId=uid123 groupId=grp1 event=streak_broken result=SENT
[WARN] FCM userId=uid456 groupId=grp1 event=ranking_changed result=SKIPPED_NO_TOKEN
[WARN] FCM userId=uid789 groupId=grp1 event=challenge_ended result=SKIPPED_INVALID_TOKEN
```

Valores posibles de `result`: `SENT`, `SKIPPED_NO_TOKEN`, `SKIPPED_INVALID_TOKEN`.

---

## 9. Convenciones de código

**Paquete raíz:** `com.antiprocrastinacion.notificaciones`

**Estructura:**

```
com.antiprocrastinacion.notificaciones
├── NotificacionesApplication.java       ← única clase en el paquete raíz
├── config/
│   ├── FirebaseConfig.java
│   └── RabbitMQConfig.java
├── consumer/
│   ├── RankingChangedConsumer.java
│   ├── ChallengeEndedConsumer.java
│   └── StreakBrokenConsumer.java
├── event/model/
│   ├── RankingChangedEvent.java
│   ├── ChallengeEndedEvent.java
│   └── StreakBrokenEvent.java
├── repository/
│   └── FirestoreUserRepository.java
└── service/
    └── FcmNotificationService.java
```

**Nombrado:**
- `camelCase` → métodos y variables
- `PascalCase` → clases
- `UPPER_SNAKE_CASE` → constantes

**Otras reglas:**
- Lombok para POJOs (`@Data`, `@Builder`, `@NoArgsConstructor`, etc.)
- Un consumidor por cola, un POJO de evento por cola
- Sin lógica de negocio en los consumidores: delegar a `FcmNotificationService`
- Sin clases sueltas en el paquete raíz salvo `NotificacionesApplication`

---

## 10. Variables de entorno

```
FIREBASE_PROJECT_ID
FIREBASE_SERVICE_ACCOUNT_JSON   # base64 del JSON de service account
RABBITMQ_HOST
RABBITMQ_PORT
RABBITMQ_USER
RABBITMQ_PASS
```

Ningún valor se hardcodea en el código ni se versiona en el repositorio.

---

## 11. Decisiones cerradas

No proponer ni discutir alternativas a lo siguiente:

- **RabbitMQ** como cola de mensajes. No Redis, no Kafka.
- **Java**, no Node.js: el SDK oficial de Firebase para Java cubre FCM y Firestore.
- **Servicio separado** en su propio repo, no un módulo dentro de otro proyecto.
- **Headless**: sin endpoints HTTP de ningún tipo.
- **Solo lectura de Firestore**: este servicio nunca escribe.
