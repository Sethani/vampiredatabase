INSERT INTO site_elements (translation_key, page)
VALUES
    ('remove-person', 'person-editor'),
    ('remove-person-confirmation', 'person-editor'),
    ('removing-person', 'person-editor'),
    ('person-remove-failed', 'person-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'remove-person', 'person-editor', 'Remove person'),
        ('EN', 'remove-person-confirmation', 'person-editor', 'Remove this person? This also closes their current infos, tags, and dependent relation tags.'),
        ('EN', 'removing-person', 'person-editor', 'Removing person...'),
        ('EN', 'person-remove-failed', 'person-editor', 'Person could not be removed.'),
        ('NL', 'remove-person', 'person-editor', 'Persoon verwijderen'),
        ('NL', 'remove-person-confirmation', 'person-editor', 'Deze persoon verwijderen? Dit sluit ook de huidige info, tags en afhankelijke relatietags.'),
        ('NL', 'removing-person', 'person-editor', 'Persoon verwijderen...'),
        ('NL', 'person-remove-failed', 'person-editor', 'Persoon kon niet worden verwijderd.'),
        ('DE', 'remove-person', 'person-editor', 'Person loeschen'),
        ('DE', 'remove-person-confirmation', 'person-editor', 'Diese Person loeschen? Dadurch werden auch aktuelle Infos, Tags und abhaengige Beziehungstags geschlossen.'),
        ('DE', 'removing-person', 'person-editor', 'Person wird geloescht...'),
        ('DE', 'person-remove-failed', 'person-editor', 'Person konnte nicht geloescht werden.')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
