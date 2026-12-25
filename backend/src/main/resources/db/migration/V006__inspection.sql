create table visit (
  id                 uuid primary key,
  application_id     uuid                     not null references permit_application,
  number             integer                  not null,
  inspector          varchar(255)             not null,
  visit_at           timestamp with time zone not null,
  outcome            varchar(16) check (outcome in ('PASS', 'REMEDIABLE', 'FAIL')),
  report             varchar(4000),
  structural_concern boolean                  not null,
  safety_hazard      boolean                  not null,
  recorded_at        timestamp with time zone,
  engineer           varchar(255),
  assessment         varchar(4000),
  reviewed_at        timestamp with time zone,
  version            bigint                   not null,
  unique (application_id, number)
);
