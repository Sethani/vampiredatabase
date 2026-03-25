-- Baseline seed migration.
--
-- This file establishes the current seed data in one Flyway step.
-- Older step-by-step seed migrations were squashed into this baseline.


-- ===== V1__seed_initial_data.sql =====

INSERT INTO index_data_security (name)
VALUES
    ('Private'),
    ('Contact details'),
    ('Keeper'),
    ('Utrecht specific'),
    ('Utrecht taboo')
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_user_permission (name)
VALUES
    ('Read'),
    ('Write'),
    ('Keeper'),
    ('Developer'),
    ('Admin'),
    ('Owner')
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_language (id, name)
VALUES
    ('NL', 'Nederlands'),
    ('EN', 'English'),
    ('DE', 'Deutsch')
ON CONFLICT (id) DO NOTHING;

INSERT INTO index_info (name, index_data_security_id, view_order, base_info)
SELECT v.name, ids.id, v.view_order, v.base_info
FROM (
    VALUES
        ('first_name', NULL, 1, TRUE),
        ('last_name', NULL, 2, TRUE),
        ('note', NULL, 3, FALSE),
        ('email_address', 'Contact details', 4, FALSE),
        ('phone_number', 'Contact details', 5, FALSE),
        ('appearance', 'Private', 6, FALSE),
        ('alias', NULL, 7, FALSE),
        ('skills', NULL, 8, FALSE)
) AS v(name, sec_name, view_order, base_info)
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_category (name, index_data_security_id, view_order)
SELECT v.name, ids.id, v.view_order
FROM (
    VALUES
        ('age_status', NULL, 1),
        ('clan', NULL, 2),
        ('domain', NULL, 3),
        ('citizen_status', NULL, 4),
        ('title', NULL, 5),
        ('sect', 'Utrecht taboo', 6),
        ('faction', NULL, 7),
        ('lineage', NULL, 8),
        ('blood_bond', NULL, 9)
) AS v(name, sec_name, view_order)
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_tag (name, category_id, index_data_security_id, view_order)
SELECT v.name, ic.id, ids.id, v.view_order
FROM (
         VALUES
             ('camarilla', 'sect', NULL, 1),
             ('anarchs', 'sect', 'Utrecht taboo', 2),
             ('sabbat', 'sect', 'Utrecht taboo', 3),
             ('independent', 'sect', 'Utrecht specific', 4)
     ) AS v(name, cat_name, sec_name, view_order)
         JOIN index_category ic
              ON ic.name = v.cat_name
         LEFT JOIN index_data_security ids
                   ON ids.name = v.sec_name
WHERE NOT EXISTS (
    SELECT 1
    FROM index_tag existing
    WHERE existing.name = v.name
      AND existing.category_id = ic.id
      AND existing.parent_tag_id IS NULL
);

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id, rank_points, view_order)
SELECT v.name, ipt.id, ic.id, ids.id, v.rank_points, v.view_order
FROM (
         VALUES
             ('elder', 'camarilla', 'age_status', NULL, 4, 5),
             ('ancilla', 'camarilla', 'age_status', NULL, 3, 6),
             ('neonate', 'camarilla', 'age_status', NULL, 2, 7),
             ('childe', 'camarilla', 'age_status', NULL, 1, 8),
             ('ghoul', 'camarilla', 'age_status', NULL, 0, 9),
             ('brujah', 'sect', 'clan', NULL, 0, 10),
             ('gangrel', 'sect', 'clan', NULL, 0, 11),
             ('malkavian', 'sect', 'clan', NULL, 0, 12),
             ('nosferatu', 'sect', 'clan', NULL, 0, 13),
             ('toreador', 'sect', 'clan', NULL, 0, 14),
             ('tremere', 'sect', 'clan', NULL, 0, 15),
             ('ventrue', 'sect', 'clan', NULL, 0, 16),
             ('settite', 'sect', 'clan', 'Utrecht specific', 0, 17),
             ('tzimisce', 'sect', 'clan', 'Utrecht taboo', 0, 18),
             ('lasombra', 'sect', 'clan', 'Utrecht taboo', 0, 19),
             ('hecata', 'sect', 'clan', 'Utrecht taboo', 0, 20),
             ('assamite', 'sect', 'clan', 'Utrecht taboo', 0, 21),
             ('giovanni', 'sect', 'clan', 'Utrecht taboo', 0, 22),
             ('berlin', 'camarilla', 'domain', NULL, 0, 23),
             ('bremen', 'camarilla', 'domain', NULL, 0, 24),
             ('haarlem', 'camarilla', 'domain', NULL, 0, 25),
             ('hamburg', 'camarilla', 'domain', NULL, 0, 26),
             ('ostfriesland', 'camarilla', 'domain', NULL, 0, 27),
             ('sachsen', 'camarilla', 'domain', NULL, 0, 28),
             ('saarbrucken', 'camarilla', 'domain', NULL, 0, 29),
             ('thuringen', 'camarilla', 'domain', NULL, 0, 30),
             ('utrecht', 'camarilla', 'domain', NULL, 0, 31),
             ('westfalen_lippe', 'camarilla', 'domain', NULL, 0, 32),
             ('rotterdam', 'sabbat', 'domain', 'Utrecht taboo', 0, 33)
     ) AS v(name, p_tag_name, cat_name, sec_name, rank_points, view_order)
         LEFT JOIN index_tag ipt
                   ON ipt.name = v.p_tag_name
         JOIN index_category ic
              ON ic.name = v.cat_name
         LEFT JOIN index_data_security ids
                   ON ids.name = v.sec_name
WHERE NOT EXISTS (
    SELECT 1
    FROM index_tag existing
    WHERE existing.name = v.name
      AND existing.category_id = ic.id
      AND existing.parent_tag_id IS NOT DISTINCT FROM ipt.id
);

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id, view_order)
SELECT v.name, ipt.id, ic.id, ids.id, v.view_order
FROM (
         VALUES
             ('utrecht_lion', 'utrecht', 'faction', 'Utrecht specific', 34),
             ('military_cross', 'utrecht', 'faction', 'Utrecht specific', 35)
     ) AS v(name, p_tag_name, cat_name, sec_name, view_order)
         JOIN index_tag ipt
              ON ipt.name = v.p_tag_name
         JOIN index_category ic
              ON ic.name = v.cat_name
         LEFT JOIN index_data_security ids
                   ON ids.name = v.sec_name
WHERE NOT EXISTS (
    SELECT 1
    FROM index_tag existing
    WHERE existing.name = v.name
      AND existing.category_id = ic.id
      AND existing.parent_tag_id = ipt.id
);

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id, rank_points, view_order)
SELECT v.name, ipt.id, ic.id, ids.id, v.rank_points, v.view_order
FROM (
         VALUES
             ('visitor', 'domain', 'citizen_status', NULL, 0, 36),
             ('guest', 'domain', 'citizen_status', NULL, 0, 37),
             ('claimant', 'domain', 'citizen_status', NULL, 1, 38),
             ('citizen', 'domain', 'citizen_status', NULL, 2, 39),
             ('assistent_keeper', 'domain', 'title', NULL, 1, 40),
             ('assistent_herold', 'domain', 'title', NULL, 1, 41),
             ('assistent_scourge', 'domain', 'title', NULL, 1, 42),
             ('assistent_sheriff', 'domain', 'title', NULL, 1, 43),
             ('keeper', 'domain', 'title', NULL, 2, 44),
             ('herold', 'domain', 'title', NULL, 2, 45),
             ('scourge', 'domain', 'title', NULL, 3, 46),
             ('sheriff', 'domain', 'title', NULL, 3, 47),
             ('seneschal', 'domain', 'title', NULL, 4, 48),
             ('prince', 'domain', 'title', NULL, 5, 49),
             ('bronze_knight', 'utrecht_lion', 'title', NULL, 1, 50),
             ('silver_knight', 'utrecht_lion', 'title', NULL, 2, 51),
             ('golden_knight', 'utrecht_lion', 'title', NULL, 3, 52),
             ('lord_protector', 'utrecht_lion', 'title', NULL, 4, 53),
             ('second_degree', 'military_cross', 'title', NULL, 1, 54),
             ('first_degree', 'military_cross', 'title', NULL, 2, 55),
             ('lord_protector', 'military_cross', 'title', NULL, 3, 56),
             ('sire', NULL, 'lineage', NULL, 0, 57),
             ('domitor', NULL, 'blood_bond', NULL, 0, 58)
     ) AS v(name, p_tag_name, cat_name, sec_name, rank_points, view_order)
         LEFT JOIN index_tag ipt
                   ON ipt.name = v.p_tag_name
         JOIN index_category ic
              ON ic.name = v.cat_name
         LEFT JOIN index_data_security ids
                   ON ids.name = v.sec_name
WHERE NOT EXISTS (
    SELECT 1
    FROM index_tag existing
    WHERE existing.name = v.name
      AND existing.category_id = ic.id
      AND existing.parent_tag_id IS NOT DISTINCT FROM ipt.id
);

INSERT INTO index_tag (name, related_index_tag_id, category_id, view_order)
SELECT v.name, irt.id, ic.id, v.view_order
FROM (
    VALUES
        ('childe', 'sire', 'lineage', 59),
        ('bonded', 'domitor', 'blood_bond', 60)
) AS v(name, r_tag_name, cat_name, view_order)
JOIN index_tag irt
    ON irt.name = v.r_tag_name
JOIN index_category ic
    ON ic.name = v.cat_name;

