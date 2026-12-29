-- DEVELOPMENT / TEST DATABASES ONLY. DELETES EVERY TABLE AND ROW.
-- Never part of Flyway or application startup. Run by hand, naming the database:
--   psql -U postgres -d acadsight_test -f docs/db/reset-dev-database.sql
-- Flyway rebuilds the schema on the next application or test start.
\set ON_ERROR_STOP on
SELECT current_database() IN ('acadsight', 'acadsight_test', 'acadsight_dev') AS safe \gset
\if :safe
  DROP SCHEMA public CASCADE;
  CREATE SCHEMA public;
\else
  \echo 'Refusing to reset: not a known development database.'
\endif
