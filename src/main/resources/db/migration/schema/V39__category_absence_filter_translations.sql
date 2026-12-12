INSERT INTO site_elements (translation_key, page)
VALUES
    ('any-tag-in-category', 'home'),
    ('category-absence-hint', 'home')
ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, labels.language, labels.translation_record
FROM site_elements se
JOIN (VALUES
    ('EN', 'any-tag-in-category', 'Any tag in this category'),
    ('NL', 'any-tag-in-category', 'Elke tag in deze categorie'),
    ('DE', 'any-tag-in-category', 'Beliebiges Merkmal in dieser Kategorie'),
    ('EN', 'category-absence-hint', 'To find people with no visible tag in a category, choose Any tag and Exclude matches.'),
    ('NL', 'category-absence-hint', 'Kies Elke tag en sluit overeenkomsten uit om personen zonder zichtbare tag in een categorie te vinden.'),
    ('DE', 'category-absence-hint', 'Um Personen ohne sichtbares Merkmal einer Kategorie zu finden, wählen Sie ein beliebiges Merkmal und schließen Sie Treffer aus.')
) AS labels(language, translation_key, translation_record)
ON se.translation_key = labels.translation_key AND se.page = 'home'
ON CONFLICT (site_element_id, "language") DO NOTHING;
