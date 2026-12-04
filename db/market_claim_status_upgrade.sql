-- MANUAL migration; do not execute against the production database blindly.
-- Back up the database, use a separate development database first, and inspect:
-- SHOW CREATE TABLE task_claims;
-- Execute only if task_claims exists and its status column still uses the old enum.
-- This does not delete or reset any existing claim records.
ALTER TABLE task_claims MODIFY COLUMN status VARCHAR(20) NOT NULL;
-- Confirm the old CLAIMED rows are preserved and the column is now VARCHAR(20).
-- New nullable submission/review fields are mapped by JPA; review schema changes
-- before applying them to any database with valuable data.
