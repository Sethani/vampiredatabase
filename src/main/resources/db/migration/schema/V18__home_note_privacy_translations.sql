INSERT INTO site_elements (translation_key, page)
VALUES
    ('private-note', 'home'),
    ('public-note', 'home'),
    ('private-to-creator', 'home')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'private-note', 'home', 'Private'),
        ('EN', 'public-note', 'home', 'Public'),
        ('EN', 'private-to-creator', 'home', 'Private to creator'),

        ('NL', 'private-note', 'home', 'Privé'),
        ('NL', 'public-note', 'home', 'Publiek'),
        ('NL', 'private-to-creator', 'home', 'Privé voor maker'),

        ('DE', 'private-note', 'home', 'Privat'),
        ('DE', 'public-note', 'home', 'Oeffentlich'),
        ('DE', 'private-to-creator', 'home', 'Privat fuer Ersteller')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
