INSERT INTO site_elements (translation_key, page)
VALUES
    ('delete-user', 'admin-users'),
    ('delete-user-confirmation', 'admin-users'),
    ('deleting-user', 'admin-users'),
    ('user-deleted', 'admin-users'),
    ('user-delete-failed', 'admin-users')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'delete-user', 'admin-users', 'Delete user'),
        ('EN', 'delete-user-confirmation', 'admin-users', 'Delete this user account?'),
        ('EN', 'deleting-user', 'admin-users', 'Deleting user...'),
        ('EN', 'user-deleted', 'admin-users', 'User deleted.'),
        ('EN', 'user-delete-failed', 'admin-users', 'User could not be deleted.'),
        ('NL', 'delete-user', 'admin-users', 'Gebruiker verwijderen'),
        ('NL', 'delete-user-confirmation', 'admin-users', 'Dit gebruikersaccount verwijderen?'),
        ('NL', 'deleting-user', 'admin-users', 'Gebruiker verwijderen...'),
        ('NL', 'user-deleted', 'admin-users', 'Gebruiker verwijderd.'),
        ('NL', 'user-delete-failed', 'admin-users', 'Gebruiker kon niet worden verwijderd.'),
        ('DE', 'delete-user', 'admin-users', 'Benutzer loeschen'),
        ('DE', 'delete-user-confirmation', 'admin-users', 'Dieses Benutzerkonto loeschen?'),
        ('DE', 'deleting-user', 'admin-users', 'Benutzer wird geloescht...'),
        ('DE', 'user-deleted', 'admin-users', 'Benutzer geloescht.'),
        ('DE', 'user-delete-failed', 'admin-users', 'Benutzer konnte nicht geloescht werden.')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
