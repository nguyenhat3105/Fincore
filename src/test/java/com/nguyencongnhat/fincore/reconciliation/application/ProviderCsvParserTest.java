package com.nguyencongnhat.fincore.reconciliation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ProviderCsvParserTest {
    @Test
    void parsesValidCsvAndRejectsDuplicateReferences() {
        String header = "provider_reference,idempotency_key,amount,currency,status,processed_at\n";
        var entries =
                ProviderCsvParser.parse(
                        (header + "SBX-1,key-1,50000,VND,SUCCEEDED,2026-11-30T00:00:00Z\n")
                                .getBytes(StandardCharsets.UTF_8));
        assertThat(entries)
                .singleElement()
                .satisfies(
                        entry -> {
                            assertThat(entry.providerReference()).isEqualTo("SBX-1");
                            assertThat(entry.amount()).isEqualTo(50_000);
                        });
        byte[] duplicate =
                (header
                                + "SBX-1,key-1,50000,VND,SUCCEEDED,2026-11-30T00:00:00Z\n"
                                + "SBX-1,key-2,60000,VND,SUCCEEDED,2026-11-30T00:00:01Z\n")
                        .getBytes(StandardCharsets.UTF_8);
        assertThatThrownBy(() -> ProviderCsvParser.parse(duplicate))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
