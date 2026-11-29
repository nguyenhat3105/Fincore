create table fincore.provider_reports (
    id uuid primary key,
    provider text not null,
    business_date date not null,
    file_name text not null,
    checksum char(64) not null,
    status text not null,
    entry_count integer not null,
    total_amount_minor bigint not null,
    currency char(3) not null,
    imported_at timestamptz not null,
    constraint uq_provider_report_checksum unique (provider, checksum),
    constraint uq_provider_report_file unique (provider, business_date, file_name),
    constraint ck_provider_report_status check (status in ('IMPORTED', 'REJECTED')),
    constraint ck_provider_report_counts check (entry_count >= 0 and total_amount_minor >= 0),
    constraint ck_provider_report_currency check (currency = upper(currency))
);

create table fincore.provider_report_entries (
    id uuid primary key,
    report_id uuid not null references fincore.provider_reports(id),
    line_number integer not null,
    provider_reference text,
    idempotency_key text,
    amount_minor bigint not null,
    currency char(3) not null,
    provider_status text not null,
    provider_processed_at timestamptz not null,
    raw_payload jsonb not null,
    constraint uq_provider_report_line unique (report_id, line_number),
    constraint uq_provider_report_reference unique (report_id, provider_reference),
    constraint ck_provider_entry_identity check (
        provider_reference is not null or idempotency_key is not null
    ),
    constraint ck_provider_entry_amount check (amount_minor > 0),
    constraint ck_provider_entry_currency check (currency = upper(currency)),
    constraint ck_provider_entry_status check (provider_status in ('SUCCEEDED', 'FAILED'))
);

create table fincore.reconciliation_runs (
    id uuid primary key,
    report_id uuid not null unique references fincore.provider_reports(id),
    provider text not null,
    business_date date not null,
    cutoff_at timestamptz not null,
    status text not null,
    matched_count integer not null default 0,
    discrepancy_count integer not null default 0,
    total_internal_minor bigint not null default 0,
    total_provider_minor bigint not null default 0,
    started_at timestamptz,
    completed_at timestamptz,
    failure_message text,
    version bigint not null default 0,
    created_at timestamptz not null,
    constraint ck_reconciliation_run_status check (status in ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED')),
    constraint ck_reconciliation_run_counts check (matched_count >= 0 and discrepancy_count >= 0),
    constraint ck_reconciliation_run_totals check (total_internal_minor >= 0 and total_provider_minor >= 0),
    constraint ck_reconciliation_run_completion check (status <> 'COMPLETED' or completed_at is not null)
);

create table fincore.reconciliation_results (
    id uuid primary key,
    run_id uuid not null references fincore.reconciliation_runs(id),
    payout_id uuid references fincore.payout_instructions(id),
    provider_entry_id uuid references fincore.provider_report_entries(id),
    result_type text not null,
    internal_amount_minor bigint,
    provider_amount_minor bigint,
    internal_currency char(3),
    provider_currency char(3),
    internal_status text,
    provider_status text,
    created_at timestamptz not null,
    constraint ck_reconciliation_result_type check (result_type in (
        'MATCHED', 'AMOUNT_MISMATCH', 'CURRENCY_MISMATCH', 'STATUS_MISMATCH',
        'MISSING_PROVIDER_ENTRY', 'UNEXPECTED_PROVIDER_ENTRY'
    ))
);

create table fincore.reconciliation_discrepancies (
    id uuid primary key,
    run_id uuid not null references fincore.reconciliation_runs(id),
    result_id uuid not null unique references fincore.reconciliation_results(id),
    type text not null,
    severity text not null,
    status text not null,
    assigned_to text,
    resolution_note text,
    created_at timestamptz not null,
    resolved_at timestamptz,
    version bigint not null default 0,
    constraint ck_reconciliation_discrepancy_severity check (severity in ('HIGH', 'CRITICAL')),
    constraint ck_reconciliation_discrepancy_status check (status in ('OPEN', 'INVESTIGATING', 'RESOLVED', 'IGNORED')),
    constraint ck_reconciliation_discrepancy_resolution check (
        status not in ('RESOLVED', 'IGNORED') or (resolved_at is not null and length(trim(resolution_note)) > 0)
    )
);

create index idx_provider_entry_report on fincore.provider_report_entries (report_id);
create index idx_provider_entry_reference on fincore.provider_report_entries (provider_reference);
create index idx_provider_entry_idempotency on fincore.provider_report_entries (idempotency_key);
create index idx_reconciliation_result_run on fincore.reconciliation_results (run_id);
create unique index uq_reconciliation_result_payout on fincore.reconciliation_results (run_id, payout_id) where payout_id is not null;
create unique index uq_reconciliation_result_provider_entry on fincore.reconciliation_results (run_id, provider_entry_id) where provider_entry_id is not null;
create index idx_reconciliation_discrepancy_run on fincore.reconciliation_discrepancies (run_id);
create index idx_reconciliation_discrepancy_open on fincore.reconciliation_discrepancies (created_at, severity)
    where status in ('OPEN', 'INVESTIGATING');
