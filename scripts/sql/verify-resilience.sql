\set ON_ERROR_STOP on

DO $$
DECLARE
    unbalanced_journals bigint;
    incomplete_transfers bigint;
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
    FROM fincore.transfers transfer
    WHERE transfer.status = 'COMPLETED'
      AND (
          transfer.journal_entry_id IS NULL
          OR NOT EXISTS (
              SELECT 1 FROM fincore.journal_entries journal
              WHERE journal.id = transfer.journal_entry_id
          )
          OR (SELECT count(*) FROM fincore.ledger_postings posting
              WHERE posting.journal_entry_id = transfer.journal_entry_id) < 2
      );
    IF incomplete_transfers > 0 THEN
        RAISE EXCEPTION '% completed transfers have incomplete ledger data', incomplete_transfers;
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

SELECT 'unbalanced_journals=0';
SELECT 'incomplete_transfers=0';
SELECT 'invalid_outbox_events=0';
SELECT 'stale_outbox_claims=0';
SELECT 'resilience_integrity=ok';
