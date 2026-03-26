INSERT INTO site_elements (translation_key, page)
VALUES
    ('repeat-password', 'login'),
    ('passwords-do-not-match', 'login'),
    ('password-strength-requirements', 'login'),
    ('enter-valid-email-address', 'login')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'EN', v.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('repeat-password', 'login', 'Repeat password'),
        ('passwords-do-not-match', 'login', 'Passwords do not match.'),
        ('password-strength-requirements', 'login', 'Password must be at least 8 characters and include a letter, a number, and a special character.'),
        ('enter-valid-email-address', 'login', 'Enter a valid email address.')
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
        ('repeat-password', 'login', 'Herhaal wachtwoord'),
        ('passwords-do-not-match', 'login', 'Wachtwoorden komen niet overeen.'),
        ('password-strength-requirements', 'login', 'Het wachtwoord moet minimaal 8 tekens bevatten, met minstens een letter, een cijfer en een speciaal teken.'),
        ('enter-valid-email-address', 'login', 'Voer een geldig e-mailadres in.')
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
        ('repeat-password', 'login', 'Passwort wiederholen'),
        ('passwords-do-not-match', 'login', 'Die Passwörter stimmen nicht überein.'),
        ('password-strength-requirements', 'login', 'Das Passwort muss mindestens 8 Zeichen lang sein und mindestens einen Buchstaben, eine Zahl und ein Sonderzeichen enthalten.'),
        ('enter-valid-email-address', 'login', 'Geben Sie eine gültige E-Mail-Adresse ein.')
) AS v(translation_key, page, translationRecord)
ON se.translation_key = v.translation_key
AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
