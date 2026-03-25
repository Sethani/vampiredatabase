INSERT INTO site_elements (translation_key, page)
VALUES
    ('visible-boons-subtitle', 'boons'),
    ('no-visible-boons', 'boons'),
    ('boons-load-failed', 'boons'),
    ('guests', 'event-editor'),
    ('event-guests-hint', 'event-editor'),
    ('add-guest', 'event-editor'),
    ('remove-guest', 'event-editor'),
    ('no-guests', 'event-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'visible-boons-subtitle', 'boons', 'Visible boons across the site.'),
        ('EN', 'no-visible-boons', 'boons', 'No visible boons right now.'),
        ('EN', 'boons-load-failed', 'boons', 'Boons could not be loaded.'),
        ('EN', 'guests', 'event-editor', 'Guests'),
        ('EN', 'event-guests-hint', 'event-editor', 'Add visible people as guests for this event.'),
        ('EN', 'add-guest', 'event-editor', 'Add guest'),
        ('EN', 'remove-guest', 'event-editor', 'Remove'),
        ('EN', 'no-guests', 'event-editor', 'No guests selected.'),
        ('NL', 'visible-boons-subtitle', 'boons', 'Zichtbare gunsten op de hele site.'),
        ('NL', 'no-visible-boons', 'boons', 'Er zijn nu geen zichtbare gunsten.'),
        ('NL', 'boons-load-failed', 'boons', 'Gunsten konden niet worden geladen.'),
        ('NL', 'guests', 'event-editor', 'Gasten'),
        ('NL', 'event-guests-hint', 'event-editor', 'Voeg zichtbare personen toe als gasten voor dit evenement.'),
        ('NL', 'add-guest', 'event-editor', 'Gast toevoegen'),
        ('NL', 'remove-guest', 'event-editor', 'Verwijderen'),
        ('NL', 'no-guests', 'event-editor', 'Geen gasten geselecteerd.'),
        ('DE', 'visible-boons-subtitle', 'boons', 'Sichtbare Gefallen auf der gesamten Seite.'),
        ('DE', 'no-visible-boons', 'boons', 'Zurzeit sind keine sichtbaren Gefallen vorhanden.'),
        ('DE', 'boons-load-failed', 'boons', 'Gefallen konnten nicht geladen werden.'),
        ('DE', 'guests', 'event-editor', 'Gaeste'),
        ('DE', 'event-guests-hint', 'event-editor', 'Fuege sichtbare Personen als Gaeste fuer dieses Ereignis hinzu.'),
        ('DE', 'add-guest', 'event-editor', 'Gast hinzufuegen'),
        ('DE', 'remove-guest', 'event-editor', 'Entfernen'),
        ('DE', 'no-guests', 'event-editor', 'Keine Gaeste ausgewaehlt.')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
