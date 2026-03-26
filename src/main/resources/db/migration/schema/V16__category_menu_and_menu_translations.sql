ALTER TABLE index_category
    ADD COLUMN IF NOT EXISTS menu BOOLEAN NOT NULL DEFAULT TRUE;

INSERT INTO site_elements (translation_key, page)
VALUES
    ('categories', 'menu'),
    ('users', 'menu'),
    ('create-person', 'menu'),
    ('create-event', 'menu'),
    ('create-boon', 'menu')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, v.language, v.translation
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'categories', 'Categories'),
        ('EN', 'users', 'Users'),
        ('EN', 'create-person', 'Create Person'),
        ('EN', 'create-event', 'Create Event'),
        ('EN', 'create-boon', 'Create Boon'),
        ('NL', 'categories', 'Categorieen'),
        ('NL', 'users', 'Gebruikers'),
        ('NL', 'create-person', 'Persoon aanmaken'),
        ('NL', 'create-event', 'Evenement aanmaken'),
        ('NL', 'create-boon', 'Gunst aanmaken'),
        ('DE', 'categories', 'Kategorien'),
        ('DE', 'users', 'Benutzer'),
        ('DE', 'create-person', 'Person anlegen'),
        ('DE', 'create-event', 'Ereignis anlegen'),
        ('DE', 'create-boon', 'Gefallen anlegen')
) AS v(language, translation_key, translation)
    ON se.translation_key = v.translation_key
   AND se.page = 'menu'
ON CONFLICT (site_element_id, "language") DO UPDATE
    SET "translationRecord" = EXCLUDED."translationRecord";
