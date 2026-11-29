alter table fincore.outbox_events
    add column topic text,
    add column partition_key text,
    add column processing_started_at timestamptz,
    add column locked_by text,
    add column last_error text;

update fincore.outbox_events
set topic = 'fincore.transfer-events.v1',
    partition_key = aggregate_id
where topic is null or partition_key is null;

alter table fincore.outbox_events
    alter column topic set not null,
    alter column partition_key set not null;

alter table fincore.outbox_events
    add constraint ck_outbox_topic_not_blank check (length(trim(topic)) > 0),
    add constraint ck_outbox_partition_key_not_blank check (length(trim(partition_key)) > 0),
    add constraint ck_outbox_processing_claim check (
        status <> 'PROCESSING'
        or (processing_started_at is not null and locked_by is not null)
    ),
    add constraint ck_outbox_published_timestamp check (
        status <> 'PUBLISHED' or published_at is not null
    );

drop index if exists fincore.idx_outbox_ready;

create index idx_outbox_claim
    on fincore.outbox_events (next_attempt_at, created_at)
    where status in ('PENDING', 'FAILED');

create index idx_outbox_stale_processing
    on fincore.outbox_events (processing_started_at)
    where status = 'PROCESSING';
