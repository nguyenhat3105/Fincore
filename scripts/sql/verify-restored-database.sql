\set ON_ERROR_STOP on

DO $$
DECLARE
    unbalanced_journals bigint;
    incomplete_transfers bigint;
    invalid_settlement_items bigint;
    invalid_outbox_events bigint;
    stale_outbox_claims bigint;
BEGIN
    SELECT count(*) INTO unbalanced_journals
    FROM (
        SELECT journal_entry_id
        FROM fincore.ledger_postings
        GROUP BY journal_entry_id
        HAVING coalesce(sum(amount_minor) FILTER (WHERE direction = 'DEBIT'), 0)
             <> coalesce(sum(amount_minor) FILTER (WHERE direction = 'CREDIT'), 0)
    ) failures;
    IF unbalanced_journals > 0 THEN
        RAISE EXCEPTION '% unbalanced journal entries found', unbalanced_journals;
    END IF;

    SELECT count(*) INTO incomplete_transfers
    FROM fincore.transfers t
    WHERE t.status = 'COMPLETED'
      AND (
          t.journal_entry_id IS NULL
          OR NOT EXISTS (
              SELECT 1 FROM fincore.journal_entries j WHERE j.id = t.journal_entry_id
          )
          OR (SELECT count(*) FROM fincore.ledger_postings p
              WHERE p.journal_entry_id = t.journal_entry_id) < 2
      );
    IF incomplete_transfers > 0 THEN
        RAISE EXCEPTION '% completed transfers have incomplete ledger data', incomplete_transfers;
    END IF;

    SELECT count(*) INTO invalid_settlement_items
    FROM fincore.settlement_items i
    WHERE NOT EXISTS (SELECT 1 FROM fincore.transfers t WHERE t.id = i.transfer_id)
       OR NOT EXISTS (SELECT 1 FROM fincore.wallets w WHERE w.id = i.source_wallet_id)
       OR NOT EXISTS (SELECT 1 FROM fincore.wallets w WHERE w.id = i.destination_wallet_id)
       OR (i.status = 'BATCHED' AND NOT EXISTS (
           SELECT 1 FROM fincore.settlement_batches b WHERE b.id = i.batch_id
       ));
    IF invalid_settlement_items > 0 THEN
        RAISE EXCEPTION '% settlement items have broken references', invalid_settlement_items;
    END IF;

    SELECT count(*) INTO invalid_outbox_events
    FROM fincore.outbox_events
    WHERE length(trim(aggregate_type)) = 0
       OR length(trim(aggregate_id)) = 0
       OR length(trim(event_type)) = 0;
    IF invalid_outbox_events > 0 THEN
        RAISE EXCEPTION '% outbox events have invalid identifiers', invalid_outbox_events;
    END IF;

    SELECT count(*) INTO stale_outbox_claims
    FROM fincore.outbox_events
    WHERE status = 'PROCESSING'
      AND processing_started_at < current_timestamp - interval '5 minutes';
    IF stale_outbox_claims > 0 THEN
        RAISE EXCEPTION '% stale outbox claims found', stale_outbox_claims;
    END IF;
END $$;

SELECT 'migration_version=' || version
FROM fincore.flyway_schema_history
WHERE success
ORDER BY installed_rank DESC
LIMIT 1;

SELECT 'wallets=' || count(*) FROM fincore.wallets;
SELECT 'journal_entries=' || count(*) FROM fincore.journal_entries;
SELECT 'ledger_postings=' || count(*) FROM fincore.ledger_postings;
SELECT 'transfers=' || count(*) FROM fincore.transfers;
SELECT 'settlement_batches=' || count(*) FROM fincore.settlement_batches;
SELECT 'settlement_items=' || count(*) FROM fincore.settlement_items;
SELECT 'outbox_events=' || count(*) FROM fincore.outbox_events;
SELECT 'integrity=ok';
