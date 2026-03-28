ALTER TABLE index_info
    ADD COLUMN computed_kind TEXT;

INSERT INTO index_info (id, name, index_data_security_id, base_info, computed_kind)
SELECT
    gen_random_uuid(),
    'Points',
    ids.id,
    FALSE,
    'points'
FROM index_data_security ids
WHERE ids.name = 'Utrecht specific'
  AND NOT EXISTS (
      SELECT 1
      FROM index_info ii
      WHERE ii.name = 'Points'
  );
