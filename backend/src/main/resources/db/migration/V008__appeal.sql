alter table permit_application add column appeal_until timestamp with time zone;

-- Until now, nobody could appeal. These cases are over.
update permit_application set status = 'REJECTED_FINAL' where status = 'REJECTED';

create table appeal (
  application_id       uuid primary key references permit_application,
  grounds              varchar(4000)            not null,
  filed_at             timestamp with time zone not null,
  checked_by           varchar(255),
  inadmissible_because varchar(4000),
  chair                varchar(255),
  chair_reason         varchar(4000),
  outcome              varchar(16) check (outcome in ('UPHELD', 'DISMISSED', 'REMANDED', 'INADMISSIBLE', 'WITHDRAWN')),
  decided_at           timestamp with time zone,
  version              bigint                   not null
);

create table appeal_panel (
  application_id uuid         not null references appeal,
  member         varchar(255) not null,
  primary key (application_id, member)
);

create table appeal_vote (
  application_id uuid                     not null references appeal,
  member         varchar(255)             not null,
  vote           varchar(16)              not null check (vote in ('UPHOLD', 'DISMISS', 'REMAND')),
  reason         varchar(4000)            not null,
  cast_at        timestamp with time zone not null,
  primary key (application_id, member)
);
