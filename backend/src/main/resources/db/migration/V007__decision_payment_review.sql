alter table permit_application
  add column risk_level        varchar(16),
  add column fee               bigint,
  add column approved          boolean,
  add column decision_reason   varchar(4000),
  add column decided_by        varchar(255),
  add column decided_at        timestamp with time zone,
  add column signed_by         varchar(255),
  add column permit_number     varchar(32) unique,
  add column permit_issued_on  date,
  add column permit_expires_on date;

create index permit_application_status on permit_application (status, created_at desc);

create sequence permit_number;

create table payment (
  id             uuid primary key,
  application_id uuid                     not null unique references permit_application,
  amount         bigint                   not null,
  receipt        varchar(64),
  paid_at        timestamp with time zone not null,
  booked_at      timestamp with time zone,
  refunded_at    timestamp with time zone,
  version        bigint                   not null
);

create table departmental_review (
  id             uuid primary key,
  application_id uuid                     not null references permit_application,
  department     varchar(16)              not null check (department in ('FIRE', 'ENVIRONMENT', 'HERITAGE')),
  recommendation varchar(16)              not null check (recommendation in ('APPROVE', 'REJECT')),
  comments       varchar(4000)            not null,
  reviewer       varchar(255)             not null,
  reviewed_at    timestamp with time zone not null,
  unique (application_id, department)
);

create table moratorium (
  id          uuid primary key,
  reason      varchar(1000)            not null,
  declared_by varchar(255)             not null,
  declared_at timestamp with time zone not null
);

create table case_note (
  id             uuid primary key,
  application_id uuid                     not null references permit_application,
  kind           varchar(32)              not null,
  text           varchar(1000)            not null,
  author         varchar(255)             not null,
  written_at     timestamp with time zone not null
);

create index case_note_application on case_note (application_id, written_at);

-- Steps inside the office, such as a decision that still needs a second signature.
alter table case_event add column internal boolean not null default false;