UPDATE index_tag
SET related_index_tag_id = (
    SELECT it.id
    FROM index_tag it
    JOIN index_category ic
        ON ic.id = it.category_id
    WHERE it.name = 'elder'
      AND ic.name = 'age_status'
    LIMIT 1
)
WHERE name = 'ancilla'
  AND category_id = (
      SELECT id FROM index_category WHERE name = 'age_status'
  );

UPDATE index_tag
SET related_index_tag_id = (
    SELECT it.id
    FROM index_tag it
    JOIN index_category ic
        ON ic.id = it.category_id
    WHERE it.name = 'childe'
      AND ic.name = 'lineage'
    LIMIT 1
)
WHERE name = 'sire'
  AND category_id = (
      SELECT id FROM index_category WHERE name = 'lineage'
  );

UPDATE index_tag
SET related_index_tag_id = (
    SELECT it.id
    FROM index_tag it
    JOIN index_category ic
        ON ic.id = it.category_id
    WHERE it.name = 'bonded'
      AND ic.name = 'blood_bond'
    LIMIT 1
)
WHERE name = 'domitor'
  AND category_id = (
      SELECT id FROM index_category WHERE name = 'blood_bond'
  );

UPDATE index_tag
SET related_index_tag_id = (
    SELECT it.id
    FROM index_tag it
    JOIN index_category ic
        ON ic.id = it.category_id
    WHERE it.name = 'domitor'
      AND ic.name = 'blood_bond'
    LIMIT 1
)
WHERE name = 'ghoul'
  AND category_id = (
      SELECT id FROM index_category WHERE name = 'age_status'
  );

UPDATE index_tag
SET related_category_id = (
    SELECT id
    FROM index_category
    WHERE name = 'domain'
)
WHERE name IN (
    'visitor',
    'guest',
    'claimant',
    'citizen',
    'assistent_keeper',
    'assistent_herold',
    'assistent_scourge',
    'assistent_sheriff',
    'keeper',
    'herold',
    'scourge',
    'sheriff',
    'seneschal',
    'prince'
);

INSERT INTO index_boon (name, size)
VALUES
    ('Minor', 1),
    ('Medium', 2),
    ('Mayor', 3),
    ('Life', 4)
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_event (name, default_address, default_domain_id, xp)
SELECT v.name, v.address, it.id, v.xp
FROM (
    VALUES
        ('night_of_arts', 'Bremen, church', 'bremen', 1),
        ('autumn_magic', 'Bremen, Botanika', 'bremen', 1),
        ('baum', 'Schlos Baum 1, Buckeburg', NULL, 1),
        ('mollenbeck', 'Kloster Mollenbeck 1', NULL, 1),
        ('symposium', NULL, 'berlin', 1)
 ) AS v(name, address, domain_name, xp)
LEFT JOIN index_tag it
    ON it.name = v.domain_name
ON CONFLICT (name) DO NOTHING;

INSERT INTO translations_info (index_id, language_id, input)
SELECT ii.id, lang.id, INITCAP(REPLACE(ii.name, '_', ' '))
FROM index_info ii
CROSS JOIN (
    VALUES ('EN'), ('NL'), ('DE')
) AS lang(id)
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_info ti
    WHERE ti.index_id = ii.id
      AND ti.language_id = lang.id
);

INSERT INTO translations_info (index_id, language_id, input)
SELECT ii.id, v.language_id, v.input
FROM (
    VALUES
        ('first_name', 'EN', 'First name'),
        ('first_name', 'NL', 'Voornaam'),
        ('first_name', 'DE', 'Vorname'),
        ('last_name', 'EN', 'Last name'),
        ('last_name', 'NL', 'Achternaam'),
        ('last_name', 'DE', 'Nachname'),
        ('note', 'EN', 'Note'),
        ('note', 'NL', 'Notitie'),
        ('note', 'DE', 'Notiz'),
        ('email_address', 'EN', 'Email address'),
        ('email_address', 'NL', 'E-mailadres'),
        ('email_address', 'DE', 'E-Mail-Adresse'),
        ('phone_number', 'EN', 'Phone number'),
        ('phone_number', 'NL', 'Telefoonnummer'),
        ('phone_number', 'DE', 'Telefonnummer'),
        ('appearance', 'EN', 'Appearance'),
        ('appearance', 'NL', 'Uiterlijk'),
        ('appearance', 'DE', 'Erscheinungsbild'),
        ('alias', 'EN', 'Alias'),
        ('alias', 'NL', 'Alias'),
        ('alias', 'DE', 'Alias'),
        ('skills', 'EN', 'Skills'),
        ('skills', 'NL', 'Vaardigheden'),
        ('skills', 'DE', 'Fähigkeiten')
) AS v(name, language_id, input)
JOIN index_info ii
    ON ii.name = v.name
ON CONFLICT (index_id, language_id) DO UPDATE
SET input = EXCLUDED.input;

INSERT INTO translations_category (index_id, language_id, input)
SELECT ic.id, lang.id, INITCAP(REPLACE(ic.name, '_', ' '))
FROM index_category ic
CROSS JOIN (
    VALUES ('EN'), ('NL'), ('DE')
) AS lang(id)
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_category tc
    WHERE tc.index_id = ic.id
      AND tc.language_id = lang.id
);

INSERT INTO translations_category (index_id, language_id, input)
SELECT ic.id, v.language_id, v.input
FROM (
    VALUES
        ('age_status', 'EN', 'Age status'),
        ('age_status', 'NL', 'Leeftijdsstatus'),
        ('age_status', 'DE', 'Altersstatus'),
        ('clan', 'EN', 'Clan'),
        ('clan', 'NL', 'Clan'),
        ('clan', 'DE', 'Clan'),
        ('domain', 'EN', 'Domain'),
        ('domain', 'NL', 'Domein'),
        ('domain', 'DE', 'Domäne'),
        ('citizen_status', 'EN', 'Citizen status'),
        ('citizen_status', 'NL', 'Inwoner status'),
        ('citizen_status', 'DE', 'Bürgerstatus'),
        ('title', 'EN', 'Title'),
        ('title', 'NL', 'Titel'),
        ('title', 'DE', 'Titel'),
        ('sect', 'EN', 'Sect'),
        ('sect', 'NL', 'Sekte'),
        ('sect', 'DE', 'Sekte'),
        ('faction', 'EN', 'Faction'),
        ('faction', 'NL', 'Factie'),
        ('faction', 'DE', 'Fraktion'),
        ('lineage', 'EN', 'Lineage'),
        ('lineage', 'NL', 'Afstamming'),
        ('lineage', 'DE', 'Abstammung'),
        ('blood_bond', 'EN', 'Blood bond'),
        ('blood_bond', 'NL', 'Bloedband'),
        ('blood_bond', 'DE', 'Blutsband')
) AS v(name, language_id, input)
JOIN index_category ic
    ON ic.name = v.name
ON CONFLICT (index_id, language_id) DO UPDATE
SET input = EXCLUDED.input;

INSERT INTO translations_tags (index_id, language_id, input)
SELECT it.id, lang.id, INITCAP(REPLACE(it.name, '_', ' '))
FROM index_tag it
CROSS JOIN (
    VALUES ('EN'), ('NL'), ('DE')
) AS lang(id)
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_tags tt
    WHERE tt.index_id = it.id
      AND tt.language_id = lang.id
);

