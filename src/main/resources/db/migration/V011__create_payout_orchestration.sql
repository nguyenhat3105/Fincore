alter table fincore.settlement_batches
    drop constraint ck_settlement_batch_status,
    drop constraint ck_settlement_batch_closed;

alter table fincore.settlement_batches
    add column settled_at timestamptz,
    add column failure_code text,
    add constraint ck_settlement_batch_status
        check (status in ('OPEN', 'READY_FOR_PAYOUT', 'PROCESSING', 'SETTLED', 'FAILED')),
    add constraint ck_settlement_batch_lifecycle check (
        (status = 'OPEN' and closed_at is null and settled_at is null)
        or (status in ('READY_FOR_PAYOUT', 'PROCESSING') and closed_at is not null and settled_at is null)
        or (status = 'SETTLED' and closed_at is not null and settled_at is not null)
        or (status = 'FAILED' and closed_at is not null and settled_at is null and failure_code is not null)
    );

create table fincore.payout_instructions (
    id uuid primary key,
    settlement_batch_id uuid not null unique references fincore.settlement_batches(id),
    amount_minor bigint not null,
    currency char(3) not null,
    status text not null,
    provider text not null,
    idempotency_key text not null unique,
    provider_reference text unique,
    attempt_count integer not null default 0,
    next_attempt_at timestamptz,
    processing_started_at timestamptz,
    locked_by text,
    failure_code text,
    failure_message text,
    version bigint not null default 0,
    created_at timestamptz not null,
    processed_at timestamptz,
    constraint ck_payout_amount_positive check (amount_minor > 0),
    constraint ck_payout_currency check (currency = upper(currency)),
    constraint ck_payout_status check (
        status in ('CREATED', 'PROCESSING', 'RETRY_SCHEDULED', 'SUCCEEDED', 'FAILED')
    ),
    constraint ck_payout_provider check (length(trim(provider)) > 0),
    constraint ck_payout_idempotency check (length(trim(idempotency_key)) > 0),
    constraint ck_payout_attempt_count check (attempt_count >= 0),
    constraint ck_payout_version check (version >= 0),
    constraint ck_payout_processing check (
        status <> 'PROCESSING' or (locked_by is not null and processing_started_at is not null)
    ),
    constraint ck_payout_retry check (
        status <> 'RETRY_SCHEDULED' or next_attempt_at is not null
    ),
    constraint ck_payout_success check (
        status <> 'SUCCEEDED' or (provider_reference is not null and processed_at is not null)
    ),
    constraint ck_payout_failure check (
        status <> 'FAILED' or (failure_code is not null and processed_at is not null)
    )
);

create table fincore.payout_attempts (
    id uuid primary key,
    payout_instruction_id uuid not null references fincore.payout_instructions(id),
    attempt_number integer not null,
    worker_id text not null,
    result text not null,
    response_code text,
    provider_reference text,
    error_message text,
    started_at timestamptz not null,
    completed_at timestamptz,
    constraint uq_payout_attempt unique (payout_instruction_id, attempt_number),
    constraint ck_payout_attempt_number check (attempt_number > 0),
    constraint ck_payout_attempt_result check (
        result in ('STARTED', 'SUCCEEDED', 'RETRYABLE_FAILURE', 'PERMANENT_FAILURE')
    )
);

create index idx_payout_instruction_batch on fincore.payout_instructions (settlement_batch_id);
create index idx_payout_attempt_instruction on fincore.payout_attempts (payout_instruction_id, attempt_number);
create index idx_payout_claim
    on fincore.payout_instructions (coalesce(next_attempt_at, created_at), created_at, id)
    where status in ('CREATED', 'RETRY_SCHEDULED');
create index idx_payout_stale_processing
    on fincore.payout_instructions (processing_started_at)
    where status = 'PROCESSING';
