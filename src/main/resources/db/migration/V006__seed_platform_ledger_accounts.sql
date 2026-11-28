insert into fincore.ledger_accounts
    (id, account_code, account_type, normal_balance, owner_type, owner_id, currency, status, created_at)
values
    ('00000000-0000-0000-0000-000000000101', 'FINCORE:CASH_CLEARING:VND', 'ASSET', 'DEBIT', 'PLATFORM', null, 'VND', 'ACTIVE', current_timestamp),
    ('00000000-0000-0000-0000-000000000102', 'FINCORE:CASH_CLEARING:USD', 'ASSET', 'DEBIT', 'PLATFORM', null, 'USD', 'ACTIVE', current_timestamp),
    ('00000000-0000-0000-0000-000000000103', 'FINCORE:CASH_CLEARING:EUR', 'ASSET', 'DEBIT', 'PLATFORM', null, 'EUR', 'ACTIVE', current_timestamp);
