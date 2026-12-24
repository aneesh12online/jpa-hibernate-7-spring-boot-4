-- Chapter 16: offset paging against keyset paging on 500,000 rows.
-- Run with: psql -U postgres -d bookshop -f scripts/offset-vs-keyset.sql
-- It creates a scratch table, measures, and drops it again.
drop table if exists paging_demo;
create table paging_demo (id bigint primary key, title varchar(100) not null);
insert into paging_demo select g, 'Title ' || g from generate_series(1, 500000) g;
analyze paging_demo;

\echo '--- offset 490000 ---'
explain (analyze, buffers off, timing on, summary on)
select * from paging_demo order by id offset 490000 limit 20;

\echo '--- keyset after id 490000 ---'
explain (analyze, buffers off, timing on, summary on)
select * from paging_demo where id > 490000 order by id limit 20;

drop table paging_demo;