INSERT INTO translations_tags (index_id, language_id, input)
SELECT it.id, v.language_id, v.input
FROM (
    VALUES
        ('camarilla', 'EN', 'Camarilla'),
        ('camarilla', 'NL', 'Camarilla'),
        ('camarilla', 'DE', 'Camarilla'),
        ('anarchs', 'EN', 'Anarchs'),
        ('anarchs', 'NL', 'Anarchen'),
        ('anarchs', 'DE', 'Anarchen'),
        ('sabbat', 'EN', 'Sabbat'),
        ('sabbat', 'NL', 'Sabbat'),
        ('sabbat', 'DE', 'Sabbat'),
        ('independent', 'EN', 'Independent'),
        ('independent', 'NL', 'Onafhankelijk'),
        ('independent', 'DE', 'Unabhängig'),
        ('elder', 'EN', 'Elder'),
        ('elder', 'NL', 'Oudere'),
        ('elder', 'DE', 'Ahn'),
        ('ancilla', 'EN', 'Ancilla'),
        ('ancilla', 'NL', 'Ancilla'),
        ('ancilla', 'DE', 'Ancilla'),
        ('neonate', 'EN', 'Neonate'),
        ('neonate', 'NL', 'Neonaat'),
        ('neonate', 'DE', 'Neonat'),
        ('childe', 'EN', 'Childe'),
        ('childe', 'NL', 'Kind'),
        ('childe', 'DE', 'Kind'),
        ('ghoul', 'EN', 'Ghoul'),
        ('ghoul', 'NL', 'Vazal'),
        ('ghoul', 'DE', 'Ghul'),
        ('brujah', 'EN', 'Brujah'),
        ('brujah', 'NL', 'Brujah'),
        ('brujah', 'DE', 'Brujah'),
        ('gangrel', 'EN', 'Gangrel'),
        ('gangrel', 'NL', 'Gangrel'),
        ('gangrel', 'DE', 'Gangrel'),
        ('malkavian', 'EN', 'Malkavian'),
        ('malkavian', 'NL', 'Malkavian'),
        ('malkavian', 'DE', 'Malkavian'),
        ('nosferatu', 'EN', 'Nosferatu'),
        ('nosferatu', 'NL', 'Nosferatu'),
        ('nosferatu', 'DE', 'Nosferatu'),
        ('toreador', 'EN', 'Toreador'),
        ('toreador', 'NL', 'Toreador'),
        ('toreador', 'DE', 'Toreador'),
        ('tremere', 'EN', 'Tremere'),
        ('tremere', 'NL', 'Tremere'),
        ('tremere', 'DE', 'Tremere'),
        ('ventrue', 'EN', 'Ventrue'),
        ('ventrue', 'NL', 'Ventrue'),
        ('ventrue', 'DE', 'Ventrue'),
        ('settite', 'EN', 'Setite'),
        ('settite', 'NL', 'Setiet'),
        ('settite', 'DE', 'Setit'),
        ('tzimisce', 'EN', 'Tzimisce'),
        ('tzimisce', 'NL', 'Tzimisce'),
        ('tzimisce', 'DE', 'Tzimisce'),
        ('lasombra', 'EN', 'Lasombra'),
        ('lasombra', 'NL', 'Lasombra'),
        ('lasombra', 'DE', 'Lasombra'),
        ('hecata', 'EN', 'Hecata'),
        ('hecata', 'NL', 'Hecata'),
        ('hecata', 'DE', 'Hecata'),
        ('assamite', 'EN', 'Assamite'),
        ('assamite', 'NL', 'Assamiet'),
        ('assamite', 'DE', 'Assamit'),
        ('giovanni', 'EN', 'Giovanni'),
        ('giovanni', 'NL', 'Giovanni'),
        ('giovanni', 'DE', 'Giovanni'),
        ('berlin', 'EN', 'Berlin'),
        ('berlin', 'NL', 'Berlijn'),
        ('berlin', 'DE', 'Berlin'),
        ('bremen', 'EN', 'Bremen'),
        ('bremen', 'NL', 'Bremen'),
        ('bremen', 'DE', 'Bremen'),
        ('haarlem', 'EN', 'Haarlem'),
        ('haarlem', 'NL', 'Haarlem'),
        ('haarlem', 'DE', 'Haarlem'),
        ('hamburg', 'EN', 'Hamburg'),
        ('hamburg', 'NL', 'Hamburg'),
        ('hamburg', 'DE', 'Hamburg'),
        ('ostfriesland', 'EN', 'Ostfriesland'),
        ('ostfriesland', 'NL', 'Oost-Friesland'),
        ('ostfriesland', 'DE', 'Ostfriesland'),
        ('sachsen', 'EN', 'Saxony'),
        ('sachsen', 'NL', 'Saksen'),
        ('sachsen', 'DE', 'Sachsen'),
        ('saarbrucken', 'EN', 'Saarbrücken'),
        ('saarbrucken', 'NL', 'Saarbrücken'),
        ('saarbrucken', 'DE', 'Saarbrücken'),
        ('thuringen', 'EN', 'Thuringia'),
        ('thuringen', 'NL', 'Thüringen'),
        ('thuringen', 'DE', 'Thüringen'),
        ('utrecht', 'EN', 'Utrecht'),
        ('utrecht', 'NL', 'Utrecht'),
        ('utrecht', 'DE', 'Utrecht'),
        ('westfalen_lippe', 'EN', 'Westfalen Lippe'),
        ('westfalen_lippe', 'NL', 'Westfalen Lippe'),
        ('westfalen_lippe', 'DE', 'Westfalen Lippe'),
        ('rotterdam', 'EN', 'Rotterdam'),
        ('rotterdam', 'NL', 'Rotterdam'),
        ('rotterdam', 'DE', 'Rotterdam'),
        ('utrecht_lion', 'EN', 'Utrecht Lion'),
        ('utrecht_lion', 'NL', 'Utrechtse Leeuw'),
        ('utrecht_lion', 'DE', 'Utrechter Löwe'),
        ('military_cross', 'EN', 'Military Cross'),
        ('military_cross', 'NL', 'Militair Kruis'),
        ('military_cross', 'DE', 'Militärkreuz'),
        ('visitor', 'EN', 'Visitor'),
        ('visitor', 'NL', 'Bezoeker'),
        ('visitor', 'DE', 'Besucher'),
        ('guest', 'EN', 'Guest'),
        ('guest', 'NL', 'Gast'),
        ('guest', 'DE', 'Gast'),
        ('claimant', 'EN', 'Claimant'),
        ('claimant', 'NL', 'Aanspraakmaker'),
        ('claimant', 'DE', 'Anwärter'),
        ('citizen', 'EN', 'Citizen'),
        ('citizen', 'NL', 'Inwoner'),
        ('citizen', 'DE', 'Bürger'),
        ('assistent_keeper', 'EN', 'Assistant Keeper'),
        ('assistent_keeper', 'NL', 'Assistent Keeper'),
        ('assistent_keeper', 'DE', 'Assistent Keeper'),
        ('assistent_herold', 'EN', 'Assistant Herald'),
        ('assistent_herold', 'NL', 'Assistent Heraut'),
        ('assistent_herold', 'DE', 'Assistent Herold'),
        ('assistent_scourge', 'EN', 'Assistant Scourge'),
        ('assistent_scourge', 'NL', 'Assistent Gesel'),
        ('assistent_scourge', 'DE', 'Assistent Geißel'),
        ('assistent_sheriff', 'EN', 'Assistant Sheriff'),
        ('assistent_sheriff', 'NL', 'Assistent Sheriff'),
        ('assistent_sheriff', 'DE', 'Assistent Sheriff'),
        ('keeper', 'EN', 'Keeper'),
        ('keeper', 'NL', 'Keeper'),
        ('keeper', 'DE', 'Keeper'),
        ('herold', 'EN', 'Herald'),
        ('herold', 'NL', 'Heraut'),
        ('herold', 'DE', 'Herold'),
        ('scourge', 'EN', 'Scourge'),
        ('scourge', 'NL', 'Gesel'),
        ('scourge', 'DE', 'Geißel'),
        ('sheriff', 'EN', 'Sheriff'),
        ('sheriff', 'NL', 'Sheriff'),
        ('sheriff', 'DE', 'Sheriff'),
        ('seneschal', 'EN', 'Seneschal'),
        ('seneschal', 'NL', 'Schepen'),
        ('seneschal', 'DE', 'Prinz-Heralt'),
        ('prince', 'EN', 'Prince'),
        ('prince', 'NL', 'Prins'),
        ('prince', 'DE', 'Prinz'),
        ('bronze_knight', 'EN', 'Bronze Knight'),
        ('bronze_knight', 'NL', 'Bronzen Ridder'),
        ('bronze_knight', 'DE', 'Bronzeritter'),
        ('silver_knight', 'EN', 'Silver Knight'),
        ('silver_knight', 'NL', 'Zilveren Ridder'),
        ('silver_knight', 'DE', 'Silberritter'),
        ('golden_knight', 'EN', 'Golden Knight'),
        ('golden_knight', 'NL', 'Gouden Ridder'),
        ('golden_knight', 'DE', 'Goldener Ritter'),
        ('lord_protector', 'EN', 'Lord Protector'),
        ('lord_protector', 'NL', 'Lord Protector'),
        ('lord_protector', 'DE', 'Lord Protector'),
        ('second_degree', 'EN', 'Second Degree'),
        ('second_degree', 'NL', 'Tweede Graad'),
        ('second_degree', 'DE', 'Zweiter Grad'),
        ('first_degree', 'EN', 'First Degree'),
        ('first_degree', 'NL', 'Eerste Graad'),
        ('first_degree', 'DE', 'Erster Grad'),
        ('sire', 'EN', 'Sire'),
        ('sire', 'NL', 'Sire'),
        ('sire', 'DE', 'Sire'),
        ('domitor', 'EN', 'Domitor'),
        ('domitor', 'NL', 'Domitor'),
        ('domitor', 'DE', 'Domitor'),
        ('bonded', 'EN', 'Bonded'),
        ('bonded', 'NL', 'Gebonden'),
        ('bonded', 'DE', 'Gebunden')
) AS v(name, language_id, input)
JOIN index_tag it
    ON it.name = v.name
ON CONFLICT (index_id, language_id) DO UPDATE
SET input = EXCLUDED.input;

