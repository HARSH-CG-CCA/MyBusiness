create table if not exists organizations (
  id varchar(20) primary key, name varchar(100) not null,
  signatory varchar(254) not null, active boolean not null default false
);
create table if not exists registrations (
  id bigint generated always as identity primary key,
  org varchar(20) not null references organizations(id),
  email varchar(254) not null, name varchar(100) not null, status varchar(20) not null
);
create table if not exists profiles (
  id bigint generated always as identity primary key,
  org varchar(20) not null references organizations(id),
  email varchar(254) not null, name varchar(100) not null,
  roles varchar(200) not null, sites varchar(200) not null,
  products varchar(200) not null, apps varchar(200) not null,
  unique(org,email)
);
create table if not exists invitations (
  id bigint generated always as identity primary key,
  org varchar(20) not null references organizations(id),
  email varchar(254) not null, name varchar(100) not null,
  roles varchar(200) not null, sites varchar(200) not null,
  products varchar(200) not null, apps varchar(200) not null,
  status varchar(20) not null, expires bigint not null
);
create table if not exists events (
  id bigint generated always as identity primary key,
  org varchar(20) not null, actor varchar(254) not null,
  detail varchar(400) not null, created timestamp with time zone default current_timestamp
);
create table if not exists business_records (
  id bigint generated always as identity primary key,
  org varchar(20) not null references organizations(id),
  app varchar(30) not null, site varchar(50) not null, product varchar(50) not null,
  description varchar(100) not null, amount integer not null, status varchar(30) not null,
  created timestamp with time zone not null default current_timestamp
);
create table if not exists sample_batches (
  batch varchar(50) primary key, installed timestamp with time zone default current_timestamp
);
create index if not exists services_by_group on business_records(org,app,id);
create index if not exists inbox_by_email on invitations(email,id);
create index if not exists invitations_by_group on invitations(org,status);
create index if not exists history_by_group on events(org,id);
create index if not exists memberships_by_user on profiles(email,org);
