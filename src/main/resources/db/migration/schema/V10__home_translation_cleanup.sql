INSERT INTO site_elements (translation_key, page)
VALUES
    ('active', 'home'),
    ('no-fields-selected', 'home'),
    ('tag-field', 'home'),
    ('selected-tag', 'home'),
    ('create-person', 'home'),
    ('create-event', 'home')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'active', 'home', 'active'),
        ('EN', 'no-fields-selected', 'home', 'No fields selected.'),
        ('EN', 'tag-field', 'home', 'Tag field'),
        ('EN', 'selected-tag', 'home', 'Selected tag'),
        ('EN', 'create-person', 'home', 'Create person'),
        ('EN', 'create-event', 'home', 'Create event'),
        ('NL', 'active', 'home', 'actief'),
        ('NL', 'no-fields-selected', 'home', 'Geen velden geselecteerd.'),
        ('NL', 'tag-field', 'home', 'Tagveld'),
        ('NL', 'selected-tag', 'home', 'Geselecteerde tag'),
        ('NL', 'create-person', 'home', 'Persoon aanmaken'),
        ('NL', 'create-event', 'home', 'Evenement aanmaken'),
        ('DE', 'active', 'home', 'aktiv'),
        ('DE', 'no-fields-selected', 'home', 'Keine Felder ausgewaehlt.'),
        ('DE', 'tag-field', 'home', 'Tag-Feld'),
        ('DE', 'selected-tag', 'home', 'Ausgewaehlter Tag'),
        ('DE', 'create-person', 'home', 'Person anlegen'),
        ('DE', 'create-event', 'home', 'Ereignis anlegen')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
