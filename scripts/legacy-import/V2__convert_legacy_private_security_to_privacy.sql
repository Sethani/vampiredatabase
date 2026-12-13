-- Convert legacy "Private" data security on imported content versions to the real privacy flag.
--
-- This runs in the legacy-import Flyway chain so production imports are corrected in place without
-- creating new versions or metadata rows. That preserves the original metadata.created_by value,
-- which is what current privacy enforcement uses to determine the owner of a private record.

INSERT INTO index_data_security (name)
VALUES ('Court')
ON CONFLICT (name) DO NOTHING;

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE person
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE info
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE tag
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE boon
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE event
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);

WITH private_security AS (
    SELECT id
    FROM index_data_security
    WHERE name = 'Private'
)
UPDATE note
SET privacy_ind = TRUE,
    index_data_security_id = NULL
WHERE index_data_security_id IN (SELECT id FROM private_security);
