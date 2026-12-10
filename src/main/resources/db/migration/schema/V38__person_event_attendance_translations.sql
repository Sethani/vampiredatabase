INSERT INTO site_elements (translation_key, page)
VALUES
    ('events-for-person', 'person'),
    ('edit-attendance', 'person'),
    ('attendance-event', 'person'),
    ('attendance-registered', 'person'),
    ('hospitality-granted', 'person'),
    ('hospitality-denied', 'person'),
    ('hospitality-comment', 'person'),
    ('save-attendance', 'person'),
    ('attendance-host-unchanged', 'person'),
    ('saving-attendance', 'person'),
    ('attendance-saved', 'person'),
    ('attendance-error', 'person'),
    ('select-attendance-event', 'person'),
    ('attendance-load-error', 'person')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, labels.language, labels.translation_record
FROM site_elements se
JOIN (VALUES
    ('EN', 'events-for-person', 'Visible events hosted or attended by this person.'),
    ('NL', 'events-for-person', 'Zichtbare evenementen die deze persoon organiseert of bijwoont.'),
    ('DE', 'events-for-person', 'Sichtbare Veranstaltungen, die diese Person ausrichtet oder besucht.'),
    ('EN', 'edit-attendance', 'Edit attendance'),
    ('NL', 'edit-attendance', 'Deelname bewerken'),
    ('DE', 'edit-attendance', 'Teilnahme bearbeiten'),
    ('EN', 'attendance-event', 'Event'),
    ('NL', 'attendance-event', 'Evenement'),
    ('DE', 'attendance-event', 'Veranstaltung'),
    ('EN', 'attendance-registered', 'Registered as guest'),
    ('NL', 'attendance-registered', 'Aangemeld als gast'),
    ('DE', 'attendance-registered', 'Als Gast angemeldet'),
    ('EN', 'hospitality-granted', 'Hospitality granted'),
    ('NL', 'hospitality-granted', 'Gastvrijheid toegestaan'),
    ('DE', 'hospitality-granted', 'Gastfreundschaft gewährt'),
    ('EN', 'hospitality-denied', 'Hospitality denied'),
    ('NL', 'hospitality-denied', 'Gastvrijheid geweigerd'),
    ('DE', 'hospitality-denied', 'Gastfreundschaft verweigert'),
    ('EN', 'hospitality-comment', 'Hospitality comment'),
    ('NL', 'hospitality-comment', 'Opmerking gastvrijheid'),
    ('DE', 'hospitality-comment', 'Kommentar zur Gastfreundschaft'),
    ('EN', 'save-attendance', 'Save attendance'),
    ('NL', 'save-attendance', 'Deelname opslaan'),
    ('DE', 'save-attendance', 'Teilnahme speichern'),
    ('EN', 'attendance-host-unchanged', 'Attendance changes do not change the event''s host.'),
    ('NL', 'attendance-host-unchanged', 'Deelname wijzigen verandert de organisator niet.'),
    ('DE', 'attendance-host-unchanged', 'Teilnahmeänderungen ändern nicht den Gastgeber.'),
    ('EN', 'saving-attendance', 'Saving attendance...'),
    ('NL', 'saving-attendance', 'Deelname opslaan...'),
    ('DE', 'saving-attendance', 'Teilnahme wird gespeichert...'),
    ('EN', 'attendance-saved', 'Attendance saved.'),
    ('NL', 'attendance-saved', 'Deelname opgeslagen.'),
    ('DE', 'attendance-saved', 'Teilnahme gespeichert.'),
    ('EN', 'attendance-error', 'Attendance could not be saved.'),
    ('NL', 'attendance-error', 'Deelname kon niet worden opgeslagen.'),
    ('DE', 'attendance-error', 'Teilnahme konnte nicht gespeichert werden.'),
    ('EN', 'select-attendance-event', 'Select an event'),
    ('NL', 'select-attendance-event', 'Selecteer een evenement'),
    ('DE', 'select-attendance-event', 'Veranstaltung auswählen'),
    ('EN', 'attendance-load-error', 'Event attendance could not be loaded.'),
    ('NL', 'attendance-load-error', 'Deelname aan evenementen kon niet worden geladen.'),
    ('DE', 'attendance-load-error', 'Veranstaltungsteilnahme konnte nicht geladen werden.')
) AS labels(language, translation_key, translation_record)
ON se.translation_key = labels.translation_key AND se.page = 'person'
ON CONFLICT (site_element_id, "language") DO NOTHING;
