ALTER TABLE users
    ADD COLUMN IF NOT EXISTS stylesheet TEXT NOT NULL DEFAULT 'business';

UPDATE users
SET stylesheet = 'business'
WHERE stylesheet IS NULL
   OR btrim(stylesheet) = '';
