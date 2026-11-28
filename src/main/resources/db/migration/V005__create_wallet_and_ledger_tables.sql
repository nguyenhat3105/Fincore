create table fincore.wallets (
    id uuid primary key,
    owner_id uuid not null,
    currency char(3) not null,
    status text not null,
    version bigint not null default 0,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    constraint uq_wallet_owner_currency unique (owner_id, currency),
    constraint ck_wallet_currency_upper check (currency = upper(currency)),
    constraint ck_wallet_status check (status in ('ACTIVE', 'FROZEN', 'CLOSED')),
    constraint ck_wallet_version check (version >= 0)
);

create index idx_wallet_owner_created on fincore.wallets (owner_id, created_at);

create table fincore.ledger_accounts (
    id uuid primary key,
    account_code text not null unique,
    account_type text not null,
    normal_balance text not null,
    owner_type text not null,
    owner_id uuid,
    currency char(3) not null,
    status text not null,
    created_at timestamptz not null,
    constraint uq_ledger_account_owner unique (owner_type, owner_id, currency),
    constraint ck_ledger_account_type check (account_type in ('ASSET', 'LIABILITY', 'EQUITY', 'REVENUE', 'EXPENSE')),
    constraint ck_ledger_normal_balance check (normal_balance in ('DEBIT', 'CREDIT')),
    constraint ck_ledger_owner_type check (owner_type in ('PLATFORM', 'WALLET')),
    constraint ck_ledger_owner check (
        (owner_type = 'PLATFORM' and owner_id is null)
        or (owner_type = 'WALLET' and owner_id is not null)
    ),
    constraint ck_ledger_currency_upper check (currency = upper(currency)),
    constraint ck_ledger_account_status check (status in ('ACTIVE', 'CLOSED'))
);

create index idx_ledger_account_owner on fincore.ledger_accounts (owner_type, owner_id, currency);

create table fincore.journal_entries (
    id uuid primary key,
    reference_type text not null,
    reference_id text not null,
    idempotency_key text not null unique,
    description text not null,
    currency char(3) not null,
    status text not null,
    posted_at timestamptz not null,
    created_at timestamptz not null,
    constraint ck_journal_currency_upper check (currency = upper(currency)),
    constraint ck_journal_status check (status in ('POSTED', 'REVERSED')),
    constraint ck_journal_reference_type check (length(trim(reference_type)) > 0),
    constraint ck_journal_idempotency_key check (length(trim(idempotency_key)) > 0)
);

create index idx_journal_reference on fincore.journal_entries (reference_type, reference_id);
create index idx_journal_posted_at on fincore.journal_entries (posted_at desc);

create table fincore.ledger_postings (
    id uuid primary key,
    journal_entry_id uuid not null references fincore.journal_entries(id),
    account_id uuid not null references fincore.ledger_accounts(id),
    direction text not null,
    amount_minor bigint not null,
    created_at timestamptz not null,
    constraint ck_posting_direction check (direction in ('DEBIT', 'CREDIT')),
    constraint ck_posting_amount_positive check (amount_minor > 0)
);

create index idx_posting_journal on fincore.ledger_postings (journal_entry_id);
create index idx_posting_account_created on fincore.ledger_postings (account_id, created_at);
