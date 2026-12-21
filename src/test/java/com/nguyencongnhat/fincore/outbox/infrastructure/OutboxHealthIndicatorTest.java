package com.nguyencongnhat.fincore.outbox.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nguyencongnhat.fincore.outbox.application.port.out.OutboxRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;

class OutboxHealthIndicatorTest {
    private final OutboxRepository repository = mock(OutboxRepository.class);
    private final OutboxHealthIndicator indicator = new OutboxHealthIndicator(repository);

    @Test
    void reportsBacklogWhenRepositoryIsAvailable() {
        when(repository.backlogSize()).thenReturn(7L);

        var health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("backlog", 7L);
    }

    @Test
    void reportsDownInsteadOfLeakingDependencyFailure() {
        when(repository.backlogSize()).thenThrow(new IllegalStateException("database unavailable"));

        var health = indicator.health();

        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsKey("error");
    }
}
