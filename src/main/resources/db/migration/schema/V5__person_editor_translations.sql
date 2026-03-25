INSERT INTO site_elements (translation_key, page)
VALUES
    ('person-editor', 'person-editor'),
    ('person-editor-subtitle', 'person-editor'),
    ('person-editor-create-subtitle', 'person-editor'),
    ('person-editor-edit-subtitle', 'person-editor'),
    ('information', 'person-editor'),
    ('tags', 'person-editor'),
    ('person-editor-info-hint', 'person-editor'),
    ('person-editor-tag-hint', 'person-editor'),
    ('add-info-row', 'person-editor'),
    ('add-tag-row', 'person-editor'),
    ('person-settings', 'person-editor'),
    ('person-settings-hint', 'person-editor'),
    ('person-security', 'person-editor'),
    ('person-private', 'person-editor'),
    ('person-save-hint', 'person-editor'),
    ('save-person', 'person-editor'),
    ('saving-person', 'person-editor'),
    ('person-save-failed', 'person-editor'),
    ('loading-person-editor', 'person-editor'),
    ('person-editor-load-failed', 'person-editor'),
    ('info-type', 'person-editor'),
    ('select-info-type', 'person-editor'),
    ('field-security', 'person-editor'),
    ('field-private', 'person-editor'),
    ('select-tag', 'person-editor'),
    ('tag-points-to-tag', 'person-editor'),
    ('target-tag-index', 'person-editor'),
    ('no-related-tag-index', 'person-editor'),
    ('tag-points-to-person', 'person-editor'),
    ('selected-person', 'person-editor'),
    ('no-related-person-selected', 'person-editor'),
    ('target-person', 'person-editor'),
    ('search-person', 'person-editor'),
    ('clear', 'person-editor'),
    ('matches', 'person-editor'),
    ('standard-access', 'person-editor'),
    ('no-info-fields-yet', 'person-editor'),
    ('no-tags-yet', 'person-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'EN', v.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('person-editor', 'person-editor', 'Person Editor'),
        ('person-editor-subtitle', 'person-editor', 'Create or edit a person and their information.'),
        ('person-editor-create-subtitle', 'person-editor', 'Create a new person and fill in the initial data.'),
        ('person-editor-edit-subtitle', 'person-editor', 'Editing the current person and its fields.'),
        ('information', 'person-editor', 'Information'),
        ('tags', 'person-editor', 'Tags'),
        ('person-editor-info-hint', 'person-editor', 'These rows become versioned info fields on the person.'),
        ('person-editor-tag-hint', 'person-editor', 'Tag relations can point to another tag or another person.'),
        ('add-info-row', 'person-editor', 'Add Info'),
        ('add-tag-row', 'person-editor', 'Add Tag'),
        ('person-settings', 'person-editor', 'Person Settings'),
        ('person-settings-hint', 'person-editor', 'These controls affect the person record itself.'),
        ('person-security', 'person-editor', 'Person security'),
        ('person-private', 'person-editor', 'Private person record'),
        ('person-save-hint', 'person-editor', 'Saving writes one new historical person edit.'),
        ('save-person', 'person-editor', 'Save Person'),
        ('saving-person', 'person-editor', 'Saving person...'),
        ('person-save-failed', 'person-editor', 'Person could not be saved.'),
        ('loading-person-editor', 'person-editor', 'Loading person editor...'),
        ('person-editor-load-failed', 'person-editor', 'Person could not be loaded for editing.'),
        ('info-type', 'person-editor', 'Info type'),
        ('select-info-type', 'person-editor', 'Select an info type'),
        ('field-security', 'person-editor', 'Field security'),
        ('field-private', 'person-editor', 'Private field'),
        ('select-tag', 'person-editor', 'Select a tag'),
        ('tag-points-to-tag', 'person-editor', 'This tag points to another tag index.'),
        ('target-tag-index', 'person-editor', 'Target tag index'),
        ('no-related-tag-index', 'person-editor', 'No related tag index'),
        ('tag-points-to-person', 'person-editor', 'This tag points to another person through a related tag.'),
        ('selected-person', 'person-editor', 'Selected person'),
        ('no-related-person-selected', 'person-editor', 'No related person selected.'),
        ('target-person', 'person-editor', 'Target person'),
        ('search-person', 'person-editor', 'Search person'),
        ('clear', 'person-editor', 'Clear'),
        ('matches', 'person-editor', 'Matches'),
        ('standard-access', 'person-editor', 'Standard access'),
        ('no-info-fields-yet', 'person-editor', 'No info fields yet.'),
        ('no-tags-yet', 'person-editor', 'No tags yet.')
) AS v(translation_key, page, translationRecord)
ON se.translation_key = v.translation_key
AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'NL', v.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('person-editor', 'person-editor', 'Persooneditor'),
        ('person-editor-subtitle', 'person-editor', 'Maak of bewerk een persoon en diens informatie.'),
        ('person-editor-create-subtitle', 'person-editor', 'Maak een nieuwe persoon en vul de eerste gegevens in.'),
        ('person-editor-edit-subtitle', 'person-editor', 'De huidige persoon en diens velden worden bewerkt.'),
        ('information', 'person-editor', 'Informatie'),
        ('tags', 'person-editor', 'Tags'),
        ('person-editor-info-hint', 'person-editor', 'Deze rijen worden versiebeheer-info op de persoon.'),
        ('person-editor-tag-hint', 'person-editor', 'Tagrelaties kunnen naar een andere tag of een andere persoon wijzen.'),
        ('add-info-row', 'person-editor', 'Info toevoegen'),
        ('add-tag-row', 'person-editor', 'Tag toevoegen'),
        ('person-settings', 'person-editor', 'Persoonsinstellingen'),
        ('person-settings-hint', 'person-editor', 'Deze instellingen gelden voor het persoonsrecord zelf.'),
        ('person-security', 'person-editor', 'Persoonsbeveiliging'),
        ('person-private', 'person-editor', 'Privé persoonsrecord'),
        ('person-save-hint', 'person-editor', 'Opslaan schrijft één nieuwe historische persoonsbewerking.'),
        ('save-person', 'person-editor', 'Persoon opslaan'),
        ('saving-person', 'person-editor', 'Persoon opslaan...'),
        ('person-save-failed', 'person-editor', 'Persoon kon niet worden opgeslagen.'),
        ('loading-person-editor', 'person-editor', 'Persooneditor laden...'),
        ('person-editor-load-failed', 'person-editor', 'Persoon kon niet worden geladen om te bewerken.'),
        ('info-type', 'person-editor', 'Infotype'),
        ('select-info-type', 'person-editor', 'Selecteer een infotype'),
        ('field-security', 'person-editor', 'Veldbeveiliging'),
        ('field-private', 'person-editor', 'Privé veld'),
        ('select-tag', 'person-editor', 'Selecteer een tag'),
        ('tag-points-to-tag', 'person-editor', 'Deze tag wijst naar een andere tagindex.'),
        ('target-tag-index', 'person-editor', 'Doeltagindex'),
        ('no-related-tag-index', 'person-editor', 'Geen gerelateerde tagindex'),
        ('tag-points-to-person', 'person-editor', 'Deze tag wijst via een gerelateerde tag naar een andere persoon.'),
        ('selected-person', 'person-editor', 'Geselecteerde persoon'),
        ('no-related-person-selected', 'person-editor', 'Geen gerelateerde persoon geselecteerd.'),
        ('target-person', 'person-editor', 'Doelpersoon'),
        ('search-person', 'person-editor', 'Persoon zoeken'),
        ('clear', 'person-editor', 'Wissen'),
        ('matches', 'person-editor', 'Matches'),
        ('standard-access', 'person-editor', 'Standaard toegang'),
        ('no-info-fields-yet', 'person-editor', 'Nog geen infovelden.'),
        ('no-tags-yet', 'person-editor', 'Nog geen tags.')
) AS v(translation_key, page, translationRecord)
ON se.translation_key = v.translation_key
AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'DE', v.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('person-editor', 'person-editor', 'Personeneditor'),
        ('person-editor-subtitle', 'person-editor', 'Erstelle oder bearbeite eine Person und ihre Informationen.'),
        ('person-editor-create-subtitle', 'person-editor', 'Erstelle eine neue Person und fülle die ersten Daten aus.'),
        ('person-editor-edit-subtitle', 'person-editor', 'Die aktuelle Person und ihre Felder werden bearbeitet.'),
        ('information', 'person-editor', 'Informationen'),
        ('tags', 'person-editor', 'Tags'),
        ('person-editor-info-hint', 'person-editor', 'Diese Zeilen werden zu versionierten Infofeldern der Person.'),
        ('person-editor-tag-hint', 'person-editor', 'Tag-Beziehungen können auf ein anderes Tag oder eine andere Person zeigen.'),
        ('add-info-row', 'person-editor', 'Info hinzufügen'),
        ('add-tag-row', 'person-editor', 'Tag hinzufügen'),
        ('person-settings', 'person-editor', 'Personeneinstellungen'),
        ('person-settings-hint', 'person-editor', 'Diese Einstellungen betreffen den Personeneintrag selbst.'),
        ('person-security', 'person-editor', 'Personensicherheit'),
        ('person-private', 'person-editor', 'Privater Personeneintrag'),
        ('person-save-hint', 'person-editor', 'Speichern schreibt eine neue historische Personenänderung.'),
        ('save-person', 'person-editor', 'Person speichern'),
        ('saving-person', 'person-editor', 'Person wird gespeichert...'),
        ('person-save-failed', 'person-editor', 'Person konnte nicht gespeichert werden.'),
        ('loading-person-editor', 'person-editor', 'Personeneditor wird geladen...'),
        ('person-editor-load-failed', 'person-editor', 'Person konnte nicht zum Bearbeiten geladen werden.'),
        ('info-type', 'person-editor', 'Infotyp'),
        ('select-info-type', 'person-editor', 'Infotyp auswählen'),
        ('field-security', 'person-editor', 'Feldsicherheit'),
        ('field-private', 'person-editor', 'Privates Feld'),
        ('select-tag', 'person-editor', 'Tag auswählen'),
        ('tag-points-to-tag', 'person-editor', 'Dieses Tag verweist auf einen anderen Tag-Index.'),
        ('target-tag-index', 'person-editor', 'Ziel-Tag-Index'),
        ('no-related-tag-index', 'person-editor', 'Kein verknüpfter Tag-Index'),
        ('tag-points-to-person', 'person-editor', 'Dieses Tag verweist über ein verknüpftes Tag auf eine andere Person.'),
        ('selected-person', 'person-editor', 'Ausgewählte Person'),
        ('no-related-person-selected', 'person-editor', 'Keine verknüpfte Person ausgewählt.'),
        ('target-person', 'person-editor', 'Zielperson'),
        ('search-person', 'person-editor', 'Person suchen'),
        ('clear', 'person-editor', 'Leeren'),
        ('matches', 'person-editor', 'Treffer'),
        ('standard-access', 'person-editor', 'Standardzugriff'),
        ('no-info-fields-yet', 'person-editor', 'Noch keine Infofelder.'),
        ('no-tags-yet', 'person-editor', 'Noch keine Tags.')
) AS v(translation_key, page, translationRecord)
ON se.translation_key = v.translation_key
AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
