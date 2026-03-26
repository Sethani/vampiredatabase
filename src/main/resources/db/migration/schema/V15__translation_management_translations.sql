INSERT INTO site_elements (translation_key, page)
VALUES
    ('developer', 'menu'),
    ('translations', 'menu'),
    ('translation-management', 'admin-translations'),
    ('translation-management-subtitle', 'admin-translations'),
    ('translation-management-hint', 'admin-translations'),
    ('filter-translations', 'admin-translations'),
    ('filter-translations-placeholder', 'admin-translations'),
    ('save-all', 'admin-translations'),
    ('language-columns-hint', 'admin-translations'),
    ('system-name', 'admin-translations'),
    ('translations-loaded', 'admin-translations'),
    ('saving-row', 'admin-translations'),
    ('saving-all', 'admin-translations'),
    ('row-saved', 'admin-translations'),
    ('all-saved', 'admin-translations'),
    ('translations-load-failed', 'admin-translations'),
    ('translations-save-failed', 'admin-translations'),
    ('translations-save-all-failed', 'admin-translations'),
    ('no-translations-found', 'admin-translations')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'developer', 'menu', 'Developer'),
        ('EN', 'translations', 'menu', 'Translations'),
        ('EN', 'translation-management', 'admin-translations', 'Translation Management'),
        ('EN', 'translation-management-subtitle', 'admin-translations', 'Edit all UI translations in one sorted grid, grouped by page and keyed by system name.'),
        ('EN', 'translation-management-hint', 'admin-translations', 'Rows are ordered by page and then system name. Save individual rows or submit all unsaved changes at once.'),
        ('EN', 'filter-translations', 'admin-translations', 'Filter translations'),
        ('EN', 'filter-translations-placeholder', 'admin-translations', 'Filter by page or system name'),
        ('EN', 'save-all', 'admin-translations', 'Save All'),
        ('EN', 'language-columns-hint', 'admin-translations', 'Each language column shows the current stored translation. Edited cells stay highlighted until saved.'),
        ('EN', 'system-name', 'admin-translations', 'System name'),
        ('EN', 'translations-loaded', 'admin-translations', '{count} translation rows loaded.'),
        ('EN', 'saving-row', 'admin-translations', 'Saving...'),
        ('EN', 'saving-all', 'admin-translations', 'Saving all changes...'),
        ('EN', 'row-saved', 'admin-translations', 'Translation row saved.'),
        ('EN', 'all-saved', 'admin-translations', 'All translation changes saved.'),
        ('EN', 'translations-load-failed', 'admin-translations', 'Translations could not be loaded.'),
        ('EN', 'translations-save-failed', 'admin-translations', 'Translations could not be saved.'),
        ('EN', 'translations-save-all-failed', 'admin-translations', 'Unsaved translations could not be saved.'),
        ('EN', 'no-translations-found', 'admin-translations', 'No translations match the current filter.'),

        ('NL', 'developer', 'menu', 'Ontwikkelaar'),
        ('NL', 'translations', 'menu', 'Vertalingen'),
        ('NL', 'translation-management', 'admin-translations', 'Vertaalbeheer'),
        ('NL', 'translation-management-subtitle', 'admin-translations', 'Bewerk alle interfacevertalingen in een gesorteerd overzicht, gegroepeerd op pagina en systeemsleutel.'),
        ('NL', 'translation-management-hint', 'admin-translations', 'Rijen zijn gesorteerd op pagina en daarna op systeemnaam. Sla losse rijen op of verstuur alle niet-opgeslagen wijzigingen tegelijk.'),
        ('NL', 'filter-translations', 'admin-translations', 'Vertalingen filteren'),
        ('NL', 'filter-translations-placeholder', 'admin-translations', 'Filter op pagina of systeemnaam'),
        ('NL', 'save-all', 'admin-translations', 'Alles opslaan'),
        ('NL', 'language-columns-hint', 'admin-translations', 'Elke taalkolom toont de huidige opgeslagen vertaling. Bewerkte velden blijven gemarkeerd totdat ze zijn opgeslagen.'),
        ('NL', 'system-name', 'admin-translations', 'Systeemnaam'),
        ('NL', 'translations-loaded', 'admin-translations', '{count} vertaalsleutels geladen.'),
        ('NL', 'saving-row', 'admin-translations', 'Opslaan...'),
        ('NL', 'saving-all', 'admin-translations', 'Alle wijzigingen opslaan...'),
        ('NL', 'row-saved', 'admin-translations', 'Vertaalrij opgeslagen.'),
        ('NL', 'all-saved', 'admin-translations', 'Alle vertaalwijzigingen opgeslagen.'),
        ('NL', 'translations-load-failed', 'admin-translations', 'Vertalingen konden niet worden geladen.'),
        ('NL', 'translations-save-failed', 'admin-translations', 'Vertalingen konden niet worden opgeslagen.'),
        ('NL', 'translations-save-all-failed', 'admin-translations', 'Niet-opgeslagen vertalingen konden niet worden opgeslagen.'),
        ('NL', 'no-translations-found', 'admin-translations', 'Geen vertalingen gevonden voor het huidige filter.'),

        ('DE', 'developer', 'menu', 'Entwickler'),
        ('DE', 'translations', 'menu', 'Uebersetzungen'),
        ('DE', 'translation-management', 'admin-translations', 'Uebersetzungsverwaltung'),
        ('DE', 'translation-management-subtitle', 'admin-translations', 'Bearbeite alle Oberflaechenuebersetzungen in einer sortierten Uebersicht, gruppiert nach Seite und Systemschluessel.'),
        ('DE', 'translation-management-hint', 'admin-translations', 'Zeilen sind nach Seite und danach nach Systemname sortiert. Speichere einzelne Zeilen oder sende alle ungespeicherten Aenderungen auf einmal.'),
        ('DE', 'filter-translations', 'admin-translations', 'Uebersetzungen filtern'),
        ('DE', 'filter-translations-placeholder', 'admin-translations', 'Nach Seite oder Systemname filtern'),
        ('DE', 'save-all', 'admin-translations', 'Alles speichern'),
        ('DE', 'language-columns-hint', 'admin-translations', 'Jede Sprachspalte zeigt die aktuell gespeicherte Uebersetzung. Bearbeitete Felder bleiben markiert, bis sie gespeichert wurden.'),
        ('DE', 'system-name', 'admin-translations', 'Systemname'),
        ('DE', 'translations-loaded', 'admin-translations', '{count} Uebersetzungszeilen geladen.'),
        ('DE', 'saving-row', 'admin-translations', 'Speichern...'),
        ('DE', 'saving-all', 'admin-translations', 'Alle Aenderungen speichern...'),
        ('DE', 'row-saved', 'admin-translations', 'Uebersetzungszeile gespeichert.'),
        ('DE', 'all-saved', 'admin-translations', 'Alle Uebersetzungsaenderungen gespeichert.'),
        ('DE', 'translations-load-failed', 'admin-translations', 'Uebersetzungen konnten nicht geladen werden.'),
        ('DE', 'translations-save-failed', 'admin-translations', 'Uebersetzungen konnten nicht gespeichert werden.'),
        ('DE', 'translations-save-all-failed', 'admin-translations', 'Ungespeicherte Uebersetzungen konnten nicht gespeichert werden.'),
        ('DE', 'no-translations-found', 'admin-translations', 'Keine Uebersetzungen fuer den aktuellen Filter gefunden.')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
