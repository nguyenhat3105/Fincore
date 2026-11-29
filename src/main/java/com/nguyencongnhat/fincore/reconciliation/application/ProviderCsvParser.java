package com.nguyencongnhat.fincore.reconciliation.application;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ProviderCsvParser {
    private static final String HEADER =
            "provider_reference,idempotency_key,amount,currency,status,processed_at";

    private ProviderCsvParser() {}

    public static List<ProviderReportEntryData> parse(byte[] content) {
        if (content.length == 0 || content.length > 5 * 1024 * 1024)
            throw new IllegalArgumentException("invalid report size");
        String[] lines = new String(content, StandardCharsets.UTF_8).replace("\r", "").split("\n");
        if (lines.length < 2 || !HEADER.equals(lines[0].strip()))
            throw new IllegalArgumentException("invalid report header");
        if (lines.length > 50_001)
            throw new IllegalArgumentException("report has too many entries");
        List<ProviderReportEntryData> entries = new ArrayList<>();
        Set<String> references = new HashSet<>();
        for (int index = 1; index < lines.length; index++) {
            if (lines[index].isBlank()) continue;
            String[] columns = lines[index].split(",", -1);
            if (columns.length != 6)
                throw new IllegalArgumentException("invalid report line " + (index + 1));
            String reference = blankToNull(columns[0]);
            String key = blankToNull(columns[1]);
            if (reference == null && key == null)
                throw new IllegalArgumentException("missing identity at line " + (index + 1));
            if (reference != null && !references.add(reference))
                throw new IllegalArgumentException(
                        "duplicate provider reference at line " + (index + 1));
            long amount;
            try {
                amount = Long.parseLong(columns[2]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("invalid amount at line " + (index + 1));
            }
            if (amount <= 0)
                throw new IllegalArgumentException("invalid amount at line " + (index + 1));
            String currency =
                    Currency.getInstance(columns[3].strip().toUpperCase()).getCurrencyCode();
            String status = columns[4].strip().toUpperCase();
            if (!Set.of("SUCCEEDED", "FAILED").contains(status))
                throw new IllegalArgumentException("invalid status at line " + (index + 1));
            Instant processed;
            try {
                processed = Instant.parse(columns[5].strip());
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("invalid timestamp at line " + (index + 1));
            }
            entries.add(
                    new ProviderReportEntryData(
                            index + 1,
                            reference,
                            key,
                            amount,
                            currency,
                            status,
                            processed,
                            lines[index]));
        }
        if (entries.isEmpty()) throw new IllegalArgumentException("report has no entries");
        String currency = entries.getFirst().currency();
        if (entries.stream().anyMatch(e -> !e.currency().equals(currency)))
            throw new IllegalArgumentException("report must contain one currency");
        return List.copyOf(entries);
    }

    private static String blankToNull(String value) {
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
