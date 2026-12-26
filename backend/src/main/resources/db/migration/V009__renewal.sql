create index permit_application_expiry on permit_application (permit_expires_on);

create table renewal_scan (
  id          uuid primary key,
  started_by  varchar(255)             not null,
  started_at  timestamp with time zone not null,
  found       integer                  not null,
  emailed     integer,
  reached     integer,
  not_reached integer,
  finished_at timestamp with time zone,
  version     bigint                   not null
);

create index renewal_scan_started on renewal_scan (started_at desc);

create table renewal_reminder (
  application_id uuid primary key references permit_application,
  scan_id        uuid                     not null references renewal_scan,
  status         varchar(16)              not null check (status in ('EMAILED', 'RETURNED', 'REACHED', 'NOT_REACHED')),
  changed_at     timestamp with time zone not null,
  version        bigint                   not null
);

create index renewal_reminder_scan on renewal_reminder (scan_id);
