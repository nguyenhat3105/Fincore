create table fincore.audit_logs (
    id uuid primary key,
    actor_id text,
    actor_type text not null,
    action text not null,
    resource_type text not null,
    resource_id text,
    correlation_id text,
    ip_address inet,
    metadata jsonb not null default '{}'::jsonb,
    occurred_at timestamptz not null default current_timestamp,

    constraint ck_audit_actor_type_not_blank
        check (length(trim(actor_type)) > 0),
    constraint ck_audit_action_not_blank
        check (length(trim(action)) > 0),
    constraint ck_audit_resource_type_not_blank
        check (length(trim(resource_type)) > 0),
    constraint ck_audit_metadata_object
        check (jsonb_typeof(metadata) = 'object')
);

create index idx_audit_resource
    on fincore.audit_logs (resource_type, resource_id, occurred_at desc);

create index idx_audit_actor
    on fincore.audit_logs (actor_id, occurred_at desc)
    where actor_id is not null;

create index idx_audit_correlation
    on fincore.audit_logs (correlation_id)
    where correlation_id is not null;

create index idx_audit_occurred_at
    on fincore.audit_logs (occurred_at desc);

