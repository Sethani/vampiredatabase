INSERT INTO site_elements (translation_key, page)
VALUES
    ('hospitality-granted', 'event'),
    ('hospitality-denied', 'event'),
    ('hospitality-comment', 'event'),
    ('hospitality-granted-label', 'event-editor'),
    ('hospitality-comment', 'event-editor'),
    ('hospitality-comment-placeholder', 'event-editor')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, lang.language, lang.translation_record
FROM site_elements se
JOIN (
    VALUES
        ('EN', 'hospitality-granted', 'event', 'Hospitality granted'),
        ('EN', 'hospitality-denied', 'event', 'Hospitality denied'),
        ('EN', 'hospitality-comment', 'event', 'Hospitality comment'),
        ('EN', 'hospitality-granted-label', 'event-editor', 'Hospitality granted'),
        ('EN', 'hospitality-comment', 'event-editor', 'Hospitality comment'),
        ('EN', 'hospitality-comment-placeholder', 'event-editor', 'Paste the hospitality message here.'),
        ('NL', 'hospitality-granted', 'event', 'Gastvrijheid toegestaan'),
        ('NL', 'hospitality-denied', 'event', 'Gastvrijheid geweigerd'),
        ('NL', 'hospitality-comment', 'event', 'Opmerking gastvrijheid'),
        ('NL', 'hospitality-granted-label', 'event-editor', 'Gastvrijheid toegestaan'),
        ('NL', 'hospitality-comment', 'event-editor', 'Opmerking gastvrijheid'),
        ('NL', 'hospitality-comment-placeholder', 'event-editor', 'Plak hier het bericht voor toekenning of weigering.'),
        ('DE', 'hospitality-granted', 'event', 'Gastfreundschaft gewaehrt'),
        ('DE', 'hospitality-denied', 'event', 'Gastfreundschaft verweigert'),
        ('DE', 'hospitality-comment', 'event', 'Kommentar zur Gastfreundschaft'),
        ('DE', 'hospitality-granted-label', 'event-editor', 'Gastfreundschaft gewaehrt'),
        ('DE', 'hospitality-comment', 'event-editor', 'Kommentar zur Gastfreundschaft'),
        ('DE', 'hospitality-comment-placeholder', 'event-editor', 'Fuege hier die Nachricht fuer Gewaehrung oder Ablehnung ein.')
) AS lang(language, translation_key, page, translation_record)
  ON se.translation_key = lang.translation_key
 AND se.page = lang.page
ON CONFLICT (site_element_id, "language") DO UPDATE
SET "translationRecord" = EXCLUDED."translationRecord";
