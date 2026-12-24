create table case_event (
  id          bigint generated always as identity primary key,
  case_id     varchar(64)              not null,
  type        varchar(64)              not null,
  actor       varchar(255)             not null,
  occurred_at timestamp with time zone not null
);

create index case_event_case on case_event (case_id, id);

create table notification (
  dedupe_key varchar(255) primary key,
  recipient  varchar(255)             not null,
  subject    varchar(255)             not null,
  sent_at    timestamp with time zone not null
);
