-- Expand step: add a constraint that existing data already satisfies.
alter table review add constraint chk_review_rating check (rating between 1 and 5);
