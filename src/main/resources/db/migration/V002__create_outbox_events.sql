create table fincore.outbox_events (
    id uuid primary key,
    aggregate_type text not null,
    aggregate_id text not null,
    event_type text not null,
    payload jsonb not null,
    status text not null default 'PENDING',
    retry_count integer not null default 0,
    created_at timestamptz not null default current_timestamp,
    published_at timestamptz,
    next_attempt_at timestamptz,
    version bigint not null default 0,

    constraint ck_outbox_aggregate_type_not_blank
        check (length(trim(aggregate_type)) > 0),
    constraint ck_outbox_aggregate_id_not_blank
        check (length(trim(aggregate_id)) > 0),
    constraint ck_outbox_event_type_not_blank
        check (length(trim(event_type)) > 0),
    constraint ck_outbox_payload_object
        check (jsonb_typeof(payload) = 'object'),
    constraint ck_outbox_status
        check (status in ('PENDING', 'PROCESSING', 'PUBLISHED', 'FAILED')),
    constraint ck_outbox_retry_count
        check (retry_count >= 0),
    constraint ck_outbox_version
        check (version >= 0)
);

create index idx_outbox_ready
    on fincore.outbox_events (next_attempt_at, created_at)
    where status in ('PENDING', 'FAILED');

create index idx_outbox_aggregate
    on fincore.outbox_events (aggregate_type, aggregate_id);

create index idx_outbox_created_at
    on fincore.outbox_events (created_at);

