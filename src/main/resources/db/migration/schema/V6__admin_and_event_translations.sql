INSERT INTO site_elements (translation_key, page)
VALUES
    ('admin-users', 'admin-users'),
    ('admin-users-subtitle', 'admin-users'),
    ('admin-users-list-hint', 'admin-users'),
    ('admin-user-editor', 'admin-users'),
    ('admin-user-editor-hint', 'admin-users'),
    ('linked-person-search', 'admin-users'),
    ('linked-person', 'admin-users'),
    ('active-user', 'admin-users'),
    ('permissions', 'admin-users'),
    ('data-security', 'admin-users'),
    ('save-user-access', 'admin-users'),
    ('loading-users', 'admin-users'),
    ('no-users-found', 'admin-users'),
    ('loading-user-access', 'admin-users'),
    ('user-access-load-failed', 'admin-users'),
    ('no-linked-person', 'admin-users'),
    ('saving-user-access', 'admin-users'),
    ('user-access-saved', 'admin-users'),
    ('user-access-save-failed', 'admin-users'),
    ('users', 'admin-users'),
    ('event', 'event'),
    ('event-view-subtitle', 'event'),
    ('event-id-required', 'event'),
    ('loading-event', 'event'),
    ('all-events', 'event'),
    ('no-participants', 'event'),
    ('person-history', 'admin-person-history'),
    ('person-history-subtitle', 'admin-person-history'),
    ('loading-person-history', 'admin-person-history'),
    ('person-history-load-failed', 'admin-person-history'),
    ('current-person', 'admin-person-history'),
    ('older-revision', 'admin-person-history'),
    ('newer-revision', 'admin-person-history'),
    ('rollback-to-this-revision', 'admin-person-history'),
    ('rolling-back-person', 'admin-person-history'),
    ('person-rollback-complete', 'admin-person-history'),
    ('person-rollback-failed', 'admin-person-history'),
    ('edited-at', 'admin-person-history'),
    ('edited-by', 'admin-person-history'),
    ('recent-change-flag', 'admin-person-history'),
    ('person-history', 'person')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'EN', v.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('admin-users', 'admin-users', 'User Access'),
        ('admin-users-subtitle', 'admin-users', 'Link accounts to people and assign permissions or data-security grants.'),
        ('admin-users-list-hint', 'admin-users', 'Choose a user account to edit its access settings.'),
        ('admin-user-editor', 'admin-users', 'Access editor'),
        ('admin-user-editor-hint', 'admin-users', 'Permissions, data security, active state, and linked person are all managed here.'),
        ('linked-person-search', 'admin-users', 'Linked person search'),
        ('linked-person', 'admin-users', 'Linked person'),
        ('active-user', 'admin-users', 'User is active'),
        ('permissions', 'admin-users', 'Permissions'),
        ('data-security', 'admin-users', 'Data security'),
        ('save-user-access', 'admin-users', 'Save access'),
        ('loading-users', 'admin-users', 'Loading users...'),
        ('no-users-found', 'admin-users', 'No users found.'),
        ('loading-user-access', 'admin-users', 'Loading user access...'),
        ('user-access-load-failed', 'admin-users', 'User access could not be loaded.'),
        ('no-linked-person', 'admin-users', 'No linked person'),
        ('saving-user-access', 'admin-users', 'Saving user access...'),
        ('user-access-saved', 'admin-users', 'User access saved.'),
        ('user-access-save-failed', 'admin-users', 'User access could not be saved.'),
        ('users', 'admin-users', 'Users'),
        ('event', 'event', 'Event'),
        ('event-view-subtitle', 'event', 'Visible details for a single event.'),
        ('event-id-required', 'event', 'An event id is required.'),
        ('loading-event', 'event', 'Loading event...'),
        ('all-events', 'event', 'All events'),
        ('no-participants', 'event', 'No visible participants.'),
        ('person-history', 'admin-person-history', 'Person History'),
        ('person-history-subtitle', 'admin-person-history', 'Inspect a historical snapshot and optionally roll back to it.'),
        ('loading-person-history', 'admin-person-history', 'Loading person history...'),
        ('person-history-load-failed', 'admin-person-history', 'Person history could not be loaded.'),
        ('current-person', 'admin-person-history', 'Current person'),
        ('older-revision', 'admin-person-history', 'Older revision'),
        ('newer-revision', 'admin-person-history', 'Newer revision'),
        ('rollback-to-this-revision', 'admin-person-history', 'Rollback to this revision'),
        ('rolling-back-person', 'admin-person-history', 'Rolling back person...'),
        ('person-rollback-complete', 'admin-person-history', 'Person rollback complete.'),
        ('person-rollback-failed', 'admin-person-history', 'Person rollback failed.'),
        ('edited-at', 'admin-person-history', 'Edited at'),
        ('edited-by', 'admin-person-history', 'Edited by'),
        ('recent-change-flag', 'admin-person-history', '(changed)'),
        ('person-history', 'person', 'Person history')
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
        ('admin-users', 'admin-users', 'Gebruikerstoegang'),
        ('admin-users-subtitle', 'admin-users', 'Koppel accounts aan personen en ken rechten of databeveiliging toe.'),
        ('admin-users-list-hint', 'admin-users', 'Kies een gebruikersaccount om de toegang te bewerken.'),
        ('admin-user-editor', 'admin-users', 'Toegangeditor'),
        ('admin-user-editor-hint', 'admin-users', 'Rechten, databeveiliging, actiefstatus en gekoppelde persoon worden hier beheerd.'),
        ('linked-person-search', 'admin-users', 'Zoek gekoppelde persoon'),
        ('linked-person', 'admin-users', 'Gekoppelde persoon'),
        ('active-user', 'admin-users', 'Gebruiker is actief'),
        ('permissions', 'admin-users', 'Rechten'),
        ('data-security', 'admin-users', 'Databeveiliging'),
        ('save-user-access', 'admin-users', 'Toegang opslaan'),
        ('loading-users', 'admin-users', 'Gebruikers laden...'),
        ('no-users-found', 'admin-users', 'Geen gebruikers gevonden.'),
        ('loading-user-access', 'admin-users', 'Gebruikerstoegang laden...'),
        ('user-access-load-failed', 'admin-users', 'Gebruikerstoegang kon niet worden geladen.'),
        ('no-linked-person', 'admin-users', 'Geen gekoppelde persoon'),
        ('saving-user-access', 'admin-users', 'Gebruikerstoegang opslaan...'),
        ('user-access-saved', 'admin-users', 'Gebruikerstoegang opgeslagen.'),
        ('user-access-save-failed', 'admin-users', 'Gebruikerstoegang kon niet worden opgeslagen.'),
        ('users', 'admin-users', 'Gebruikers'),
        ('event', 'event', 'Evenement'),
        ('event-view-subtitle', 'event', 'Zichtbare details van een enkel evenement.'),
        ('event-id-required', 'event', 'Een evenement-id is vereist.'),
        ('loading-event', 'event', 'Evenement laden...'),
        ('all-events', 'event', 'Alle evenementen'),
        ('no-participants', 'event', 'Geen zichtbare deelnemers.'),
        ('person-history', 'admin-person-history', 'Persoonshistorie'),
        ('person-history-subtitle', 'admin-person-history', 'Bekijk een historisch moment en zet er desgewenst naar terug.'),
        ('loading-person-history', 'admin-person-history', 'Persoonshistorie laden...'),
        ('person-history-load-failed', 'admin-person-history', 'Persoonshistorie kon niet worden geladen.'),
        ('current-person', 'admin-person-history', 'Huidige persoon'),
        ('older-revision', 'admin-person-history', 'Oudere revisie'),
        ('newer-revision', 'admin-person-history', 'Nieuwere revisie'),
        ('rollback-to-this-revision', 'admin-person-history', 'Naar deze revisie terugzetten'),
        ('rolling-back-person', 'admin-person-history', 'Persoon terugzetten...'),
        ('person-rollback-complete', 'admin-person-history', 'Persoon is teruggezet.'),
        ('person-rollback-failed', 'admin-person-history', 'Persoon terugzetten mislukt.'),
        ('edited-at', 'admin-person-history', 'Bewerkt op'),
        ('edited-by', 'admin-person-history', 'Bewerkt door'),
        ('recent-change-flag', 'admin-person-history', '(gewijzigd)'),
        ('person-history', 'person', 'Persoonshistorie')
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
        ('admin-users', 'admin-users', 'Benutzerzugriff'),
        ('admin-users-subtitle', 'admin-users', 'Konten mit Personen verknüpfen und Berechtigungen oder Datensicherheitsfreigaben vergeben.'),
        ('admin-users-list-hint', 'admin-users', 'Wähle ein Benutzerkonto, um dessen Zugriff zu bearbeiten.'),
        ('admin-user-editor', 'admin-users', 'Zugriffseditor'),
        ('admin-user-editor-hint', 'admin-users', 'Berechtigungen, Datensicherheit, Aktivstatus und verknüpfte Person werden hier verwaltet.'),
        ('linked-person-search', 'admin-users', 'Verknüpfte Person suchen'),
        ('linked-person', 'admin-users', 'Verknüpfte Person'),
        ('active-user', 'admin-users', 'Benutzer ist aktiv'),
        ('permissions', 'admin-users', 'Berechtigungen'),
        ('data-security', 'admin-users', 'Datensicherheit'),
        ('save-user-access', 'admin-users', 'Zugriff speichern'),
        ('loading-users', 'admin-users', 'Benutzer werden geladen...'),
        ('no-users-found', 'admin-users', 'Keine Benutzer gefunden.'),
        ('loading-user-access', 'admin-users', 'Benutzerzugriff wird geladen...'),
        ('user-access-load-failed', 'admin-users', 'Benutzerzugriff konnte nicht geladen werden.'),
        ('no-linked-person', 'admin-users', 'Keine verknüpfte Person'),
        ('saving-user-access', 'admin-users', 'Benutzerzugriff wird gespeichert...'),
        ('user-access-saved', 'admin-users', 'Benutzerzugriff gespeichert.'),
        ('user-access-save-failed', 'admin-users', 'Benutzerzugriff konnte nicht gespeichert werden.'),
        ('users', 'admin-users', 'Benutzer'),
        ('event', 'event', 'Ereignis'),
        ('event-view-subtitle', 'event', 'Sichtbare Details zu einem einzelnen Ereignis.'),
        ('event-id-required', 'event', 'Eine Ereignis-ID ist erforderlich.'),
        ('loading-event', 'event', 'Ereignis wird geladen...'),
        ('all-events', 'event', 'Alle Ereignisse'),
        ('no-participants', 'event', 'Keine sichtbaren Teilnehmer.'),
        ('person-history', 'admin-person-history', 'Personenhistorie'),
        ('person-history-subtitle', 'admin-person-history', 'Einen historischen Stand ansehen und bei Bedarf darauf zurücksetzen.'),
        ('loading-person-history', 'admin-person-history', 'Personenhistorie wird geladen...'),
        ('person-history-load-failed', 'admin-person-history', 'Personenhistorie konnte nicht geladen werden.'),
        ('current-person', 'admin-person-history', 'Aktuelle Person'),
        ('older-revision', 'admin-person-history', 'Ältere Revision'),
        ('newer-revision', 'admin-person-history', 'Neuere Revision'),
        ('rollback-to-this-revision', 'admin-person-history', 'Auf diese Revision zurücksetzen'),
        ('rolling-back-person', 'admin-person-history', 'Person wird zurückgesetzt...'),
        ('person-rollback-complete', 'admin-person-history', 'Person wurde zurückgesetzt.'),
        ('person-rollback-failed', 'admin-person-history', 'Zurücksetzen der Person fehlgeschlagen.'),
        ('edited-at', 'admin-person-history', 'Bearbeitet am'),
        ('edited-by', 'admin-person-history', 'Bearbeitet von'),
        ('recent-change-flag', 'admin-person-history', '(geändert)'),
        ('person-history', 'person', 'Personenhistorie')
) AS v(translation_key, page, translationRecord)
ON se.translation_key = v.translation_key
AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
