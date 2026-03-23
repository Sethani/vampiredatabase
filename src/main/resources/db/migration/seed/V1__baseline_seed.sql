-- Baseline seed migration.
--
-- This file establishes the current seed data in one Flyway step.
-- Older step-by-step seed migrations were squashed into this baseline.


-- ===== V1__seed_initial_data.sql =====

INSERT INTO index_data_security (name)
VALUES
    ('Private'),
    ('Contact details'),
    ('Utrecht specific'),
    ('Utrecht taboo')
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_user_permission (name)
VALUES
    ('Read'),
    ('Write'),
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
    ON ids.name = v.sec_name;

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
    ON ids.name = v.sec_name;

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
    ON ids.name = v.sec_name;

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
    ON ids.name = v.sec_name;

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
        ('citizen_status', 'NL', 'Burgerstatus'),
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
        ('citizen', 'NL', 'Burger'),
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

-- ===== V3__seed_dev_users.sql =====

INSERT INTO users (username, display_name, password_hash, language_id, active)
VALUES
    (
        'test',
        'Test User',
        '$2a$12$7kgMmgy7b35V7roDBkQz..J14vyoCmRSyI3VWvj/SfGyH4LLH8KDi',
        'EN',
        TRUE
    ),
    (
        'admin',
        'Admin User',
        '$2a$12$7kgMmgy7b35V7roDBkQz..J14vyoCmRSyI3VWvj/SfGyH4LLH8KDi',
        'EN',
        TRUE
    )
ON CONFLICT (username) DO UPDATE
SET display_name = EXCLUDED.display_name,
    password_hash = EXCLUDED.password_hash,
    language_id = EXCLUDED.language_id,
    active = EXCLUDED.active,
    updated_at = NOW();

INSERT INTO user_permission (user_id, index_user_permission_id)
SELECT u.id, iup.id
FROM users u
JOIN index_user_permission iup
    ON iup.name = 'Read'
WHERE u.username IN ('test', 'admin')
ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;

INSERT INTO user_permission (user_id, index_user_permission_id)
SELECT u.id, iup.id
FROM users u
JOIN index_user_permission iup
    ON iup.name = 'Admin'
WHERE u.username = 'admin'
ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;
