create sequence applicant_number;

create table applicant (
  id               uuid primary key,
  reference        varchar(32)              not null unique,
  username         varchar(255)             not null unique,
  account_name     varchar(255)             not null,
  email            varchar(255)             not null,
  full_name        varchar(120)             not null,
  date_of_birth    date                     not null,
  street           varchar(120)             not null,
  postal_code      varchar(12)              not null,
  city             varchar(80)              not null,
  document_type    varchar(32)              not null,
  document_number  varchar(30)              not null,
  submitted_at     timestamp with time zone not null,
  attempt          integer                  not null,
  status           varchar(16)              not null check (status in ('IN_VERIFICATION', 'VERIFIED', 'REJECTED')),
  rejection_reason varchar(1000),
  checked_by       varchar(255),
  decided_at       timestamp with time zone,
  version          bigint                   not null
);

-- Not unique: a shared document is a reason to look closer, not an error.
create index applicant_document on applicant (document_type, document_number);

create table applicant_finding (
  applicant_id uuid        not null references applicant,
  finding      varchar(32) not null,
  primary key (applicant_id, finding)
);
