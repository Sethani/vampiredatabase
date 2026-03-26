INSERT INTO site_elements (translation_key, page)
VALUES ('back', 'menu')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, v.language, v.translation
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'Back'),
        ('NL', 'Terug'),
        ('DE', 'Zurueck')
) AS v(language, translation)
    ON se.translation_key = 'back'
   AND se.page = 'menu'
ON CONFLICT (site_element_id, "language") DO UPDATE
    SET "translationRecord" = EXCLUDED."translationRecord";
