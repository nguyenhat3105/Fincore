create table fincore.transfers (
    id uuid primary key,
    requested_by uuid not null,
    source_wallet_id uuid not null references fincore.wallets(id),
    destination_wallet_id uuid not null references fincore.wallets(id),
    amount_minor bigint not null,
    currency char(3) not null,
    status text not null,
    idempotency_key text not null,
    request_fingerprint char(64) not null,
    journal_entry_id uuid unique references fincore.journal_entries(id),
    failure_code text,
    version bigint not null default 0,
    created_at timestamptz not null,
    completed_at timestamptz,
    constraint uq_transfer_request_idempotency unique (requested_by, idempotency_key),
    constraint ck_transfer_amount_positive check (amount_minor > 0),
    constraint ck_transfer_distinct_wallets check (source_wallet_id <> destination_wallet_id),
    constraint ck_transfer_currency_upper check (currency = upper(currency)),
    constraint ck_transfer_status check (status in ('PENDING', 'COMPLETED', 'FAILED')),
    constraint ck_transfer_version check (version >= 0),
    constraint ck_transfer_completion check (
        (status = 'COMPLETED' and journal_entry_id is not null and completed_at is not null)
        or (status <> 'COMPLETED')
    )
);

create index idx_transfer_source_created on fincore.transfers (source_wallet_id, created_at desc);
create index idx_transfer_destination_created on fincore.transfers (destination_wallet_id, created_at desc);
create index idx_transfer_requested_created on fincore.transfers (requested_by, created_at desc);
create index idx_transfer_status_created on fincore.transfers (status, created_at);
