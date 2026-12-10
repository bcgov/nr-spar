-- =============================================================================
-- V53: Free-text search column for the seedlot tables
--
-- Backs the single search box on My Seedlots / Review Seedlots. The search
-- endpoint exposes it as the filter field "q" (operator CONTAINS), which runs
--     search_text LIKE '%<word>%'
-- once per typed word (the word is lowercased by the search engine).
--
--   1. Enable pg_trgm (trusted extension since PG13; same pattern as postgis in V31)
--   2. Add search_text as a STORED generated column: Postgres fills it for
--      existing rows during this migration and keeps it current on every
--      insert/update. The application never writes it.
--   3. Trigram index on the plain search_text column. The column is already
--      lowercase, so the search field "q" is declared with lowercaseColumn in
--      SeedlotSearchSchemaConfig and CONTAINS does not wrap it in lower().
--      The index expression must match the generated predicate exactly, or the
--      index is not used: keep the two in step.
--
-- What is in search_text (values from the seedlot row only, so no triggers):
--   seedlot number, species code, status code, class label ("a-class"),
--   applicant client number, applicant location code, declared user id.
--
-- Deliberately NOT in search_text:
--   - status description: matched at query time via the "statusDescription"
--     field (join to seedlot_status_list), so renamed descriptions just work
--   - species names: live in Oracle; the frontend turns matching names into
--     a "species IN (...)" criterion
--   - agency names: live in the Forest Client API (not searchable today either)
--   - dates: generated columns only allow immutable expressions, and the UI's
--     formatted dates cannot be reproduced immutably
--
-- The class label mirrors covertRawToDisplayObj in frontend/src/utils/SeedlotUtils.ts
-- ("<code>-class"). Keep the two in step.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pg_trgm;

ALTER TABLE spar.seedlot
  ADD COLUMN search_text text
  GENERATED ALWAYS AS (
    lower(
      coalesce(seedlot_number, '')                 || ' ' ||
      coalesce(vegetation_code, '')                || ' ' ||
      coalesce(seedlot_status_code, '')            || ' ' ||
      coalesce(genetic_class_code || '-class', '') || ' ' ||
      coalesce(applicant_client_number, '')        || ' ' ||
      coalesce(applicant_locn_code, '')            || ' ' ||
      coalesce(declared_userid, '')
    )
  ) STORED;

COMMENT ON COLUMN spar.seedlot.search_text IS
  'Generated free-text search value for the seedlot search box; see V53. Never written by the application.';

CREATE INDEX idx_seedlot_search_text_trgm
  ON spar.seedlot USING gin (search_text gin_trgm_ops);
