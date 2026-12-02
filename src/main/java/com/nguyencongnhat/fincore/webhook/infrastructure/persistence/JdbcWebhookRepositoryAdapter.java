package com.nguyencongnhat.fincore.webhook.infrastructure.persistence;

import com.nguyencongnhat.fincore.webhook.application.*;
import com.nguyencongnhat.fincore.webhook.application.port.out.WebhookRepository;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
class JdbcWebhookRepositoryAdapter implements WebhookRepository {
    private final JdbcTemplate jdbc;

    JdbcWebhookRepositoryAdapter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public WebhookSubscriptionView createSubscription(
            UUID ownerId,
            String name,
            String endpoint,
            String hash,
            byte[] encrypted,
            byte[] iv,
            Set<String> eventTypes,
            Instant now) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                """
                insert into fincore.webhook_subscriptions
                    (id, owner_id, name, endpoint_url, secret_hash, encrypted_secret, secret_iv,
                     status, created_at, updated_at)
                values (?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?)
                """,
                id,
                ownerId,
                name,
                endpoint,
                hash,
                encrypted,
                iv,
                Timestamp.from(now),
                Timestamp.from(now));
        eventTypes.forEach(
                type ->
                        jdbc.update(
                                "insert into fincore.webhook_subscription_events (subscription_id, event_type) values (?, ?)",
                                id,
                                type));
        return subscription(id);
    }

    @Override
    public List<WebhookSubscriptionView> subscriptions(int limit) {
        return jdbc.query(
                "select * from fincore.webhook_subscriptions order by created_at desc limit ?",
                (rs, row) -> mapSubscription(rs),
                limit);
    }

    @Override
    public WebhookSubscriptionView changeStatus(UUID id, String status, Instant now) {
        int updated =
                jdbc.update(
                        "update fincore.webhook_subscriptions set status = ?, updated_at = ?, version = version + 1 where id = ? and status <> 'DISABLED'",
                        status,
                        Timestamp.from(now),
                        id);
        if (updated != 1) throw new WebhookNotFoundException();
        return subscription(id);
    }

    @Override
    public int routeEvent(UUID eventId, String eventType, String payload, Instant now) {
        return jdbc.update(
                """
                insert into fincore.webhook_deliveries
                    (id, subscription_id, event_id, event_type, payload, status, created_at)
                select gen_random_uuid(), subscription.id, ?, ?, cast(? as jsonb), 'PENDING', ?
                from fincore.webhook_subscriptions subscription
                join fincore.webhook_subscription_events event on event.subscription_id = subscription.id
                where subscription.status = 'ACTIVE' and event.event_type = ?
                on conflict (subscription_id, event_id) do nothing
                """,
                eventId,
                eventType,
                payload,
                Timestamp.from(now),
                eventType);
    }

    @Override
    @Transactional
    public List<WebhookDelivery> claimBatch(String workerId, int batchSize, int maxAttempts) {
        List<WebhookDelivery> claimed =
                jdbc.query(
                        """
                with claimable as (
                    select id from fincore.webhook_deliveries
                    where status in ('PENDING','RETRY_SCHEDULED') and attempt_count < ?
                      and coalesce(next_attempt_at, created_at) <= current_timestamp
                    order by coalesce(next_attempt_at, created_at), created_at, id
                    for update skip locked limit ?
                )
                update fincore.webhook_deliveries delivery
                set status = 'PROCESSING', attempt_count = attempt_count + 1,
                    processing_started_at = current_timestamp, locked_by = ?, next_attempt_at = null,
                    version = version + 1
                from claimable where delivery.id = claimable.id
                returning delivery.*
                """,
                        (rs, row) -> mapDelivery(rs),
                        maxAttempts,
                        batchSize,
                        workerId);
        for (WebhookDelivery d : claimed)
            jdbc.update(
                    """
                insert into fincore.webhook_delivery_attempts
                    (id, delivery_id, attempt_number, worker_id, result, started_at)
                values (?, ?, ?, ?, 'STARTED', current_timestamp)
                """,
                    UUID.randomUUID(),
                    d.id(),
                    d.attemptCount(),
                    workerId);
        return claimed;
    }

    @Override
    public void markDelivered(WebhookDelivery d, int status, long duration, Instant now) {
        owned(
                jdbc.update(
                        """
                update fincore.webhook_deliveries set status = 'DELIVERED', last_http_status = ?,
                    delivered_at = ?, locked_by = null, processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        status,
                        Timestamp.from(now),
                        d.id(),
                        d.lockedBy()));
        completeAttempt(d, "DELIVERED", status, null, duration, now);
    }

    @Override
    public void markRetry(
            WebhookDelivery d,
            Integer status,
            String error,
            long duration,
            Instant next,
            Instant now) {
        owned(
                jdbc.update(
                        """
                update fincore.webhook_deliveries set status = 'RETRY_SCHEDULED', next_attempt_at = ?,
                    last_http_status = ?, last_error = ?, locked_by = null, processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        Timestamp.from(next),
                        status,
                        safe(error),
                        d.id(),
                        d.lockedBy()));
        completeAttempt(d, "RETRYABLE_FAILURE", status, error, duration, now);
    }

    @Override
    public void markFailed(
            WebhookDelivery d, Integer status, String error, long duration, Instant now) {
        owned(
                jdbc.update(
                        """
                update fincore.webhook_deliveries set status = 'FAILED', last_http_status = ?, last_error = ?,
                    locked_by = null, processing_started_at = null, version = version + 1
                where id = ? and status = 'PROCESSING' and locked_by = ?
                """,
                        status,
                        safe(error),
                        d.id(),
                        d.lockedBy()));
        completeAttempt(d, "PERMANENT_FAILURE", status, error, duration, now);
    }

    @Override
    @Transactional
    public int recoverStale(Instant staleBefore, Instant next) {
        List<WebhookDelivery> stale =
                jdbc.query(
                        "select * from fincore.webhook_deliveries where status = 'PROCESSING' and processing_started_at < ? for update skip locked",
                        (rs, row) -> mapDelivery(rs),
                        Timestamp.from(staleBefore));
        for (WebhookDelivery d : stale) {
            jdbc.update(
                    "update fincore.webhook_delivery_attempts set result = 'RETRYABLE_FAILURE', error_message = 'stale worker recovered', completed_at = current_timestamp where delivery_id = ? and attempt_number = ? and result = 'STARTED'",
                    d.id(),
                    d.attemptCount());
            jdbc.update(
                    "update fincore.webhook_deliveries set status = 'RETRY_SCHEDULED', next_attempt_at = ?, locked_by = null, processing_started_at = null, last_error = 'stale worker recovered', version = version + 1 where id = ?",
                    Timestamp.from(next),
                    d.id());
        }
        return stale.size();
    }

    @Override
    public List<WebhookDeliveryView> deliveries(String status, int limit) {
        if (status == null || status.isBlank())
            return jdbc.query(
                    "select * from fincore.webhook_deliveries order by created_at desc limit ?",
                    (rs, row) -> mapDeliveryView(rs),
                    limit);
        return jdbc.query(
                "select * from fincore.webhook_deliveries where status = ? order by created_at desc limit ?",
                (rs, row) -> mapDeliveryView(rs),
                status.toUpperCase(),
                limit);
    }

    @Override
    public long backlogSize() {
        Long value =
                jdbc.queryForObject(
                        "select count(*) from fincore.webhook_deliveries where status in ('PENDING','RETRY_SCHEDULED')",
                        Long.class);
        return value == null ? 0 : value;
    }

    private WebhookSubscriptionView subscription(UUID id) {
        return jdbc
                .query(
                        "select * from fincore.webhook_subscriptions where id = ?",
                        (rs, row) -> mapSubscription(rs),
                        id)
                .stream()
                .findFirst()
                .orElseThrow(WebhookNotFoundException::new);
    }

    private WebhookSubscriptionView mapSubscription(ResultSet rs) throws java.sql.SQLException {
        UUID id = rs.getObject("id", UUID.class);
        Set<String> events =
                new LinkedHashSet<>(
                        jdbc.queryForList(
                                "select event_type from fincore.webhook_subscription_events where subscription_id = ? order by event_type",
                                String.class,
                                id));
        return new WebhookSubscriptionView(
                id,
                rs.getObject("owner_id", UUID.class),
                rs.getString("name"),
                rs.getString("endpoint_url"),
                events,
                rs.getString("status"),
                rs.getTimestamp("created_at").toInstant(),
                rs.getTimestamp("updated_at").toInstant());
    }

    private WebhookDelivery mapDelivery(ResultSet rs) throws java.sql.SQLException {
        UUID sid = rs.getObject("subscription_id", UUID.class);
        Map<String, Object> sub =
                jdbc.queryForMap(
                        "select endpoint_url, encrypted_secret, secret_iv from fincore.webhook_subscriptions where id = ?",
                        sid);
        return new WebhookDelivery(
                rs.getObject("id", UUID.class),
                sid,
                rs.getObject("event_id", UUID.class),
                rs.getString("event_type"),
                (String) sub.get("endpoint_url"),
                (byte[]) sub.get("encrypted_secret"),
                (byte[]) sub.get("secret_iv"),
                rs.getString("payload"),
                rs.getString("status"),
                rs.getInt("attempt_count"),
                rs.getString("locked_by"),
                rs.getTimestamp("created_at").toInstant());
    }

    private static WebhookDeliveryView mapDeliveryView(ResultSet rs) throws java.sql.SQLException {
        Timestamp delivered = rs.getTimestamp("delivered_at");
        int http = rs.getInt("last_http_status");
        boolean httpWasNull = rs.wasNull();
        return new WebhookDeliveryView(
                rs.getObject("id", UUID.class),
                rs.getObject("subscription_id", UUID.class),
                rs.getObject("event_id", UUID.class),
                rs.getString("event_type"),
                rs.getString("status"),
                rs.getInt("attempt_count"),
                httpWasNull ? null : http,
                rs.getString("last_error"),
                delivered == null ? null : delivered.toInstant(),
                rs.getTimestamp("created_at").toInstant());
    }

    private void completeAttempt(
            WebhookDelivery d,
            String result,
            Integer status,
            String error,
            long duration,
            Instant now) {
        jdbc.update(
                "update fincore.webhook_delivery_attempts set result = ?, http_status = ?, error_message = ?, duration_ms = ?, completed_at = ? where delivery_id = ? and attempt_number = ? and result = 'STARTED'",
                result,
                status,
                safe(error),
                duration,
                Timestamp.from(now),
                d.id(),
                d.attemptCount());
    }

    private static String safe(String value) {
        return value == null ? null : value.substring(0, Math.min(value.length(), 1000));
    }

    private static void owned(int count) {
        if (count != 1) throw new IllegalStateException("webhook delivery ownership was lost");
    }
}
