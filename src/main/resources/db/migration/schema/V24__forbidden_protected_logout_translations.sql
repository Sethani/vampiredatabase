INSERT INTO site_elements (translation_key, page)
VALUES
    ('logout', 'forbidden'),
    ('logout', 'protected')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'logout', 'forbidden', 'Log out'),
        ('NL', 'logout', 'forbidden', 'Uitloggen'),
        ('DE', 'logout', 'forbidden', 'Abmelden'),
        ('EN', 'logout', 'protected', 'Log out'),
        ('NL', 'logout', 'protected', 'Uitloggen'),
        ('DE', 'logout', 'protected', 'Abmelden')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
