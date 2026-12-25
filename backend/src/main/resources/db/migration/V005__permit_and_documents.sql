create sequence permit_application_number;

create table permit_application (
  id              uuid primary key,
  reference       varchar(32)              not null unique,
  applicant       varchar(255)             not null,
  applicant_name  varchar(255)             not null,
  applicant_email varchar(255)             not null,
  permit_type     varchar(32)              not null,
  site_address    varchar(200)             not null,
  region          varchar(16)              not null,
  description     varchar(4000)            not null,
  estimated_cost  bigint                   not null,
  heritage_zone   boolean                  not null,
  flood_zone      boolean                  not null,
  status          varchar(32)              not null,
  created_at      timestamp with time zone not null,
  version         bigint                   not null
);

create index permit_application_applicant on permit_application (applicant, created_at desc);

create table document (
  id             uuid primary key,
  application_id uuid                     not null references permit_application,
  type           varchar(32)              not null,
  round          integer                  not null,
  filename       varchar(255)             not null,
  size           bigint                   not null,
  storage_key    varchar(64)              not null,
  uploaded_at    timestamp with time zone not null,
  unique (application_id, type, round)
);

create table document_check (
  application_id uuid primary key references permit_application,
  round          integer not null,
  note           varchar(1000),
  checked_by     varchar(255),
  checked_at     timestamp with time zone,
  version        bigint  not null
);

create table document_check_problem (
  application_id uuid        not null references document_check,
  type           varchar(32) not null,
  primary key (application_id, type)
);