INSERT INTO site_elements (translation_key, page) VALUES
                                                      ('of', 'global'),
                                                      ('former', 'global'),
                                                      ('good-morning', 'global'),
                                                      ('good-afternoon', 'global'),
                                                      ('good-evening', 'global'),
                                                      ('good-night', 'global'),
                                                      ('login', 'global'),
                                                      ('default', 'global'),
                                                      ('custom', 'global'),
                                                      ('status', 'global'),
                                                      ('view', 'global'),
                                                      ('remove', 'global'),
                                                      ('reorder', 'global'),
                                                      ('loading', 'global'),
                                                      ('page', 'global'),
                                                      ('go', 'global'),
                                                      ('results', 'global'),
                                                      ('search', 'global'),
                                                      ('person', 'global'),
                                                      ('people', 'global'),
                                                      ('event', 'global'),
                                                      ('events', 'global'),
                                                      ('boon', 'global'),
                                                      ('boons', 'global'),
                                                      ('category', 'global'),
                                                      ('tag', 'global'),
                                                      ('tags', 'global'),
                                                      ('info', 'global'),
                                                      ('value', 'global'),
                                                      ('actions', 'global'),
                                                      ('description', 'global'),
                                                      ('host', 'global'),
                                                      ('participants', 'global'),
                                                      ('unknown', 'global'),
                                                      ('cancel', 'global'),
                                                      ('sort-ascending', 'global'),
                                                      ('sort-descending', 'global'),

                                                      ('all-people', 'menu'),
                                                      ('admin', 'menu'),
                                                      ('indexes', 'menu'),
                                                      ('workbench', 'menu'),
                                                      ('swagger', 'menu'),
                                                      ('my-profile', 'menu'),
                                                      ('my-person', 'menu'),
                                                      ('my-boons', 'menu'),
                                                      ('my-events', 'menu'),
                                                      ('sign-out', 'menu'),

                                                      ('username', 'login'),
                                                      ('password', 'login'),
                                                      ('sign-in', 'login'),
                                                      ('sign-up', 'login'),
                                                      ('username-and-password-required', 'login'),
                                                      ('login-failed', 'login'),
                  ('signing-in', 'login'),
                  ('display-name', 'login'),
                  ('email', 'login'),
                  ('creating-account', 'login'),
                  ('account-created', 'login'),
                  ('sign-up-failed', 'login'),

                                                      ('my-profile', 'me'),
                                                      ('user', 'me'),
                                                      ('preferences', 'me'),
                                                      ('choose-hint', 'me'),
                                                      ('language', 'me'),
                                                      ('theme', 'me'),
                                                      ('theme-business', 'me'),
                                                      ('theme-warm', 'me'),
                                                      ('save-preference', 'me'),

                                                      ('information', 'person'),
                                                      ('loading-person-details', 'person'),
                                                      ('current-tags-linked-targets', 'person'),
                                                      ('boons-visible-on-person', 'person'),
                                                      ('events-hosted-by-person', 'person'),
                                                      ('editing-history-entry-points-live-here', 'person'),
                                                      ('loading-person-details-status', 'person'),
                                                      ('no-person-selected', 'person'),
                                                      ('person-id-required', 'person'),
                                                      ('person-details-unavailable', 'person'),
                                                      ('person-details-could-not-be-loaded', 'person'),
                                                      ('your-person-record', 'person'),
                                                      ('current-visible-information-relationships', 'person'),
                                                      ('no-information-visible', 'person'),
                                                      ('no-tags-visible', 'person'),
                                                      ('no-boons-visible', 'person'),
                                                      ('no-events-visible', 'person'),
                                                      ('create-boon', 'person'),
                                                      ('create-event', 'person'),
                                                      ('edit-boon', 'person'),
                                                      ('edit-event', 'person'),
                                                      ('edit-person', 'person'),
                                                      ('create-person', 'person'),
                                                      ('no-actions-available', 'person'),
                                                      ('granted-at', 'person'),
                                                      ('fulfilled-at', 'person'),

                                                      ('event-editor', 'event-editor'),
                                                      ('event-editor-subtitle', 'event-editor'),
                                                      ('event-details', 'event-editor'),
                                                      ('event-editor-hint', 'event-editor'),
                                                      ('event-template', 'event-editor'),
                                                      ('no-template', 'event-editor'),
                                                      ('apply-template', 'event-editor'),
                                                      ('event-name', 'event-editor'),
                                                      ('event-address', 'event-editor'),
                                                      ('event-date', 'event-editor'),
                                                      ('event-domain', 'event-editor'),
                                                      ('url-english', 'event-editor'),
                                                      ('url-dutch', 'event-editor'),
                                                      ('url-german', 'event-editor'),
                                                      ('security-tag', 'event-editor'),
                                                      ('standard-access', 'event-editor'),
                                                      ('private-to-creator', 'event-editor'),
                                                      ('save-event', 'event-editor'),
                                                      ('saving-event', 'event-editor'),
                                                      ('creating-event', 'event-editor'),
                                                      ('event-saved', 'event-editor'),
                                                      ('event-save-failed', 'event-editor'),
                                                      ('event-load-failed', 'event-editor'),
                                                      ('editing-event', 'event-editor'),
                                                      ('select-person', 'event-editor'),

                                                      ('visible-events-subtitle', 'events'),
                                                      ('no-visible-events', 'events'),
                                                      ('events-load-failed', 'events'),
                                                      ('create-event', 'events'),
                                                      ('edit-event', 'events'),
                                                      ('event-address', 'events'),
                                                      ('event-date', 'events'),
                                                      ('event-domain', 'events'),

                                                      ('boon-editor', 'boon-editor'),
                                                      ('boon-editor-subtitle', 'boon-editor'),
                                                      ('boon-details', 'boon-editor'),
                                                      ('boon-editor-hint', 'boon-editor'),
                                                      ('boon-type', 'boon-editor'),
                                                      ('debtor', 'boon-editor'),
                                                      ('creditor', 'boon-editor'),
                                                      ('security-tag', 'boon-editor'),
                                                      ('standard-access', 'boon-editor'),
                                                      ('private-to-creator', 'boon-editor'),
                                                      ('save-boon', 'boon-editor'),
                                                      ('saving-boon', 'boon-editor'),
                                                      ('creating-boon', 'boon-editor'),
                                                      ('boon-save-failed', 'boon-editor'),
                                                      ('boon-load-failed', 'boon-editor'),
                                                      ('editing-boon', 'boon-editor'),
                                                      ('select-boon-type', 'boon-editor'),
                                                      ('select-person', 'boon-editor'),
                                                      ('granted-at', 'boon-editor'),
                                                      ('fulfilled-at', 'boon-editor'),

                                                      ('look-in-any-data', 'home'),
                                                      ('search-across-connected-people-too', 'home'),
                                                      ('layout', 'home'),
                                                      ('run-search', 'home'),
                                                      ('reset', 'home'),
                                                      ('show-fields', 'home'),
                                                      ('extra-search-criteria', 'home'),
                                                      ('sorting-order', 'home'),
                                                      ('choose-visible-and-reorder', 'home'),
                                                      ('close-show-fields', 'home'),
                                                      ('add-info-field', 'home'),
                                                      ('add-info', 'home'),
                                                      ('add-tag-field', 'home'),
                                                      ('add-tag', 'home'),
                                                      ('active-precise-filters-visible', 'home'),
                                                      ('close-extra-search-criteria', 'home'),
                                                      ('add-tag-filter', 'home'),
                                                      ('add-filter', 'home'),
                                                      ('add-info-filter', 'home'),
                                                      ('info-field', 'home'),
                                                      ('enter-a-value', 'home'),
                                                      ('primary-sort-and-drag', 'home'),
                                                      ('close-sorting-order', 'home'),
                                                      ('add-sort-field', 'home'),
                                                      ('add-sort', 'home'),
                                                      ('current-notes-on-selected-tag', 'home'),
                                                      ('add-note', 'home'),
                                                      ('edit-note', 'home'),
                                                      ('delete-note', 'home'),
                                                      ('save-note', 'home'),
                                                      ('saving-note', 'home'),
                                                      ('note-save-failed', 'home'),
                                                      ('note-value-required', 'home'),
                                                      ('tag-note-placeholder', 'home'),
                                                      ('first-page', 'home'),
                                                      ('previous-page', 'home'),
                                                      ('next-page', 'home'),
                                                      ('last-page', 'home'),
                                                      ('no-saved-profile', 'home'),
                                                      ('choose-category', 'home'),
                                                      ('choose-info-field', 'home'),
                                                      ('choose-tag', 'home'),
                                                      ('no-extra-filters-active', 'home'),
                                                      ('no-explicit-sorting', 'home'),
                                                      ('primary-sort', 'home'),
                                                      ('priority', 'home'),
                                                      ('choose-sort-field', 'home'),
                                                      ('use-show-fields', 'home'),
                                                      ('current-search-result', 'home'),
                                                      ('no-people-match-search', 'home'),
                                                      ('no-notes-on-tag', 'home'),
                                                      ('your-person', 'home'),
                                                      ('current-person-view', 'home'),
                                                      ('all-visible-people', 'home')

ON CONFLICT (translation_key, page) DO NOTHING;

