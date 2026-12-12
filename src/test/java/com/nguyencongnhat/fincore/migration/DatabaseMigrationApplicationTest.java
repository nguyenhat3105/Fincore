package com.nguyencongnhat.fincore.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class DatabaseMigrationApplicationTest {
    @Test
    void requiredReturnsConfiguredValue() {
        assertThat(DatabaseMigrationApplication.required(Map.of("KEY", "value"), "KEY"))
                .isEqualTo("value");
    }

    @Test
    void requiredRejectsMissingOrBlankValues() {
        assertThatThrownBy(() -> DatabaseMigrationApplication.required(Map.of(), "KEY"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("KEY is required");
        assertThatThrownBy(() -> DatabaseMigrationApplication.required(Map.of("KEY", " "), "KEY"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("KEY is required");
    }
}
