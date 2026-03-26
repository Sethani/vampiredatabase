INSERT INTO site_elements (translation_key, page)
VALUES
    ('per-page', 'home')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'per-page', 'home', 'Per page'),
        ('NL', 'per-page', 'home', 'Per pagina'),
        ('DE', 'per-page', 'home', 'Pro Seite')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
