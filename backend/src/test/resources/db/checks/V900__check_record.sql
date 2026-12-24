-- Only exists in tests, for the shared transaction check.
create table check_record (
  id   varchar(64) primary key,
  note varchar(255) not null
);