INSERT INTO translations_site_elements (site_element_id, "language", "translationRecord")
SELECT se.id, 'EN', v.translationRecord
FROM site_elements se
         JOIN (
    VALUES
        ('of', 'global', 'of'),
        ('former', 'global', 'Former'),
        ('good-morning', 'global', 'Good morning'),
        ('good-afternoon', 'global', 'Good afternoon'),
        ('good-evening', 'global', 'Good evening'),
        ('good-night', 'global', 'Good night'),
        ('login', 'global', 'Login'),
        ('default', 'global', 'Default'),
        ('custom', 'global', 'Custom'),
        ('status', 'global', 'Status'),
        ('view', 'global', 'view'),
        ('remove', 'global', 'Remove'),
        ('reorder', 'global', 'Reorder'),
        ('loading', 'global', 'Loading...'),
        ('page', 'global', 'Page'),
        ('go', 'global', 'Go'),
        ('results', 'global', 'Results'),
        ('search', 'global', 'Search'),
        ('person', 'global', 'Person'),
        ('people', 'global', 'People'),
        ('event', 'global', 'Event'),
        ('events', 'global', 'Events'),
        ('boon', 'global', 'Boon'),
        ('boons', 'global', 'Boons'),
        ('category', 'global', 'Category'),
        ('tag', 'global', 'Tag'),
        ('tags', 'global', 'Tags'),
        ('info', 'global', 'Info'),
        ('value', 'global', 'Value'),
        ('actions', 'global', 'Actions'),
        ('description', 'global', 'Description'),
        ('host', 'global', 'Host'),
        ('participants', 'global', 'Participants'),
        ('unknown', 'global', 'Unknown'),
        ('cancel', 'global', 'Cancel'),
        ('sort-ascending', 'global', 'Sort ascending'),
        ('sort-descending', 'global', 'Sort descending'),

        ('all-people', 'menu', 'All People'),
        ('admin', 'menu', 'Admin'),
        ('indexes', 'menu', 'Indexes'),
        ('workbench', 'menu', 'Workbench'),
        ('swagger', 'menu', 'Swagger'),
        ('my-profile', 'menu', 'My Profile'),
        ('my-person', 'menu', 'My Person'),
        ('my-boons', 'menu', 'My Boons'),
        ('my-events', 'menu', 'My Events'),
        ('sign-out', 'menu', 'Sign out'),

        ('username', 'login', 'Username'),
        ('password', 'login', 'Password'),
        ('sign-in', 'login', 'Sign in'),
        ('sign-up', 'login', 'Sign up'),
        ('username-and-password-required', 'login', 'Username and password are required.'),
        ('login-failed', 'login', 'Login failed.'),
        ('signing-in', 'login', 'Signing in...'),
        ('display-name', 'login', 'Display name'),
        ('email', 'login', 'Email'),
        ('creating-account', 'login', 'Creating account...'),
        ('account-created', 'login', 'Account created. You can sign in now.'),
        ('sign-up-failed', 'login', 'Sign up failed.'),

        ('my-profile', 'me', 'My profile'),
        ('user', 'me', 'User'),
        ('preferences', 'me', 'Preferences'),
        ('choose-hint', 'me', 'Choose the language and visual theme for your account.'),
        ('language', 'me', 'Language'),
        ('theme', 'me', 'Theme'),
        ('theme-business', 'me', 'Business'),
        ('theme-warm', 'me', 'Warm'),
        ('save-preference', 'me', 'Save preference'),

        ('information', 'person', 'Information'),
        ('loading-person-details', 'person', 'Loading person details.'),
        ('current-tags-linked-targets', 'person', 'Current tags and their linked targets.'),
        ('boons-visible-on-person', 'person', 'Visible boons where this person is debtor or creditor.'),
        ('events-hosted-by-person', 'person', 'Visible events hosted by this person.'),
        ('editing-history-entry-points-live-here', 'person', 'Editing and history entry points live here.'),
        ('loading-person-details-status', 'person', 'Loading person details...'),
        ('no-person-selected', 'person', 'No person selected.'),
        ('person-id-required', 'person', 'A person id is required.'),
        ('person-details-unavailable', 'person', 'Person details unavailable.'),
        ('person-details-could-not-be-loaded', 'person', 'Person details could not be loaded.'),
        ('your-person-record', 'person', 'Your person record.'),
        ('current-visible-information-relationships', 'person', 'Current visible information and relationships.'),
        ('no-information-visible', 'person', 'No information is currently visible on this person.'),
        ('no-tags-visible', 'person', 'No tags are currently visible on this person.'),
        ('no-boons-visible', 'person', 'No boons are currently visible for this person.'),
        ('no-events-visible', 'person', 'No events are currently visible for this person.'),
        ('create-boon', 'person', 'Create boon'),
        ('create-event', 'person', 'Create event'),
        ('edit-boon', 'person', 'Edit boon'),
        ('edit-event', 'person', 'Edit event'),
        ('edit-person', 'person', 'Edit person'),
        ('create-person', 'person', 'Create person'),
        ('no-actions-available', 'person', 'No actions are available on this account.'),
        ('granted-at', 'person', 'Granted at'),
        ('fulfilled-at', 'person', 'Fulfilled at'),

        ('event-editor', 'event-editor', 'Event Editor'),
        ('event-editor-subtitle', 'event-editor', 'Create or update an event.'),
        ('event-details', 'event-editor', 'Event details'),
        ('event-editor-hint', 'event-editor', 'Event editing is restricted to Keeper and Admin accounts.'),
        ('event-template', 'event-editor', 'Event template'),
        ('no-template', 'event-editor', 'No template'),
        ('apply-template', 'event-editor', 'Apply template'),
        ('event-name', 'event-editor', 'Event name'),
        ('event-address', 'event-editor', 'Address'),
        ('event-date', 'event-editor', 'Event date'),
        ('event-domain', 'event-editor', 'Domain'),
        ('url-english', 'event-editor', 'English URL'),
        ('url-dutch', 'event-editor', 'Dutch URL'),
        ('url-german', 'event-editor', 'German URL'),
        ('security-tag', 'event-editor', 'Security tag'),
        ('standard-access', 'event-editor', 'Standard access'),
        ('private-to-creator', 'event-editor', 'Private to creator'),
        ('save-event', 'event-editor', 'Save event'),
        ('saving-event', 'event-editor', 'Saving event...'),
        ('creating-event', 'event-editor', 'Creating event...'),
        ('event-saved', 'event-editor', 'Event saved.'),
        ('event-save-failed', 'event-editor', 'Event save failed.'),
        ('event-load-failed', 'event-editor', 'Event could not be loaded.'),
        ('editing-event', 'event-editor', 'Update an existing event.'),
        ('select-person', 'event-editor', 'Select a person'),

        ('visible-events-subtitle', 'events', 'Visible events across the site.'),
        ('no-visible-events', 'events', 'No visible events right now.'),
        ('events-load-failed', 'events', 'Events could not be loaded.'),
        ('create-event', 'events', 'Create event'),
        ('edit-event', 'events', 'Edit event'),
        ('event-address', 'events', 'Address'),
        ('event-date', 'events', 'Event date'),
        ('event-domain', 'events', 'Domain'),

        ('boon-editor', 'boon-editor', 'Boon Editor'),
        ('boon-editor-subtitle', 'boon-editor', 'Create or update a boon.'),
        ('boon-details', 'boon-editor', 'Boon details'),
        ('boon-editor-hint', 'boon-editor', 'Boon editing is restricted to Keeper and Admin accounts.'),
        ('boon-type', 'boon-editor', 'Boon type'),
        ('debtor', 'boon-editor', 'Debtor'),
        ('creditor', 'boon-editor', 'Creditor'),
        ('security-tag', 'boon-editor', 'Security tag'),
        ('standard-access', 'boon-editor', 'Standard access'),
        ('private-to-creator', 'boon-editor', 'Private to creator'),
        ('save-boon', 'boon-editor', 'Save boon'),
        ('saving-boon', 'boon-editor', 'Saving boon...'),
        ('creating-boon', 'boon-editor', 'Creating boon...'),
        ('boon-save-failed', 'boon-editor', 'Boon save failed.'),
        ('boon-load-failed', 'boon-editor', 'Boon could not be loaded.'),
        ('editing-boon', 'boon-editor', 'Update an existing boon.'),
        ('select-boon-type', 'boon-editor', 'Select a boon type'),
        ('select-person', 'boon-editor', 'Select a person'),
        ('granted-at', 'boon-editor', 'Granted at'),
        ('fulfilled-at', 'boon-editor', 'Fulfilled at'),

        ('look-in-any-data', 'home', 'Look In Any Data'),
        ('search-across-connected-people-too', 'home', 'Search across connected people too'),
        ('layout', 'home', 'Layout'),
        ('run-search', 'home', 'Run search'),
        ('reset', 'home', 'Reset'),
        ('show-fields', 'home', 'Show fields'),
        ('extra-search-criteria', 'home', 'Extra search criteria'),
        ('sorting-order', 'home', 'Sorting order'),
        ('choose-visible-and-reorder', 'home', 'Choose which info and tag columns are visible, and reorder them.'),
        ('close-show-fields', 'home', 'Close show fields'),
        ('add-info-field', 'home', 'Add info field'),
        ('add-info', 'home', 'Add info'),
        ('add-tag-field', 'home', 'Add tag field'),
        ('add-tag', 'home', 'Add tag'),
        ('active-precise-filters-visible', 'home', 'All active precise filters are visible here, including route-locked ones.'),
        ('close-extra-search-criteria', 'home', 'Close extra search criteria'),
        ('add-tag-filter', 'home', 'Add tag filter'),
        ('add-filter', 'home', 'Add filter'),
        ('add-info-filter', 'home', 'Add info filter'),
        ('info-field', 'home', 'Info field'),
        ('enter-a-value', 'home', 'Enter a value'),
        ('primary-sort-and-drag', 'home', 'Primary sort appears in the results header. Drag to reorder precedence.'),
        ('close-sorting-order', 'home', 'Close sorting order'),
        ('add-sort-field', 'home', 'Add sort field'),
        ('add-sort', 'home', 'Add sort'),
        ('current-notes-on-selected-tag', 'home', 'Current notes on the selected tag index.'),
        ('add-note', 'home', 'Add note'),
        ('edit-note', 'home', 'Edit note'),
        ('delete-note', 'home', 'Delete note'),
        ('save-note', 'home', 'Save note'),
        ('saving-note', 'home', 'Saving note...'),
        ('note-save-failed', 'home', 'Note could not be saved.'),
        ('note-value-required', 'home', 'A note value is required.'),
        ('tag-note-placeholder', 'home', 'Write a note for this tag index.'),
        ('first-page', 'home', 'First page'),
        ('previous-page', 'home', 'Previous page'),
        ('next-page', 'home', 'Next page'),
        ('last-page', 'home', 'Last page'),
        ('no-saved-profile', 'home', 'No saved profile'),
        ('choose-category', 'home', 'Choose a category'),
        ('choose-info-field', 'home', 'Choose an info field'),
        ('choose-tag', 'home', 'Choose a tag'),
        ('no-extra-filters-active', 'home', 'No extra filters active.'),
        ('no-explicit-sorting', 'home', 'No explicit sorting. Click a column header or add one below.'),
        ('primary-sort', 'home', 'Primary sort'),
        ('priority', 'home', 'Priority'),
        ('choose-sort-field', 'home', 'Choose a sort field'),
        ('use-show-fields', 'home', 'Use Show fields to choose which columns appear in the result table.'),
        ('current-search-result', 'home', 'Current search result'),
        ('no-people-match-search', 'home', 'No people match the current search.'),
        ('no-notes-on-tag', 'home', 'No notes on this tag.'),
        ('your-person', 'home', 'Your person.'),
        ('current-person-view', 'home', 'Current person view.'),
        ('all-visible-people', 'home', 'All visible people.')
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
        ('of', 'global', 'van'),
        ('former', 'global', 'Voormalig'),
        ('good-morning', 'global', 'Goedemorgen'),
        ('good-afternoon', 'global', 'Goedemiddag'),
        ('good-evening', 'global', 'Goedenavond'),
        ('good-night', 'global', 'Goedenacht'),
        ('login', 'global', 'Inloggen'),
        ('default', 'global', 'Standaard'),
        ('custom', 'global', 'Aangepast'),
        ('status', 'global', 'Status'),
        ('view', 'global', 'weergave'),
        ('remove', 'global', 'Verwijderen'),
        ('reorder', 'global', 'Herschikken'),
        ('loading', 'global', 'Laden...'),
        ('page', 'global', 'Pagina'),
        ('go', 'global', 'Ga'),
        ('results', 'global', 'Resultaten'),
        ('search', 'global', 'Zoeken'),
        ('person', 'global', 'Persoon'),
        ('people', 'global', 'Personen'),
        ('event', 'global', 'Evenement'),
        ('events', 'global', 'Evenementen'),
        ('boon', 'global', 'Gunst'),
        ('boons', 'global', 'Gunsten'),
        ('category', 'global', 'Categorie'),
        ('tag', 'global', 'Tag'),
        ('tags', 'global', 'Tags'),
        ('info', 'global', 'Info'),
        ('value', 'global', 'Waarde'),
        ('actions', 'global', 'Acties'),
        ('description', 'global', 'Beschrijving'),
        ('host', 'global', 'Gastheer'),
        ('participants', 'global', 'Deelnemers'),
        ('unknown', 'global', 'Onbekend'),
        ('cancel', 'global', 'Annuleren'),
        ('sort-ascending', 'global', 'Oplopend sorteren'),
        ('sort-descending', 'global', 'Aflopend sorteren'),

        ('all-people', 'menu', 'Alle Personen'),
        ('admin', 'menu', 'Admin'),
        ('indexes', 'menu', 'Indexes'),
        ('workbench', 'menu', 'Werktafel'),
        ('swagger', 'menu', 'Swagger'),
        ('my-profile', 'menu', 'Mijn Profiel'),
        ('my-person', 'menu', 'Mijn Persoon'),
        ('my-boons', 'menu', 'Mijn Gunsten'),
        ('my-events', 'menu', 'Mijn Evenementen'),
        ('sign-out', 'menu', 'Uitloggen'),

        ('username', 'login', 'Gebruikersnaam'),
        ('password', 'login', 'Wachtwoord'),
        ('sign-in', 'login', 'Aanmelden'),
        ('sign-up', 'login', 'Registreren'),
        ('username-and-password-required', 'login', 'Gebruikersnaam en wachtwoord zijn verplicht.'),
        ('login-failed', 'login', 'Aanmelden mislukt.'),
        ('signing-in', 'login', 'Bezig met aanmelden...'),
        ('display-name', 'login', 'Weergavenaam'),
        ('email', 'login', 'E-mail'),
        ('creating-account', 'login', 'Account wordt aangemaakt...'),
        ('account-created', 'login', 'Account aangemaakt. Je kunt nu aanmelden.'),
        ('sign-up-failed', 'login', 'Registreren mislukt.'),

        ('my-profile', 'me', 'Mijn profiel'),
        ('user', 'me', 'Gebruiker'),
        ('preferences', 'me', 'Voorkeuren'),
        ('choose-hint', 'me', 'Kies de taal en het visuele thema voor jouw account.'),
        ('language', 'me', 'Taal'),
        ('theme', 'me', 'Thema'),
        ('theme-business', 'me', 'Zakelijk'),
        ('theme-warm', 'me', 'Warm'),
        ('save-preference', 'me', 'Voorkeur opslaan'),

        ('information', 'person', 'Informatie'),
        ('loading-person-details', 'person', 'Persoonsgegevens laden.'),
        ('current-tags-linked-targets', 'person', 'Huidige tags en hun gekoppelde doelen.'),
        ('boons-visible-on-person', 'person', 'Zichtbare gunsten waarbij deze persoon schuldenaar of schuldeiser is.'),
        ('events-hosted-by-person', 'person', 'Zichtbare evenementen die door deze persoon worden gehost.'),
        ('editing-history-entry-points-live-here', 'person', 'Bewerkingen en geschiedenis staan hier klaar.'),
        ('loading-person-details-status', 'person', 'Persoonsgegevens laden...'),
        ('no-person-selected', 'person', 'Geen persoon geselecteerd.'),
        ('person-id-required', 'person', 'Een persoon-id is verplicht.'),
        ('person-details-unavailable', 'person', 'Persoonsgegevens niet beschikbaar.'),
        ('person-details-could-not-be-loaded', 'person', 'Persoonsgegevens konden niet worden geladen.'),
        ('your-person-record', 'person', 'Jouw persoonsdossier.'),
        ('current-visible-information-relationships', 'person', 'Huidige zichtbare informatie en relaties.'),
        ('no-information-visible', 'person', 'Er is momenteel geen informatie zichtbaar op deze persoon.'),
        ('no-tags-visible', 'person', 'Er zijn momenteel geen tags zichtbaar op deze persoon.'),
        ('no-boons-visible', 'person', 'Er zijn momenteel geen zichtbare gunsten voor deze persoon.'),
        ('no-events-visible', 'person', 'Er zijn momenteel geen zichtbare evenementen voor deze persoon.'),
        ('create-boon', 'person', 'Gunst aanmaken'),
        ('create-event', 'person', 'Evenement aanmaken'),
        ('edit-boon', 'person', 'Gunst bewerken'),
        ('edit-event', 'person', 'Evenement bewerken'),
        ('edit-person', 'person', 'Persoon bewerken'),
        ('create-person', 'person', 'Persoon aanmaken'),
        ('no-actions-available', 'person', 'Er zijn geen acties beschikbaar voor dit account.'),
        ('granted-at', 'person', 'Toegekend op'),
        ('fulfilled-at', 'person', 'Ingelost op'),

        ('event-editor', 'event-editor', 'Evenement Editor'),
        ('event-editor-subtitle', 'event-editor', 'Maak of wijzig een evenement.'),
        ('event-details', 'event-editor', 'Evenementdetails'),
        ('event-editor-hint', 'event-editor', 'Evenementen bewerken is beperkt tot Keeper- en Admin-accounts.'),
        ('event-template', 'event-editor', 'Evenementsjabloon'),
        ('no-template', 'event-editor', 'Geen sjabloon'),
        ('apply-template', 'event-editor', 'Sjabloon toepassen'),
        ('event-name', 'event-editor', 'Evenementnaam'),
        ('event-address', 'event-editor', 'Adres'),
        ('event-date', 'event-editor', 'Evenementdatum'),
        ('event-domain', 'event-editor', 'Domein'),
        ('url-english', 'event-editor', 'Engelse URL'),
        ('url-dutch', 'event-editor', 'Nederlandse URL'),
        ('url-german', 'event-editor', 'Duitse URL'),
        ('security-tag', 'event-editor', 'Beveiligingstag'),
        ('standard-access', 'event-editor', 'Standaard toegang'),
        ('private-to-creator', 'event-editor', 'Privé voor maker'),
        ('save-event', 'event-editor', 'Evenement opslaan'),
        ('saving-event', 'event-editor', 'Evenement opslaan...'),
        ('creating-event', 'event-editor', 'Evenement aanmaken...'),
        ('event-saved', 'event-editor', 'Evenement opgeslagen.'),
        ('event-save-failed', 'event-editor', 'Evenement opslaan mislukt.'),
        ('event-load-failed', 'event-editor', 'Evenement kon niet worden geladen.'),
        ('editing-event', 'event-editor', 'Een bestaand evenement bijwerken.'),
        ('select-person', 'event-editor', 'Selecteer een persoon'),

        ('visible-events-subtitle', 'events', 'Zichtbare evenementen op de hele site.'),
        ('no-visible-events', 'events', 'Er zijn nu geen zichtbare evenementen.'),
        ('events-load-failed', 'events', 'Evenementen konden niet worden geladen.'),
        ('create-event', 'events', 'Evenement aanmaken'),
        ('edit-event', 'events', 'Evenement bewerken'),
        ('event-address', 'events', 'Adres'),
        ('event-date', 'events', 'Evenementdatum'),
        ('event-domain', 'events', 'Domein'),

        ('boon-editor', 'boon-editor', 'Gunst Editor'),
        ('boon-editor-subtitle', 'boon-editor', 'Maak of wijzig een gunst.'),
        ('boon-details', 'boon-editor', 'Gunstdetails'),
        ('boon-editor-hint', 'boon-editor', 'Gunsten bewerken is beperkt tot Keeper- en Admin-accounts.'),
        ('boon-type', 'boon-editor', 'Type gunst'),
        ('debtor', 'boon-editor', 'Schuldenaar'),
        ('creditor', 'boon-editor', 'Schuldeiser'),
        ('security-tag', 'boon-editor', 'Beveiligingstag'),
        ('standard-access', 'boon-editor', 'Standaard toegang'),
        ('private-to-creator', 'boon-editor', 'Privé voor maker'),
        ('save-boon', 'boon-editor', 'Gunst opslaan'),
        ('saving-boon', 'boon-editor', 'Gunst opslaan...'),
        ('creating-boon', 'boon-editor', 'Gunst aanmaken...'),
        ('boon-save-failed', 'boon-editor', 'Gunst opslaan mislukt.'),
        ('boon-load-failed', 'boon-editor', 'Gunst kon niet worden geladen.'),
        ('editing-boon', 'boon-editor', 'Een bestaande gunst bijwerken.'),
        ('select-boon-type', 'boon-editor', 'Selecteer een type gunst'),
        ('select-person', 'boon-editor', 'Selecteer een persoon'),
        ('granted-at', 'boon-editor', 'Toegekend op'),
        ('fulfilled-at', 'boon-editor', 'Ingelost op'),

        ('look-in-any-data', 'home', 'Zoek in alle gegevens'),
        ('search-across-connected-people-too', 'home', 'Zoek ook in verbonden personen'),
        ('layout', 'home', 'Indeling'),
        ('run-search', 'home', 'Zoeken'),
        ('reset', 'home', 'Resetten'),
        ('show-fields', 'home', 'Velden tonen'),
        ('extra-search-criteria', 'home', 'Extra zoekcriteria'),
        ('sorting-order', 'home', 'Sorteervolgorde'),
        ('choose-visible-and-reorder', 'home', 'Kies welke info- en tagkolommen zichtbaar zijn en wijzig hun volgorde.'),
        ('close-show-fields', 'home', 'Velden tonen sluiten'),
        ('add-info-field', 'home', 'Infoveld toevoegen'),
        ('add-info', 'home', 'Info toevoegen'),
        ('add-tag-field', 'home', 'Tagveld toevoegen'),
        ('add-tag', 'home', 'Tag toevoegen'),
        ('active-precise-filters-visible', 'home', 'Alle actieve precieze filters zijn hier zichtbaar, inclusief route-vergrendelde filters.'),
        ('close-extra-search-criteria', 'home', 'Extra zoekcriteria sluiten'),
        ('add-tag-filter', 'home', 'Tagfilter toevoegen'),
        ('add-filter', 'home', 'Filter toevoegen'),
        ('add-info-filter', 'home', 'Infofilter toevoegen'),
        ('info-field', 'home', 'Infoveld'),
        ('enter-a-value', 'home', 'Voer een waarde in'),
        ('primary-sort-and-drag', 'home', 'De primaire sortering verschijnt in de resultaatkop. Sleep om de prioriteit te wijzigen.'),
        ('close-sorting-order', 'home', 'Sorteervolgorde sluiten'),
        ('add-sort-field', 'home', 'Sorteerveld toevoegen'),
        ('add-sort', 'home', 'Sortering toevoegen'),
        ('current-notes-on-selected-tag', 'home', 'Huidige notities op de geselecteerde tagindex.'),
        ('add-note', 'home', 'Notitie toevoegen'),
        ('edit-note', 'home', 'Notitie bewerken'),
        ('delete-note', 'home', 'Notitie verwijderen'),
        ('save-note', 'home', 'Notitie opslaan'),
        ('saving-note', 'home', 'Notitie opslaan...'),
        ('note-save-failed', 'home', 'Notitie kon niet worden opgeslagen.'),
        ('note-value-required', 'home', 'Een notitiewaarde is verplicht.'),
        ('tag-note-placeholder', 'home', 'Schrijf een notitie voor deze tagindex.'),
        ('first-page', 'home', 'Eerste pagina'),
        ('previous-page', 'home', 'Vorige pagina'),
        ('next-page', 'home', 'Volgende pagina'),
        ('last-page', 'home', 'Laatste pagina'),
        ('no-saved-profile', 'home', 'Geen opgeslagen profiel'),
        ('choose-category', 'home', 'Kies een categorie'),
        ('choose-info-field', 'home', 'Kies een infoveld'),
        ('choose-tag', 'home', 'Kies een tag'),
        ('no-extra-filters-active', 'home', 'Geen extra filters actief.'),
        ('no-explicit-sorting', 'home', 'Geen expliciete sortering. Klik op een kolomkop of voeg er hieronder een toe.'),
        ('primary-sort', 'home', 'Primaire sortering'),
        ('priority', 'home', 'Prioriteit'),
        ('choose-sort-field', 'home', 'Kies een sorteerveld'),
        ('use-show-fields', 'home', 'Gebruik Velden tonen om te kiezen welke kolommen in de resultatentabel verschijnen.'),
        ('current-search-result', 'home', 'Huidig zoekresultaat'),
        ('no-people-match-search', 'home', 'Geen personen komen overeen met de huidige zoekopdracht.'),
        ('no-notes-on-tag', 'home', 'Geen notities op deze tag.'),
        ('your-person', 'home', 'Jouw persoon.'),
        ('current-person-view', 'home', 'Huidige persoonsweergave.'),
        ('all-visible-people', 'home', 'Alle zichtbare personen.')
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
        ('of', 'global', 'von'),
        ('former', 'global', 'Ehemalig'),
        ('good-morning', 'global', 'Guten Morgen'),
        ('good-afternoon', 'global', 'Guten Tag'),
        ('good-evening', 'global', 'Guten Abend'),
        ('good-night', 'global', 'Gute Nacht'),
        ('login', 'global', 'Anmelden'),
        ('default', 'global', 'Standard'),
        ('custom', 'global', 'Benutzerdefiniert'),
        ('status', 'global', 'Status'),
        ('view', 'global', 'Ansicht'),
        ('remove', 'global', 'Entfernen'),
        ('reorder', 'global', 'Neu anordnen'),
        ('loading', 'global', 'Laden...'),
        ('page', 'global', 'Seite'),
        ('go', 'global', 'Los'),
        ('results', 'global', 'Ergebnisse'),
        ('search', 'global', 'Suche'),
        ('person', 'global', 'Person'),
        ('people', 'global', 'Personen'),
        ('event', 'global', 'Ereignis'),
        ('events', 'global', 'Ereignisse'),
        ('boon', 'global', 'Gefallen'),
        ('boons', 'global', 'Gefallen'),
        ('category', 'global', 'Kategorie'),
        ('tag', 'global', 'Tag'),
        ('tags', 'global', 'Tags'),
        ('info', 'global', 'Info'),
        ('value', 'global', 'Wert'),
        ('actions', 'global', 'Aktionen'),
        ('description', 'global', 'Beschreibung'),
        ('host', 'global', 'Gastgeber'),
        ('participants', 'global', 'Teilnehmer'),
        ('unknown', 'global', 'Unbekannt'),
        ('cancel', 'global', 'Abbrechen'),
        ('sort-ascending', 'global', 'Aufsteigend sortieren'),
        ('sort-descending', 'global', 'Absteigend sortieren'),

        ('all-people', 'menu', 'Alle Personen'),
        ('admin', 'menu', 'Admin'),
        ('indexes', 'menu', 'Indizes'),
        ('workbench', 'menu', 'Werkbank'),
        ('swagger', 'menu', 'Swagger'),
        ('my-profile', 'menu', 'Mein Profil'),
        ('my-person', 'menu', 'Meine Person'),
        ('my-boons', 'menu', 'Meine Gefallen'),
        ('my-events', 'menu', 'Meine Ereignisse'),
        ('sign-out', 'menu', 'Abmelden'),

        ('username', 'login', 'Benutzername'),
        ('password', 'login', 'Passwort'),
        ('sign-in', 'login', 'Anmelden'),
        ('sign-up', 'login', 'Registrieren'),
        ('username-and-password-required', 'login', 'Benutzername und Passwort sind erforderlich.'),
        ('login-failed', 'login', 'Anmeldung fehlgeschlagen.'),
        ('signing-in', 'login', 'Anmeldung läuft...'),
        ('display-name', 'login', 'Anzeigename'),
        ('email', 'login', 'E-Mail'),
        ('creating-account', 'login', 'Konto wird erstellt...'),
        ('account-created', 'login', 'Konto erstellt. Sie können sich jetzt anmelden.'),
        ('sign-up-failed', 'login', 'Registrierung fehlgeschlagen.'),

        ('my-profile', 'me', 'Mein Profil'),
        ('user', 'me', 'Benutzer'),
        ('preferences', 'me', 'Einstellungen'),
        ('choose-hint', 'me', 'Wähle die Sprache und das visuelle Thema für dein Konto.'),
        ('language', 'me', 'Sprache'),
        ('theme', 'me', 'Thema'),
        ('theme-business', 'me', 'Geschäftlich'),
        ('theme-warm', 'me', 'Warm'),
        ('save-preference', 'me', 'Einstellung speichern'),

        ('information', 'person', 'Informationen'),
        ('loading-person-details', 'person', 'Personendaten werden geladen.'),
        ('current-tags-linked-targets', 'person', 'Aktuelle Tags und ihre verknüpften Ziele.'),
        ('boons-visible-on-person', 'person', 'Sichtbare Gefallen, bei denen diese Person Schuldner oder Gläubiger ist.'),
        ('events-hosted-by-person', 'person', 'Sichtbare Ereignisse, die von dieser Person ausgerichtet werden.'),
        ('editing-history-entry-points-live-here', 'person', 'Bearbeitung und Verlauf starten hier.'),
        ('loading-person-details-status', 'person', 'Personendaten werden geladen...'),
        ('no-person-selected', 'person', 'Keine Person ausgewählt.'),
        ('person-id-required', 'person', 'Eine Personen-ID ist erforderlich.'),
        ('person-details-unavailable', 'person', 'Personendaten nicht verfügbar.'),
        ('person-details-could-not-be-loaded', 'person', 'Personendaten konnten nicht geladen werden.'),
        ('your-person-record', 'person', 'Dein Personeneintrag.'),
        ('current-visible-information-relationships', 'person', 'Aktuell sichtbare Informationen und Beziehungen.'),
        ('no-information-visible', 'person', 'Für diese Person sind derzeit keine Informationen sichtbar.'),
        ('no-tags-visible', 'person', 'Für diese Person sind derzeit keine Tags sichtbar.'),
        ('no-boons-visible', 'person', 'Für diese Person sind derzeit keine sichtbaren Gefallen vorhanden.'),
        ('no-events-visible', 'person', 'Für diese Person sind derzeit keine sichtbaren Ereignisse vorhanden.'),
        ('create-boon', 'person', 'Gefallen anlegen'),
        ('create-event', 'person', 'Ereignis anlegen'),
        ('edit-boon', 'person', 'Gefallen bearbeiten'),
        ('edit-event', 'person', 'Ereignis bearbeiten'),
        ('edit-person', 'person', 'Person bearbeiten'),
        ('create-person', 'person', 'Person anlegen'),
        ('no-actions-available', 'person', 'Für dieses Konto sind keine Aktionen verfügbar.'),
        ('granted-at', 'person', 'Gewährt am'),
        ('fulfilled-at', 'person', 'Eingelöst am'),

        ('event-editor', 'event-editor', 'Ereignis-Editor'),
        ('event-editor-subtitle', 'event-editor', 'Ein Ereignis erstellen oder aktualisieren.'),
        ('event-details', 'event-editor', 'Ereignisdetails'),
        ('event-editor-hint', 'event-editor', 'Die Bearbeitung von Ereignissen ist auf Keeper- und Admin-Konten beschränkt.'),
        ('event-template', 'event-editor', 'Ereignisvorlage'),
        ('no-template', 'event-editor', 'Keine Vorlage'),
        ('apply-template', 'event-editor', 'Vorlage anwenden'),
        ('event-name', 'event-editor', 'Ereignisname'),
        ('event-address', 'event-editor', 'Adresse'),
        ('event-date', 'event-editor', 'Ereignisdatum'),
        ('event-domain', 'event-editor', 'Domäne'),
        ('url-english', 'event-editor', 'Englische URL'),
        ('url-dutch', 'event-editor', 'Niederländische URL'),
        ('url-german', 'event-editor', 'Deutsche URL'),
        ('security-tag', 'event-editor', 'Sicherheits-Tag'),
        ('standard-access', 'event-editor', 'Standardzugriff'),
        ('private-to-creator', 'event-editor', 'Privat für Ersteller'),
        ('save-event', 'event-editor', 'Ereignis speichern'),
        ('saving-event', 'event-editor', 'Ereignis wird gespeichert...'),
        ('creating-event', 'event-editor', 'Ereignis wird erstellt...'),
        ('event-saved', 'event-editor', 'Ereignis gespeichert.'),
        ('event-save-failed', 'event-editor', 'Ereignis konnte nicht gespeichert werden.'),
        ('event-load-failed', 'event-editor', 'Ereignis konnte nicht geladen werden.'),
        ('editing-event', 'event-editor', 'Ein bestehendes Ereignis aktualisieren.'),
        ('select-person', 'event-editor', 'Person auswählen'),

        ('visible-events-subtitle', 'events', 'Sichtbare Ereignisse auf der gesamten Seite.'),
        ('no-visible-events', 'events', 'Zurzeit sind keine sichtbaren Ereignisse vorhanden.'),
        ('events-load-failed', 'events', 'Ereignisse konnten nicht geladen werden.'),
        ('create-event', 'events', 'Ereignis anlegen'),
        ('edit-event', 'events', 'Ereignis bearbeiten'),
        ('event-address', 'events', 'Adresse'),
        ('event-date', 'events', 'Ereignisdatum'),
        ('event-domain', 'events', 'Domäne'),

        ('boon-editor', 'boon-editor', 'Gefallen-Editor'),
        ('boon-editor-subtitle', 'boon-editor', 'Einen Gefallen erstellen oder aktualisieren.'),
        ('boon-details', 'boon-editor', 'Gefallendetails'),
        ('boon-editor-hint', 'boon-editor', 'Die Bearbeitung von Gefallen ist auf Keeper- und Admin-Konten beschränkt.'),
        ('boon-type', 'boon-editor', 'Gefallenstyp'),
        ('debtor', 'boon-editor', 'Schuldner'),
        ('creditor', 'boon-editor', 'Gläubiger'),
        ('security-tag', 'boon-editor', 'Sicherheits-Tag'),
        ('standard-access', 'boon-editor', 'Standardzugriff'),
        ('private-to-creator', 'boon-editor', 'Privat für Ersteller'),
        ('save-boon', 'boon-editor', 'Gefallen speichern'),
        ('saving-boon', 'boon-editor', 'Gefallen wird gespeichert...'),
        ('creating-boon', 'boon-editor', 'Gefallen wird erstellt...'),
        ('boon-save-failed', 'boon-editor', 'Gefallen konnte nicht gespeichert werden.'),
        ('boon-load-failed', 'boon-editor', 'Gefallen konnte nicht geladen werden.'),
        ('editing-boon', 'boon-editor', 'Einen bestehenden Gefallen aktualisieren.'),
        ('select-boon-type', 'boon-editor', 'Gefallenstyp auswählen'),
        ('select-person', 'boon-editor', 'Person auswählen'),
        ('granted-at', 'boon-editor', 'Gewährt am'),
        ('fulfilled-at', 'boon-editor', 'Eingelöst am'),

        ('look-in-any-data', 'home', 'In allen Daten suchen'),
        ('search-across-connected-people-too', 'home', 'Auch in verbundenen Personen suchen'),
        ('layout', 'home', 'Layout'),
        ('run-search', 'home', 'Suche ausführen'),
        ('reset', 'home', 'Zurücksetzen'),
        ('show-fields', 'home', 'Felder anzeigen'),
        ('extra-search-criteria', 'home', 'Zusätzliche Suchkriterien'),
        ('sorting-order', 'home', 'Sortierreihenfolge'),
        ('choose-visible-and-reorder', 'home', 'Wähle aus, welche Info- und Tag-Spalten sichtbar sind, und ordne sie neu an.'),
        ('close-show-fields', 'home', 'Felder anzeigen schließen'),
        ('add-info-field', 'home', 'Infofeld hinzufügen'),
        ('add-info', 'home', 'Info hinzufügen'),
        ('add-tag-field', 'home', 'Tag-Feld hinzufügen'),
        ('add-tag', 'home', 'Tag hinzufügen'),
        ('active-precise-filters-visible', 'home', 'Alle aktiven präzisen Filter sind hier sichtbar, einschließlich routinggesperrter Filter.'),
        ('close-extra-search-criteria', 'home', 'Zusätzliche Suchkriterien schließen'),
        ('add-tag-filter', 'home', 'Tag-Filter hinzufügen'),
        ('add-filter', 'home', 'Filter hinzufügen'),
        ('add-info-filter', 'home', 'Info-Filter hinzufügen'),
        ('info-field', 'home', 'Infofeld'),
        ('enter-a-value', 'home', 'Wert eingeben'),
        ('primary-sort-and-drag', 'home', 'Die primäre Sortierung erscheint im Ergebniskopf. Ziehe, um die Priorität zu ändern.'),
        ('close-sorting-order', 'home', 'Sortierreihenfolge schließen'),
        ('add-sort-field', 'home', 'Sortierfeld hinzufügen'),
        ('add-sort', 'home', 'Sortierung hinzufügen'),
        ('current-notes-on-selected-tag', 'home', 'Aktuelle Notizen zum ausgewählten Tag-Index.'),
        ('add-note', 'home', 'Notiz hinzufügen'),
        ('edit-note', 'home', 'Notiz bearbeiten'),
        ('delete-note', 'home', 'Notiz löschen'),
        ('save-note', 'home', 'Notiz speichern'),
        ('saving-note', 'home', 'Notiz wird gespeichert...'),
        ('note-save-failed', 'home', 'Notiz konnte nicht gespeichert werden.'),
        ('note-value-required', 'home', 'Ein Notizwert ist erforderlich.'),
        ('tag-note-placeholder', 'home', 'Schreibe eine Notiz für diesen Tag-Index.'),
        ('first-page', 'home', 'Erste Seite'),
        ('previous-page', 'home', 'Vorherige Seite'),
        ('next-page', 'home', 'Nächste Seite'),
        ('last-page', 'home', 'Letzte Seite'),
        ('no-saved-profile', 'home', 'Kein gespeichertes Profil'),
        ('choose-category', 'home', 'Kategorie auswählen'),
        ('choose-info-field', 'home', 'Infofeld auswählen'),
        ('choose-tag', 'home', 'Tag auswählen'),
        ('no-extra-filters-active', 'home', 'Keine zusätzlichen Filter aktiv.'),
        ('no-explicit-sorting', 'home', 'Keine explizite Sortierung. Klicke auf eine Spaltenüberschrift oder füge unten eine hinzu.'),
        ('primary-sort', 'home', 'Primäre Sortierung'),
        ('priority', 'home', 'Priorität'),
        ('choose-sort-field', 'home', 'Sortierfeld auswählen'),
        ('use-show-fields', 'home', 'Verwende Felder anzeigen, um auszuwählen, welche Spalten in der Ergebnistabelle erscheinen.'),
        ('current-search-result', 'home', 'Aktuelles Suchergebnis'),
        ('no-people-match-search', 'home', 'Keine Personen entsprechen der aktuellen Suche.'),
        ('no-notes-on-tag', 'home', 'Keine Notizen zu diesem Tag.'),
        ('your-person', 'home', 'Deine Person.'),
        ('current-person-view', 'home', 'Aktuelle Personenansicht.'),
        ('all-visible-people', 'home', 'Alle sichtbaren Personen.')
) AS v(translation_key, page, translationRecord)
              ON se.translation_key = v.translation_key
                  AND se.page = v.page
ON CONFLICT (site_element_id, "language") DO UPDATE
    SET "translationRecord" = EXCLUDED."translationRecord";
