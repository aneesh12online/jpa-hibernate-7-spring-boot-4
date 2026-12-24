create sequence author_seq start with 1 increment by 50;
create sequence book_seq start with 1 increment by 50;
create sequence category_seq start with 1 increment by 50;
create sequence review_seq start with 1 increment by 50;
create sequence customer_seq start with 1 increment by 50;
create sequence orders_seq start with 1 increment by 50;
create sequence order_line_seq start with 1 increment by 50;
create sequence payment_seq start with 1 increment by 50;
create sequence account_seq start with 1 increment by 50;
create sequence shift_seq start with 1 increment by 50;
create sequence job_seq start with 1 increment by 50;

create table author (
  id bigint primary key,
  name varchar(120) not null,
  country varchar(60),
  created_at timestamptz not null,
  updated_at timestamptz not null
);
create table book (
  id bigint primary key,
  title varchar(200) not null,
  isbn varchar(20) not null unique,
  price numeric(10,2) not null,
  published_year int not null,
  status varchar(20) not null,
  metadata jsonb,
  author_id bigint not null references author(id),
  version bigint not null default 0,
  created_at timestamptz not null,
  updated_at timestamptz not null
);
create index idx_book_author on book(author_id);
create index idx_book_year on book(published_year);
create table category (
  id bigint primary key,
  name varchar(80) not null unique
);
create table book_category (
  book_id bigint not null references book(id),
  category_id bigint not null references category(id),
  primary key (book_id, category_id)
);
create table review (
  id bigint primary key,
  book_id bigint not null references book(id),
  reviewer varchar(80) not null,
  rating smallint not null,
  comment text,
  deleted boolean not null default false
);
create index idx_review_book on review(book_id);
create table customer (
  id bigint primary key,
  name varchar(120) not null,
  email varchar(160) not null unique,
  street varchar(160),
  city varchar(80),
  postal_code varchar(20)
);
create table orders (
  id bigint primary key,
  customer_id bigint not null references customer(id),
  status varchar(20) not null,
  placed_at timestamptz not null,
  total numeric(12,2) not null
);
create index idx_orders_customer on orders(customer_id);
create table order_line (
  id bigint primary key,
  order_id bigint not null references orders(id),
  book_id bigint not null references book(id),
  quantity int not null,
  unit_price numeric(10,2) not null
);
create index idx_order_line_order on order_line(order_id);
create table stock (
  book_id bigint primary key references book(id),
  quantity int not null,
  version bigint not null default 0
);
create table payment (
  id bigint primary key,
  type varchar(20) not null,
  amount numeric(12,2) not null,
  card_last4 varchar(4),
  iban varchar(34)
);
create table account (
  id bigint primary key,
  owner varchar(80) not null,
  balance numeric(12,2) not null,
  version bigint not null default 0
);
create table shift (
  id bigint primary key,
  doctor varchar(80) not null,
  on_call boolean not null
);
create table job (
  id bigint primary key,
  payload varchar(200) not null,
  status varchar(20) not null,
  claimed_by varchar(60)
);
create table audit_note (
  id bigserial primary key,
  message varchar(200) not null
);
