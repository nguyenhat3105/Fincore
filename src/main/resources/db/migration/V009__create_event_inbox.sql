create table fincore.event_inbox (
    consumer_name text not null,
    event_id uuid not null,
    event_type text not null,
    aggregate_id text not null,
    payload jsonb not null,
    status text not null,
    received_at timestamptz not null,
    processed_at timestamptz,
    last_error text,
    primary key (consumer_name, event_id),
    constraint ck_inbox_consumer_not_blank check (length(trim(consumer_name)) > 0),
    constraint ck_inbox_status check (status in ('RECEIVED', 'PROCESSED', 'FAILED')),
    constraint ck_inbox_payload_object check (jsonb_typeof(payload) = 'object'),
    constraint ck_inbox_processed_timestamp check (
        status <> 'PROCESSED' or processed_at is not null
    )
);

create index idx_inbox_status_received
    on fincore.event_inbox (status, received_at);
