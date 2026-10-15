package com.antiprocrastinacion.notificaciones.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RabbitMQConfigTest {

    private final RabbitMQConfig config = new RabbitMQConfig();

    // ── Queues ──────────────────────────────────────────────────────────────

    @Test
    void rankingChangedQueue_isDurableAndNamedCorrectly() {
        Queue queue = config.rankingChangedQueue();
        assertThat(queue.getName()).isEqualTo("ranking_changed");
        assertThat(queue.isDurable()).isTrue();
    }

    @Test
    void challengeEndedQueue_isDurableAndNamedCorrectly() {
        Queue queue = config.challengeEndedQueue();
        assertThat(queue.getName()).isEqualTo("challenge_ended");
        assertThat(queue.isDurable()).isTrue();
    }

    @Test
    void streakBrokenQueue_isDurableAndNamedCorrectly() {
        Queue queue = config.streakBrokenQueue();
        assertThat(queue.getName()).isEqualTo("streak_broken");
        assertThat(queue.isDurable()).isTrue();
    }

    @Test
    void newEventQueues_areDurableAndNamedCorrectly() {
        assertThat(config.challengeStartedQueue().getName()).isEqualTo("challenge_started");
        assertThat(config.memberJoinedQueue().getName()).isEqualTo("member_joined");
        assertThat(config.streakMilestoneQueue().getName()).isEqualTo("streak_milestone");
        assertThat(config.streakAtRiskQueue().getName()).isEqualTo("streak_at_risk");
        assertThat(config.challengeStartedQueue().isDurable()).isTrue();
        assertThat(config.memberJoinedQueue().isDurable()).isTrue();
        assertThat(config.streakMilestoneQueue().isDurable()).isTrue();
        assertThat(config.streakAtRiskQueue().isDurable()).isTrue();
    }

    @Test
    void everyEventQueueDeadLettersToItsOwnDlq() {
        for (String name : RabbitMQConfig.EVENT_QUEUES) {
            Queue queue = RabbitMQConfig.withDeadLetter(name);
            assertThat(queue.getArguments())
                    .containsEntry("x-dead-letter-exchange", "")
                    .containsEntry("x-dead-letter-routing-key", name + ".dlq");
        }
        assertThat(config.streakBrokenQueue().getArguments())
                .containsEntry("x-dead-letter-routing-key", "streak_broken.dlq");
    }

    @Test
    void declaresOneDurableDlqPerEventQueue() {
        assertThat(config.deadLetterQueues().getDeclarablesByType(Queue.class))
                .extracting(Queue::getName)
                .containsExactlyInAnyOrderElementsOf(
                        RabbitMQConfig.EVENT_QUEUES.stream().map(n -> n + ".dlq").toList());
    }

    @Test
    void rabbitListenerContainerFactory_doesNotRequeueUnexpectedFailures() {
        Object requeue = ReflectionTestUtils.getField(buildFactory(), "defaultRequeueRejected");
        assertThat(requeue).isEqualTo(Boolean.FALSE);
    }

    // ── Converter ───────────────────────────────────────────────────────────

    @Test
    void messageConverter_isJackson2JsonMessageConverter() {
        assertThat(config.messageConverter()).isInstanceOf(Jackson2JsonMessageConverter.class);
    }

    // ── Listener container factory ──────────────────────────────────────────

    @Test
    void rabbitListenerContainerFactory_hasManualAcknowledgeMode() {
        SimpleRabbitListenerContainerFactory factory = buildFactory();

        AcknowledgeMode mode = (AcknowledgeMode)
                ReflectionTestUtils.getField(factory, "acknowledgeMode");

        assertThat(mode).isEqualTo(AcknowledgeMode.MANUAL);
    }

    @Test
    void rabbitListenerContainerFactory_deliversJsonBodyAsString() {
        SimpleRabbitListenerContainerFactory factory = buildFactory();

        MessageConverter converter = (MessageConverter)
                ReflectionTestUtils.getField(factory, "messageConverter");
        MessageProperties props = new MessageProperties();
        props.setContentType("application/json");
        Message message = new Message("{\"eventType\":\"streak_broken\"}".getBytes(StandardCharsets.UTF_8), props);

        assertThat(converter.fromMessage(message)).isEqualTo("{\"eventType\":\"streak_broken\"}");
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    private SimpleRabbitListenerContainerFactory buildFactory() {
        return config.rabbitListenerContainerFactory(
                mock(ConnectionFactory.class));
    }
}
