package com.nguyencongnhat.fincore.payout.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.nguyencongnhat.fincore.payout.application.port.out.PayoutOutboxRecorder;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutProvider.PayoutResult;
import com.nguyencongnhat.fincore.payout.application.port.out.PayoutRepository;
import com.nguyencongnhat.fincore.payout.domain.PayoutInstruction;
import com.nguyencongnhat.fincore.payout.domain.PayoutStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Currency;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PayoutResultHandlerTest {
    @Test
    void retryableFailureUsesExponentialBackoffWithoutCallingProviderInsideTransaction() {
        PayoutRepository repository = mock(PayoutRepository.class);
        PayoutOutboxRecorder outbox = mock(PayoutOutboxRecorder.class);
        Instant now = Instant.parse("2026-11-30T00:00:00Z");
        PayoutInstruction payout =
                new PayoutInstruction(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        10_000,
                        Currency.getInstance("VND"),
                        PayoutStatus.PROCESSING,
                        "sandbox",
                        "settlement-payout:test",
                        null,
                        2,
                        null,
                        now.minusSeconds(1),
                        "worker-a",
                        null,
                        null,
                        2,
                        now.minusSeconds(60),
                        null);
        PayoutProperties properties =
                new PayoutProperties(
                        false,
                        20,
                        Duration.ofSeconds(2),
                        Duration.ofMinutes(2),
                        5,
                        Duration.ofSeconds(5),
                        Duration.ofMinutes(10),
                        "sandbox");
        PayoutResultHandler handler =
                new PayoutResultHandler(
                        repository,
                        outbox,
                        properties,
                        Clock.fixed(now, ZoneOffset.UTC),
                        new SimpleMeterRegistry());

        handler.handle(payout, new PayoutResult.RetryableFailure("TIMEOUT", "provider timeout"));

        ArgumentCaptor<Instant> nextAttempt = ArgumentCaptor.forClass(Instant.class);
        verify(repository)
                .markRetry(
                        eq(payout),
                        nextAttempt.capture(),
                        eq("TIMEOUT"),
                        eq("provider timeout"),
                        eq(now));
        assertThat(nextAttempt.getValue()).isEqualTo(now.plusSeconds(10));
    }
}
