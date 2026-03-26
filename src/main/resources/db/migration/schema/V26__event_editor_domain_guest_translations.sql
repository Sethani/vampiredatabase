INSERT INTO site_elements (translation_key, page)
VALUES
    ('add-domain-guests', 'event-editor'),
    ('adding-domain-guests', 'event-editor'),
    ('domain-guests-added', 'event-editor'),
    ('domain-guests-add-failed', 'event-editor'),
    ('event-domain-required-for-guests', 'event-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'add-domain-guests', 'event-editor', 'Add domain guests'),
        ('EN', 'adding-domain-guests', 'event-editor', 'Adding domain guests...'),
        ('EN', 'domain-guests-added', 'event-editor', 'Domain guests added.'),
        ('EN', 'domain-guests-add-failed', 'event-editor', 'Domain guests could not be added.'),
        ('EN', 'event-domain-required-for-guests', 'event-editor', 'Select a domain before adding domain guests.'),
        ('NL', 'add-domain-guests', 'event-editor', 'Domeingasten toevoegen'),
        ('NL', 'adding-domain-guests', 'event-editor', 'Domeingasten toevoegen...'),
        ('NL', 'domain-guests-added', 'event-editor', 'Domeingasten toegevoegd.'),
        ('NL', 'domain-guests-add-failed', 'event-editor', 'Domeingasten konden niet worden toegevoegd.'),
        ('NL', 'event-domain-required-for-guests', 'event-editor', 'Selecteer eerst een domein voordat je domeingasten toevoegt.'),
        ('DE', 'add-domain-guests', 'event-editor', 'Domaenengaeste hinzufuegen'),
        ('DE', 'adding-domain-guests', 'event-editor', 'Domaenengaeste werden hinzugefuegt...'),
        ('DE', 'domain-guests-added', 'event-editor', 'Domaenengaeste hinzugefuegt.'),
        ('DE', 'domain-guests-add-failed', 'event-editor', 'Domaenengaeste konnten nicht hinzugefuegt werden.'),
        ('DE', 'event-domain-required-for-guests', 'event-editor', 'Waehle zuerst eine Domaene aus, bevor du Domaenengaeste hinzufuegst.')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
