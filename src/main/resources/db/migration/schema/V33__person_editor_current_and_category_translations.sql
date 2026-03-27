INSERT INTO site_elements (translation_key, page)
VALUES
    ('current', 'person-editor'),
    ('tag-category', 'person-editor'),
    ('select-tag-category', 'person-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'current', 'person-editor', 'Current'),
        ('EN', 'tag-category', 'person-editor', 'Tag category'),
        ('EN', 'select-tag-category', 'person-editor', 'Select a tag category'),
        ('NL', 'current', 'person-editor', 'Huidig'),
        ('NL', 'tag-category', 'person-editor', 'Tagcategorie'),
        ('NL', 'select-tag-category', 'person-editor', 'Selecteer een tagcategorie'),
        ('DE', 'current', 'person-editor', 'Aktuell'),
        ('DE', 'tag-category', 'person-editor', 'Tag-Kategorie'),
        ('DE', 'select-tag-category', 'person-editor', 'Tag-Kategorie auswaehlen')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
