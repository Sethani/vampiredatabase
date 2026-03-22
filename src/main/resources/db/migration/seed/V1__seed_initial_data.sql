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

INSERT INTO index_info (name, index_data_security_id)
SELECT v.name, ids.id
FROM (
    VALUES
        ('first_name', NULL),
        ('middle_name', NULL),
        ('prefix', NULL),
        ('last_name', NULL),
        ('email_adress', 'Contact details'),
        ('phone_number', 'Contact details'),
        ('appearance', 'Private')
) AS v(name, sec_name)
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_category (name, index_data_security_id)
SELECT v.name, ids.id
FROM (
    VALUES
        ('age_status', NULL),
        ('clan', NULL),
        ('domain', NULL),
        ('citizen_status', NULL),
        ('title', NULL),
        ('sect', 'Utrecht taboo'),
        ('faction', NULL),
        ('lineage', NULL),
        ('blood_bond', NULL)
) AS v(name, sec_name)
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name
ON CONFLICT (name) DO NOTHING;

INSERT INTO index_tag (name, category_id, index_data_security_id)
SELECT v.name, ic.id, ids.id
FROM (
    VALUES
        ('camarilla', 'sect', NULL),
        ('anarchs', 'sect', 'Utrecht taboo'),
        ('sabat', 'sect', 'Utrecht taboo'),
        ('independent', 'sect', 'Utrecht specific')
) AS v(name, cat_name, sec_name)
JOIN index_category ic
    ON ic.name = v.cat_name
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name;

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id, rank_points)
SELECT v.name, ipt.id, ic.id, ids.id, v.rank_points
FROM (
    VALUES
        ('elder', 'camarilla', 'age_status', NULL, 4),
        ('ancilla', 'camarilla', 'age_status', NULL, 3),
        ('neonate', 'camarilla', 'age_status', NULL, 2),
        ('childe', 'camarilla', 'age_status', NULL, 1),
        ('ghoul', 'camarilla', 'age_status', NULL, 0),
        ('brujah', 'sect', 'clan', NULL, 0),
        ('gangrel', 'sect', 'clan', NULL, 0),
        ('malkavian', 'sect', 'clan', NULL, 0),
        ('nosferatu', 'sect', 'clan', NULL, 0),
        ('toreador', 'sect', 'clan', NULL, 0),
        ('tremere', 'sect', 'clan', NULL, 0),
        ('ventrue', 'sect', 'clan', NULL, 0),
        ('settite', 'sect', 'clan', 'Utrecht specific', 0),
        ('tzimisce', 'sect', 'clan', 'Utrecht taboo', 0),
        ('lasombra', 'sect', 'clan', 'Utrecht taboo', 0),
        ('hecata', 'sect', 'clan', 'Utrecht taboo', 0),
        ('assamite', 'sect', 'clan', 'Utrecht taboo', 0),
        ('giovanni', 'sect', 'clan', 'Utrecht taboo', 0),
        ('berlin', 'camarilla', 'domain', NULL, 0),
        ('bremen', 'camarilla', 'domain', NULL, 0),
        ('haarlem', 'camarilla', 'domain', NULL, 0),
        ('hamburg', 'camarilla', 'domain', NULL, 0),
        ('ostfriesland', 'camarilla', 'domain', NULL, 0),
        ('sachsen', 'camarilla', 'domain', NULL, 0),
        ('saarbrucken', 'camarilla', 'domain', NULL, 0),
        ('thuringen', 'camarilla', 'domain', NULL, 0),
        ('utrecht', 'camarilla', 'domain', NULL, 0),
        ('westfalen_lippe', 'camarilla', 'domain', NULL, 0),
        ('rotterdam', 'sabat', 'domain', 'Utrecht taboo', 0)
) AS v(name, p_tag_name, cat_name, sec_name, rank_points)
LEFT JOIN index_tag ipt
    ON ipt.name = v.p_tag_name
JOIN index_category ic
    ON ic.name = v.cat_name
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name;

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id)
SELECT v.name, ipt.id, ic.id, ids.id
FROM (
    VALUES
        ('utrecht_lion', 'utrecht', 'faction', 'Utrecht specific'),
        ('military_cross', 'utrecht', 'faction', 'Utrecht specific')
) AS v(name, p_tag_name, cat_name, sec_name)
JOIN index_tag ipt
    ON ipt.name = v.p_tag_name
JOIN index_category ic
    ON ic.name = v.cat_name
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name;

INSERT INTO index_tag (name, parent_tag_id, category_id, index_data_security_id, rank_points)
SELECT v.name, ipt.id, ic.id, ids.id, v.rank_points
FROM (
    VALUES
        ('visitor', 'domain', 'citizen_status', NULL, 0),
        ('guest', 'domain', 'citizen_status', NULL, 0),
        ('claimant', 'domain', 'citizen_status', NULL, 1),
        ('citizen', 'domain', 'citizen_status', NULL, 2),
        ('assistent_keeper', 'domain', 'title', NULL, 1),
        ('assistent_herold', 'domain', 'title', NULL, 1),
        ('assistent_scourge', 'domain', 'title', NULL, 1),
        ('assistent_sheriff', 'domain', 'title', NULL, 1),
        ('keeper', 'domain', 'title', NULL, 2),
        ('herold', 'domain', 'title', NULL, 2),
        ('scourge', 'domain', 'title', NULL, 3),
        ('sheriff', 'domain', 'title', NULL, 3),
        ('seneschal', 'domain', 'title', NULL, 4),
        ('prince', 'domain', 'title', NULL, 5),
        ('bronze_knight', 'utrecht_lion', 'title', NULL, 1),
        ('silver_knight', 'utrecht_lion', 'title', NULL, 2),
        ('golden_knight', 'utrecht_lion', 'title', NULL, 3),
        ('lord_protector', 'utrecht_lion', 'title', NULL, 4),
        ('second_degree', 'military_cross', 'title', NULL, 1),
        ('first_degree', 'military_cross', 'title', NULL, 2),
        ('lord_protector', 'military_cross', 'title', NULL, 3),
        ('sire', NULL, 'lineage', NULL, 0),
        ('domitor', NULL, 'blood_bond', NULL, 0)
) AS v(name, p_tag_name, cat_name, sec_name, rank_points)
LEFT JOIN index_tag ipt
    ON ipt.name = v.p_tag_name
JOIN index_category ic
    ON ic.name = v.cat_name
LEFT JOIN index_data_security ids
    ON ids.name = v.sec_name;

INSERT INTO index_tag (name, related_index_tag_id, category_id)
SELECT v.name, irt.id, ic.id
FROM (
    VALUES
        ('childe', 'sire', 'lineage'),
        ('bonded', 'domitor', 'blood_bond')
) AS v(name, r_tag_name, cat_name)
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
SELECT ii.id, 'EN', ii.name
FROM index_info ii
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_info ti
    WHERE ti.index_id = ii.id
      AND ti.language_id = 'EN'
);

INSERT INTO translations_tags (index_id, language_id, input)
SELECT it.id, 'EN', it.name
FROM index_tag it
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_tags tt
    WHERE tt.index_id = it.id
      AND tt.language_id = 'EN'
);

INSERT INTO translations_category (index_id, language_id, input)
SELECT ic.id, 'EN', ic.name
FROM index_category ic
WHERE NOT EXISTS (
    SELECT 1
    FROM translations_category tc
    WHERE tc.index_id = ic.id
      AND tc.language_id = 'EN'
);
