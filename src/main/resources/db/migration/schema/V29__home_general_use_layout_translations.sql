INSERT INTO site_elements (translation_key, page)
VALUES
    ('layout-name', 'home'),
    ('for-general-use', 'home'),
    ('use-as-default-layout', 'home'),
    ('general-use-layout', 'home'),
    ('general-use-default-layout', 'home'),
    ('save-layout-to-change-general-use', 'home')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translationRecord
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'layout-name', 'home', 'Layout name'),
        ('EN', 'for-general-use', 'home', 'For general use'),
        ('EN', 'use-as-default-layout', 'home', 'Use as default layout'),
        ('EN', 'general-use-layout', 'home', 'General use'),
        ('EN', 'general-use-default-layout', 'home', 'General-use default'),
        ('EN', 'save-layout-to-change-general-use', 'home', 'Use Save layout to create a new personal or general-use layout.'),
        ('NL', 'layout-name', 'home', 'Naam van indeling'),
        ('NL', 'for-general-use', 'home', 'Voor algemeen gebruik'),
        ('NL', 'use-as-default-layout', 'home', 'Gebruik als standaardindeling'),
        ('NL', 'general-use-layout', 'home', 'Algemeen gebruik'),
        ('NL', 'general-use-default-layout', 'home', 'Standaard voor algemeen gebruik'),
        ('NL', 'save-layout-to-change-general-use', 'home', 'Gebruik Indeling opslaan om een nieuwe persoonlijke of algemene indeling te maken.'),
        ('DE', 'layout-name', 'home', 'Layoutname'),
        ('DE', 'for-general-use', 'home', 'Zur allgemeinen Nutzung'),
        ('DE', 'use-as-default-layout', 'home', 'Als Standardlayout verwenden'),
        ('DE', 'general-use-layout', 'home', 'Allgemeine Nutzung'),
        ('DE', 'general-use-default-layout', 'home', 'Standard fuer allgemeine Nutzung'),
        ('DE', 'save-layout-to-change-general-use', 'home', 'Verwende Layout speichern, um ein neues persoenliches oder allgemeines Layout zu erstellen.')
) AS lang(language, translation_key, page, translationRecord)
ON se.translation_key = lang.translation_key
AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
