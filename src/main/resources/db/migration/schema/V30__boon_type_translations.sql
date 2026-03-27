CREATE TABLE translations_boon (
    text_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    index_id UUID NOT NULL REFERENCES index_boon (id) ON DELETE CASCADE,
    language_id CHAR(2) NOT NULL REFERENCES index_language (id),
    input TEXT NOT NULL,
    UNIQUE (index_id, language_id)
);

UPDATE index_boon
SET name =
    CASE
        WHEN lower(name) = 'mayor' THEN 'major'
        ELSE lower(name)
    END;

INSERT INTO translations_boon (text_id, index_id, language_id, input)
SELECT gen_random_uuid(), id, 'EN', name
FROM index_boon
ON CONFLICT (index_id, language_id) DO NOTHING;
