create table fincore.webhook_subscriptions (
    id uuid primary key,
    owner_id uuid not null references fincore.users(id),
    name text not null,
    endpoint_url text not null,
    secret_hash char(64) not null,
    encrypted_secret bytea not null,
    secret_iv bytea not null,
    status text not null,
    version bigint not null default 0,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_webhook_subscription_name unique (owner_id, name),
    constraint ck_webhook_subscription_name check (length(trim(name)) > 0),
    constraint ck_webhook_subscription_endpoint check (length(trim(endpoint_url)) > 0),
    constraint ck_webhook_subscription_status check (status in ('ACTIVE', 'PAUSED', 'DISABLED'))
);

create table fincore.webhook_subscription_events (
    subscription_id uuid not null references fincore.webhook_subscriptions(id) on delete cascade,
    event_type text not null,
    primary key (subscription_id, event_type),
    constraint ck_webhook_event_type check (length(trim(event_type)) > 0)
);

create table fincore.webhook_deliveries (
    id uuid primary key,
    subscription_id uuid not null references fincore.webhook_subscriptions(id),
    event_id uuid not null,
    event_type text not null,
    payload jsonb not null,
    status text not null,
    attempt_count integer not null default 0,
    next_attempt_at timestamptz,
    processing_started_at timestamptz,
    locked_by text,
    last_http_status integer,
    last_error text,
    delivered_at timestamptz,
    version bigint not null default 0,
    created_at timestamptz not null,
    constraint uq_webhook_delivery_event unique (subscription_id, event_id),
    constraint ck_webhook_delivery_payload check (jsonb_typeof(payload) = 'object'),
    constraint ck_webhook_delivery_status check (status in ('PENDING', 'PROCESSING', 'RETRY_SCHEDULED', 'DELIVERED', 'FAILED')),
    constraint ck_webhook_delivery_attempts check (attempt_count >= 0),
    constraint ck_webhook_delivery_processing check (status <> 'PROCESSING' or (processing_started_at is not null and locked_by is not null)),
    constraint ck_webhook_delivery_retry check (status <> 'RETRY_SCHEDULED' or next_attempt_at is not null),
    constraint ck_webhook_delivery_success check (status <> 'DELIVERED' or delivered_at is not null)
);

create table fincore.webhook_delivery_attempts (
    id uuid primary key,
    delivery_id uuid not null references fincore.webhook_deliveries(id),
    attempt_number integer not null,
    worker_id text not null,
    result text not null,
    http_status integer,
    duration_ms bigint,
    error_message text,
    started_at timestamptz not null,
    completed_at timestamptz,
    constraint uq_webhook_delivery_attempt unique (delivery_id, attempt_number),
    constraint ck_webhook_attempt_number check (attempt_number > 0),
    constraint ck_webhook_attempt_result check (result in ('STARTED', 'DELIVERED', 'RETRYABLE_FAILURE', 'PERMANENT_FAILURE'))
);

create index idx_webhook_subscription_owner on fincore.webhook_subscriptions (owner_id);
create index idx_webhook_subscription_active on fincore.webhook_subscriptions (id) where status = 'ACTIVE';
create index idx_webhook_subscription_event_type on fincore.webhook_subscription_events (event_type, subscription_id);
create index idx_webhook_delivery_subscription on fincore.webhook_deliveries (subscription_id, created_at desc);
create index idx_webhook_delivery_claim
    on fincore.webhook_deliveries (coalesce(next_attempt_at, created_at), created_at, id)
    where status in ('PENDING', 'RETRY_SCHEDULED');
create index idx_webhook_delivery_stale
    on fincore.webhook_deliveries (processing_started_at) where status = 'PROCESSING';
create index idx_webhook_attempt_delivery on fincore.webhook_delivery_attempts (delivery_id, attempt_number);
