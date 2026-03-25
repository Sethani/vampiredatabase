INSERT INTO index_info (name, index_data_security_id, view_order, base_info)
SELECT 'middle_name', NULL, 2, TRUE
WHERE NOT EXISTS (
    SELECT 1
    FROM index_info
    WHERE name = 'middle_name'
);

UPDATE index_info
SET view_order = view_order + 1
WHERE name IN ('last_name', 'note', 'email_address', 'phone_number', 'appearance', 'alias', 'skills')
  AND EXISTS (
      SELECT 1
      FROM index_info
      WHERE name = 'middle_name'
  )
  AND view_order < 9;

INSERT INTO translations_info (index_id, language_id, input)
SELECT ii.id, lang.language_id, lang.input
FROM index_info ii
JOIN (
    VALUES
        ('EN', 'Middle name'),
        ('NL', 'Tussenvoegsel'),
        ('DE', 'Zweiter Vorname')
) AS lang(language_id, input)
  ON ii.name = 'middle_name'
ON CONFLICT (index_id, language_id) DO UPDATE
SET input = EXCLUDED.input;
