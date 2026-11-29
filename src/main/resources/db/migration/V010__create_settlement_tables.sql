create table fincore.settlement_batches (
    id uuid primary key,
    batch_reference text not null unique,
    currency char(3) not null,
    status text not null,
    item_count integer not null default 0,
    total_amount_minor bigint not null default 0,
    version bigint not null default 0,
    created_at timestamptz not null,
    closed_at timestamptz,
    constraint ck_settlement_batch_reference check (length(trim(batch_reference)) > 0),
    constraint ck_settlement_batch_currency check (currency = upper(currency)),
    constraint ck_settlement_batch_status check (status in ('OPEN', 'READY_FOR_PAYOUT')),
    constraint ck_settlement_batch_item_count check (item_count >= 0),
    constraint ck_settlement_batch_total check (total_amount_minor >= 0),
    constraint ck_settlement_batch_version check (version >= 0),
    constraint ck_settlement_batch_closed check (
        (status = 'OPEN' and closed_at is null)
        or (status = 'READY_FOR_PAYOUT' and closed_at is not null and item_count > 0)
    )
);

create table fincore.settlement_items (
    id uuid primary key,
    transfer_id uuid not null unique,
    batch_id uuid references fincore.settlement_batches(id),
    source_wallet_id uuid not null,
    destination_wallet_id uuid not null,
    amount_minor bigint not null,
    currency char(3) not null,
    status text not null,
    occurred_at timestamptz not null,
    created_at timestamptz not null,
    constraint ck_settlement_item_amount check (amount_minor > 0),
    constraint ck_settlement_item_currency check (currency = upper(currency)),
    constraint ck_settlement_item_status check (status in ('PENDING', 'BATCHED')),
    constraint ck_settlement_item_assignment check (
        (status = 'PENDING' and batch_id is null)
        or (status = 'BATCHED' and batch_id is not null)
    )
);

create index idx_settlement_item_batch on fincore.settlement_items (batch_id)
    where batch_id is not null;

create index idx_settlement_item_pending_claim
    on fincore.settlement_items (currency, occurred_at, created_at, id)
    where status = 'PENDING' and batch_id is null;

create index idx_settlement_batch_created
    on fincore.settlement_batches (created_at desc, id desc);
