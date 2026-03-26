INSERT INTO site_elements (translation_key, page)
VALUES
    ('menu', 'menu')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'menu', 'menu', 'Menu'),
        ('NL', 'menu', 'menu', 'Menu'),
        ('DE', 'menu', 'menu', 'Menue')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
