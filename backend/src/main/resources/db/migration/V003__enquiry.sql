create sequence enquiry_number;

create table enquiry (
  id              uuid primary key,
  reference       varchar(32)              not null unique,
  applicant       varchar(255)             not null,
  applicant_name  varchar(255)             not null,
  applicant_email varchar(255)             not null,
  subject         varchar(120)             not null,
  question        varchar(4000)            not null,
  submitted_at    timestamp with time zone not null,
  status          varchar(16)              not null check (status in ('OPEN', 'ANSWERED')),
  answer          varchar(4000),
  answered_by     varchar(255),
  answered_at     timestamp with time zone,
  version         bigint                   not null
);

create index enquiry_applicant on enquiry (applicant, submitted_at desc);
