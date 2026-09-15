# Módulo de Notificaciones

Servicio headless Spring Boot que consume eventos de dominio desde RabbitMQ
y envía notificaciones push a dispositivos Android vía Firebase Cloud Messaging.

No expone endpoints HTTP. Se mantiene vivo mientras escucha las tres colas.

---

## Requisitos previos

- Docker (recomendado) **o** Java 17 + Maven 3.9
- Instancia de RabbitMQ accesible (local con Docker o servicio en la nube)
- Proyecto Firebase con Firestore habilitado y una Service Account con los
  roles **Firebase Admin SDK Administrator Service Agent** y **Cloud Datastore User**

---

## Variables de entorno

| Variable | Descripción |
|---|---|
| `FIREBASE_PROJECT_ID` | ID del proyecto Firebase (p. ej. `mi-app-12345`) |
| `FIREBASE_SERVICE_ACCOUNT_JSON` | JSON de la service account codificado en **base64** (sin saltos de línea) |
| `RABBITMQ_HOST` | Host del broker RabbitMQ |
| `RABBITMQ_PORT` | Puerto AMQP (por defecto `5672`) |
| `RABBITMQ_USER` | Usuario de RabbitMQ |
| `RABBITMQ_PASS` | Contraseña de RabbitMQ |

Si alguna variable está ausente, el servicio falla al arrancar con un mensaje
que indica exactamente qué variable falta.

### Cómo obtener `FIREBASE_SERVICE_ACCOUNT_JSON`

1. En la consola de Firebase → Configuración del proyecto → Cuentas de servicio
   → Generar nueva clave privada → descarga el archivo JSON.
2. Codificarlo en base64 sin saltos de línea:

```bash
# Linux
base64 -w 0 service-account.json

# macOS
base64 service-account.json | tr -d '\n'
```

3. El resultado es el valor de `FIREBASE_SERVICE_ACCOUNT_JSON`.

---

## Arranque local

### Con Docker (recomendado)

```bash
cp .env.example .env
# editar .env con los valores reales

docker build -t notificaciones .
docker run --rm --env-file .env notificaciones
```

### Con Maven

```bash
export FIREBASE_PROJECT_ID=mi-proyecto
export FIREBASE_SERVICE_ACCOUNT_JSON=<base64>
export RABBITMQ_HOST=localhost
export RABBITMQ_PORT=5672
export RABBITMQ_USER=guest
export RABBITMQ_PASS=guest

mvn spring-boot:run
```

### RabbitMQ local con Docker

Si no tenés una instancia de RabbitMQ disponible:

```bash
docker run -d --name rabbitmq \
  -p 5672:5672 -p 15672:15672 \
  rabbitmq:3-management
```

Panel de administración en `http://localhost:15672` (usuario `guest` / `guest`).

---

## Eventos que consume

El servicio escucha tres colas durables. Las colas deben existir en el broker
antes de arrancar (el servicio las declara como durables al iniciar).

| Cola | Evento | Destinatario | Notificación enviada |
|---|---|---|---|
| `ranking_changed` | Cambio de posiciones en el ranking del grupo | Usuarios cuyo `rank` aumentó (bajaron de posición) | **Título:** `Ranking del grupo` · **Cuerpo:** `Te pasaron en el ranking 📉` |
| `challenge_ended` | Finalización de un desafío grupal | El `winner` registrado en Firestore para ese desafío | **Título:** `¡Desafío finalizado!` · **Cuerpo:** `¡Ganaste el desafío! 🏆` |
| `streak_broken` | Interrupción de racha de un usuario | El `userId` del evento | **Título:** `¡Tu racha se interrumpió!` · **Cuerpo:** `Perdiste tu racha 😔` |

### Esquema de mensajes

**`ranking_changed`**
```json
{
  "eventType": "ranking_changed",
  "groupId": "string",
  "previousRanking": [{ "userId": "string", "rank": 1 }],
  "newRanking":      [{ "userId": "string", "rank": 1 }],
  "timestamp": "ISO-8601"
}
```

**`challenge_ended`**
```json
{
  "eventType": "challenge_ended",
  "groupId": "string",
  "challengeId": "string",
  "timestamp": "ISO-8601"
}
```

**`streak_broken`**
```json
{
  "eventType": "streak_broken",
  "userId": "string",
  "groupId": "string",
  "timestamp": "ISO-8601"
}
```

---

## Comportamiento ante errores

| Situación | Acción |
|---|---|
| Token FCM ausente en Firestore | Log WARN · ACK (no reintenta) |
| Token rechazado por FCM | Log WARN · ACK (no reintenta) |
| Firestore inaccesible | Log ERROR · NACK sin requeue |
| Payload malformado o campo faltante | Log ERROR · NACK sin requeue |

Los mensajes con NACK van a la Dead Letter Queue si el broker la tiene configurada.

---

## Deploy en Railway

1. Conectar el repositorio en Railway.
2. Railway detecta el `Dockerfile` automáticamente.
3. Configurar las seis variables de entorno en el panel de Railway
   (Settings → Variables).
4. Deploy.

No se necesita `docker-compose` ni configuración adicional.

---

## Logs

Formato canónico por notificación procesada:

```
INFO  FCM userId=uid123 groupId=grp1 event=ranking_changed result=SENT
WARN  FCM userId=uid456 groupId=grp1 event=streak_broken   result=SKIPPED_NO_TOKEN
WARN  FCM userId=uid789 groupId=grp1 event=challenge_ended result=SKIPPED_INVALID_TOKEN
```
