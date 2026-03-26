INSERT INTO site_elements (translation_key, page)
VALUES
    ('display-name', 'global'),
    ('username', 'global'),
    ('language', 'global'),
    ('theme', 'global'),
    ('linked-person', 'global'),
    ('no-linked-person', 'global'),
    ('permissions', 'global'),
    ('sign-out', 'global')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'display-name', 'global', 'Display name'),
        ('NL', 'display-name', 'global', 'Weergavenaam'),
        ('DE', 'display-name', 'global', 'Anzeigename'),
        ('EN', 'username', 'global', 'Username'),
        ('NL', 'username', 'global', 'Gebruikersnaam'),
        ('DE', 'username', 'global', 'Benutzername'),
        ('EN', 'language', 'global', 'Language'),
        ('NL', 'language', 'global', 'Taal'),
        ('DE', 'language', 'global', 'Sprache'),
        ('EN', 'theme', 'global', 'Theme'),
        ('NL', 'theme', 'global', 'Thema'),
        ('DE', 'theme', 'global', 'Thema'),
        ('EN', 'linked-person', 'global', 'Linked person'),
        ('NL', 'linked-person', 'global', 'Gekoppelde persoon'),
        ('DE', 'linked-person', 'global', 'Verknuepfte Person'),
        ('EN', 'no-linked-person', 'global', 'No linked person'),
        ('NL', 'no-linked-person', 'global', 'Geen gekoppelde persoon'),
        ('DE', 'no-linked-person', 'global', 'Keine verknuepfte Person'),
        ('EN', 'permissions', 'global', 'Permissions'),
        ('NL', 'permissions', 'global', 'Rechten'),
        ('DE', 'permissions', 'global', 'Berechtigungen'),
        ('EN', 'sign-out', 'global', 'Sign out'),
        ('NL', 'sign-out', 'global', 'Uitloggen'),
        ('DE', 'sign-out', 'global', 'Abmelden')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";

DELETE FROM translations_site_elements
WHERE site_element_id IN (
    SELECT id
    FROM site_elements
    WHERE (translation_key, page) IN (
        ('display-name', 'login'),
        ('display-name', 'me'),
        ('display-name', 'protected'),
        ('username', 'login'),
        ('username', 'protected'),
        ('language', 'me'),
        ('language', 'protected'),
        ('theme', 'me'),
        ('theme', 'protected'),
        ('linked-person', 'admin-users'),
        ('linked-person', 'me'),
        ('linked-person', 'protected'),
        ('no-linked-person', 'admin-users'),
        ('no-linked-person', 'protected'),
        ('permissions', 'admin-users'),
        ('permissions', 'protected'),
        ('status', 'protected'),
        ('sign-out', 'menu'),
        ('logout', 'forbidden'),
        ('logout', 'protected')
    )
);

DELETE FROM site_elements
WHERE (translation_key, page) IN (
    ('display-name', 'login'),
    ('display-name', 'me'),
    ('display-name', 'protected'),
    ('username', 'login'),
    ('username', 'protected'),
    ('language', 'me'),
    ('language', 'protected'),
    ('theme', 'me'),
    ('theme', 'protected'),
    ('linked-person', 'admin-users'),
    ('linked-person', 'me'),
    ('linked-person', 'protected'),
    ('no-linked-person', 'admin-users'),
    ('no-linked-person', 'protected'),
    ('permissions', 'admin-users'),
    ('permissions', 'protected'),
    ('status', 'protected'),
    ('sign-out', 'menu'),
    ('logout', 'forbidden'),
    ('logout', 'protected')
);
