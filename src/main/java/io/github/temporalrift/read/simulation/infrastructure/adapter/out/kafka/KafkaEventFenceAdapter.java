package io.github.temporalrift.read.simulation.infrastructure.adapter.out.kafka;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import jakarta.annotation.PreDestroy;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.OffsetSpec;
import org.apache.kafka.clients.admin.TopicDescription;
import org.apache.kafka.common.KafkaFuture;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.errors.UnknownTopicOrPartitionException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

import io.github.temporalrift.read.simulation.domain.port.out.EventFence;

/**
 * The source fence of a real simulation lane: the broker's end offset of every partition of the source topics when
 * the open context opened. A record below that offset was already in the log before the context opened, so it belongs
 * to an earlier context or to none, even if no consumer group had reached it yet.
 */
@Component
@Profile("!in-memory")
@ConditionalOnProperty(name = "game.simulation.enabled", havingValue = "true")
class KafkaEventFenceAdapter implements EventFence {

    private static final String ACTOR_ROUND_PLANS = "game.actor-round-plans";
    private static final List<String> TOPICS = List.of("game.events", "timeline.events", ACTOR_ROUND_PLANS);
    private static final Duration BROKER_TIMEOUT = Duration.ofSeconds(10);
    private static final String UPSERT_FENCE = """
            INSERT INTO simulation_event_fence (topic, partition_number, next_offset)
            VALUES (:topic, :partition, :nextOffset)
            ON CONFLICT (topic, partition_number) DO UPDATE
            SET next_offset = GREATEST(simulation_event_fence.next_offset, EXCLUDED.next_offset)
            """;

    private final JdbcClient jdbc;
    private final Supplier<Admin> adminFactory;
    private final AtomicReference<FenceSnapshot> fence = new AtomicReference<>();

    private record FenceSnapshot(Map<TopicPartition, Long> offsets, boolean actorReceiptFenced) {}

    private Admin admin;

    @Autowired
    KafkaEventFenceAdapter(JdbcClient jdbc, KafkaAdmin kafkaAdmin) {
        this(jdbc, () -> Admin.create(kafkaAdmin.getConfigurationProperties()));
    }

    KafkaEventFenceAdapter(JdbcClient jdbc, Supplier<Admin> adminFactory) {
        this.jdbc = jdbc;
        this.adminFactory = adminFactory;
    }

    @Override
    public boolean isFenced(String topic, int partition, long offset) {
        var current = fence.get();
        if (current == null) {
            fence.compareAndSet(null, load());
            current = fence.get();
        }
        // A context opened by a reader without this source has no trustworthy opening offset for it.
        if (ACTOR_ROUND_PLANS.equals(topic) && !current.actorReceiptFenced()) {
            return true;
        }
        var nextOffset = current.offsets().get(new TopicPartition(topic, partition));
        return nextOffset != null && offset < nextOffset;
    }

    @Override
    public void capture() {
        try {
            var client = client();
            var descriptions = client.describeTopics(TOPICS).topicNameValues();
            Map<TopicPartition, OffsetSpec> request = new HashMap<>();
            for (var topic : TOPICS) {
                var description = described(descriptions.get(topic));
                if (description != null) {
                    description
                            .partitions()
                            .forEach(partition ->
                                    request.put(new TopicPartition(topic, partition.partition()), OffsetSpec.latest()));
                }
            }
            if (!request.isEmpty()) {
                client.listOffsets(request)
                        .all()
                        .get(BROKER_TIMEOUT.toSeconds(), TimeUnit.SECONDS)
                        .forEach((partition, info) -> jdbc.sql(UPSERT_FENCE)
                                .param("topic", partition.topic())
                                .param("partition", partition.partition())
                                .param("nextOffset", info.offset())
                                .update());
            }
            fence.set(null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while recording the event fence", e);
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException("Could not record the event fence", e);
        }
    }

    /** A topic nothing was ever published to does not exist yet, and holds no record to fence. */
    private static TopicDescription described(KafkaFuture<TopicDescription> description)
            throws InterruptedException, ExecutionException, TimeoutException {
        try {
            return description.get(BROKER_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof UnknownTopicOrPartitionException) {
                return null;
            }
            throw e;
        }
    }

    private FenceSnapshot load() {
        var loaded = new HashMap<TopicPartition, Long>();
        jdbc.sql("SELECT topic, partition_number, next_offset FROM simulation_event_fence")
                .query((rs, row) -> Map.entry(
                        new TopicPartition(rs.getString("topic"), rs.getInt("partition_number")),
                        rs.getLong("next_offset")))
                .list()
                .forEach(entry -> loaded.put(entry.getKey(), entry.getValue()));
        var actorReceiptFenced = jdbc.sql("SELECT actor_receipt_fence_captured FROM simulation_execution WHERE id = 1")
                .query(Boolean.class)
                .optional()
                .orElse(false);
        return new FenceSnapshot(Map.copyOf(loaded), actorReceiptFenced);
    }

    // The broker connection is opened on first use and shared, so each open does not reconnect.
    private synchronized Admin client() {
        if (admin == null) {
            admin = adminFactory.get();
        }
        return admin;
    }

    @PreDestroy
    synchronized void close() {
        if (admin != null) {
            admin.close(BROKER_TIMEOUT);
            admin = null;
        }
    }
}
