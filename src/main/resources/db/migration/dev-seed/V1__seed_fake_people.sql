-- Development-only fake data seed.
--
-- Inserts ${person_count} visible fake people with linked status/title tags, lineage and
-- blood-bond relationships, plus up to ${boon_count} boons and up to ${event_count}
-- events so the dev environment has realistic data after each destructive rebuild.

CREATE TEMP TABLE dev_people AS
SELECT
    gs.i,
    gen_random_uuid() AS person_entity_id,
    (ARRAY[
        'Ada', 'Alaric', 'Anika', 'Bram', 'Cassian',
        'Cleo', 'Dorian', 'Elara', 'Felix', 'Gideon',
        'Helena', 'Iris', 'Jasper', 'Julian', 'Kaia',
        'Leander', 'Liora', 'Lucian', 'Mara', 'Nico',
        'Octavia', 'Orion', 'Petra', 'Quentin', 'Rhea',
        'Sabine', 'Silas', 'Thalia', 'Valen', 'Yvette'
    ])[1 + ((gs.i - 1) % 30)] AS first_name,
    (ARRAY[
        'Ashdown', 'Blackwell', 'Crowhurst', 'Dahl', 'Draven',
        'Everen', 'Falk', 'Galloway', 'Graves', 'Hollow',
        'Iverson', 'Kettering', 'Locke', 'Mornay', 'Nightingale',
        'Orsini', 'Pell', 'Quill', 'Roth', 'Severin',
        'Thorne', 'Ulbrecht', 'Vale', 'Voss', 'Wren',
        'Xavier', 'Yorke', 'Zorin', 'Mercier', 'Vandermeer'
    ])[1 + (((gs.i - 1) / 2) % 30)] AS last_name,
    (ARRAY[
        'the Quiet', 'Velvet Knife', 'Noonday', 'Glass Saint', 'Ash Bloom',
        'Cold Mercury', 'Night Lantern', 'Soft Static', 'Silver Wake', 'Marrow Song'
    ])[1 + ((gs.i - 1) % 10)] AS alias,
    (ARRAY[
        'Keeps immaculate ledgers and never forgets a slight.',
        'Collects favors from minor harpies and trades them for gossip.',
        'Claims to know every shortcut between Elysia in the region.',
        'Insists on old etiquette until someone offers modern leverage.',
        'Treats every court appearance as a performance review.',
        'Prefers back-room negotiations to public declarations.',
        'Maintains a network of mortal couriers for urgent messages.',
        'Rarely speaks twice when one sentence is enough.',
        'Has a habit of appearing exactly where trouble starts.',
        'Remembers boons with unnerving precision.'
    ])[1 + (((gs.i - 1) / 3) % 10)] AS note,
    (ARRAY['elder', 'ancilla', 'neonate', 'childe', 'ghoul'])[1 + ((gs.i - 1) % 5)] AS age_status,
    (ARRAY['brujah', 'gangrel', 'malkavian', 'nosferatu', 'toreador', 'tremere', 'ventrue'])[1 + ((gs.i - 1) % 7)] AS clan,
    (ARRAY['berlin', 'bremen', 'haarlem', 'hamburg', 'ostfriesland', 'sachsen', 'saarbrucken', 'thuringen'])[1 + ((gs.i - 1) % 8)] AS domain_name,
    'camarilla' AS sect,
    CASE
        WHEN ((gs.i - 1) % 5) = 0 THEN 'citizen'
        WHEN ((gs.i - 1) % 5) = 1 THEN 'citizen'
        WHEN ((gs.i - 1) % 5) = 2 THEN 'claimant'
        ELSE 'guest'
    END AS citizen_status,
    CASE
        WHEN ((gs.i - 1) % 3) = 0 THEN
            (ARRAY['prince', 'seneschal', 'keeper', 'sheriff', 'herold', 'scourge'])[1 + (((gs.i - 1) / 3) % 6)]
        ELSE NULL
    END AS title_name
FROM generate_series(1, ${person_count}) AS gs(i);

CREATE TEMP TABLE dev_person_versions AS
WITH inserted AS (
    INSERT INTO person (entity_id, privacy_ind, current_ind)
    SELECT person_entity_id, FALSE, TRUE
    FROM dev_people
    RETURNING id, entity_id
)
SELECT
    inserted.id,
    inserted.entity_id,
    dev_people.i,
    dev_people.first_name,
    dev_people.last_name,
    dev_people.alias,
    dev_people.note,
    dev_people.age_status,
    dev_people.clan,
    dev_people.domain_name,
    dev_people.sect,
    dev_people.citizen_status,
    dev_people.title_name
FROM inserted
JOIN dev_people
    ON dev_people.person_entity_id = inserted.entity_id;

INSERT INTO metadata (item_type, item_id)
SELECT 'person', id
FROM dev_person_versions;

CREATE TEMP TABLE dev_info_versions AS
WITH info_source AS (
    SELECT gen_random_uuid() AS info_entity_id, 'first_name' AS info_name, first_name AS value, entity_id AS person_entity_id
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'last_name', last_name, entity_id
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'alias', alias, entity_id
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'note', note, entity_id
    FROM dev_person_versions
),
inserted AS (
    INSERT INTO info (entity_id, index_id, value, person_entity_id, index_data_security_id, privacy_ind, current_ind)
    SELECT info_source.info_entity_id, index_info.id, info_source.value, info_source.person_entity_id, NULL, FALSE, TRUE
    FROM info_source
    JOIN index_info
        ON index_info.name = info_source.info_name
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'info', id
FROM dev_info_versions;

CREATE TEMP TABLE dev_base_tag_versions AS
WITH tag_source AS (
    SELECT gen_random_uuid() AS tag_entity_id, 'age_status' AS category_name, age_status AS tag_name, entity_id AS person_entity_id, NULL::UUID AS related_index_tag_id
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'clan', clan, entity_id, NULL::UUID
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'sect', sect, entity_id, NULL::UUID
    FROM dev_person_versions
    UNION ALL
    SELECT gen_random_uuid(), 'citizen_status', citizen_status, entity_id, domain_tag.id
    FROM dev_person_versions
    JOIN index_category citizen_category
        ON citizen_category.name = 'citizen_status'
    JOIN index_tag citizen_tag
        ON citizen_tag.name = dev_person_versions.citizen_status
       AND citizen_tag.category_id = citizen_category.id
    JOIN index_category domain_category
        ON domain_category.name = 'domain'
    JOIN index_tag domain_tag
        ON domain_tag.name = dev_person_versions.domain_name
       AND domain_tag.category_id = domain_category.id
    UNION ALL
    SELECT gen_random_uuid(), 'title', title_name, entity_id, domain_tag.id
    FROM dev_person_versions
    JOIN index_category title_category
        ON title_category.name = 'title'
    JOIN index_tag title_tag
        ON title_tag.name = dev_person_versions.title_name
       AND title_tag.category_id = title_category.id
    JOIN index_category domain_category
        ON domain_category.name = 'domain'
    JOIN index_tag domain_tag
        ON domain_tag.name = dev_person_versions.domain_name
       AND domain_tag.category_id = domain_category.id
    WHERE dev_person_versions.title_name IS NOT NULL
),
inserted AS (
    INSERT INTO tag (entity_id, index_id, person_entity_id, related_tag_entity_id, related_index_tag_id, index_data_security_id, privacy_ind, current_ind)
    SELECT
        tag_source.tag_entity_id,
        index_tag.id,
        tag_source.person_entity_id,
        NULL,
        tag_source.related_index_tag_id,
        NULL,
        FALSE,
        TRUE
    FROM tag_source
    JOIN index_category
        ON index_category.name = tag_source.category_name
    JOIN index_tag
        ON index_tag.name = tag_source.tag_name
       AND index_tag.category_id = index_category.id
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'tag', id
FROM dev_base_tag_versions;

CREATE TEMP TABLE dev_lineage_pairs AS
WITH elder_pool AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status = 'elder'
),
ancilla_children AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status = 'ancilla'
),
junior_pool AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status IN ('elder', 'ancilla')
),
junior_children AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status IN ('neonate', 'childe')
)
SELECT child.entity_id AS child_entity_id, sire.entity_id AS sire_entity_id
FROM ancilla_children child
JOIN elder_pool sire
    ON sire.domain_name = child.domain_name
   AND sire.rn = ((child.rn - 1) % (SELECT count(*) FROM elder_pool ep WHERE ep.domain_name = child.domain_name)) + 1
UNION ALL
SELECT child.entity_id AS child_entity_id, sire.entity_id AS sire_entity_id
FROM junior_children child
JOIN junior_pool sire
    ON sire.domain_name = child.domain_name
   AND sire.rn = ((child.rn - 1) % (SELECT count(*) FROM junior_pool jp WHERE jp.domain_name = child.domain_name)) + 1;

CREATE TEMP TABLE dev_lineage_tags AS
WITH source AS (
    SELECT gen_random_uuid() AS sire_tag_entity_id, gen_random_uuid() AS child_tag_entity_id, child_entity_id, sire_entity_id
    FROM dev_lineage_pairs
),
inserted AS (
    INSERT INTO tag (entity_id, index_id, person_entity_id, related_tag_entity_id, related_index_tag_id, index_data_security_id, privacy_ind, current_ind)
    SELECT source.sire_tag_entity_id, sire_index.id, source.sire_entity_id, NULL::UUID, NULL::UUID, NULL::UUID, FALSE, TRUE
    FROM source
    JOIN index_category lineage_category
        ON lineage_category.name = 'lineage'
    JOIN index_tag sire_index
        ON sire_index.name = 'sire'
       AND sire_index.category_id = lineage_category.id
    UNION ALL
    SELECT source.child_tag_entity_id, child_index.id, source.child_entity_id, source.sire_tag_entity_id, NULL::UUID, NULL::UUID, FALSE, TRUE
    FROM source
    JOIN index_category lineage_category
        ON lineage_category.name = 'lineage'
    JOIN index_tag child_index
        ON child_index.name = 'childe'
       AND child_index.category_id = lineage_category.id
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'tag', id
FROM dev_lineage_tags;

CREATE TEMP TABLE dev_blood_bond_pairs AS
WITH domitor_pool AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status <> 'ghoul'
),
ghoul_pool AS (
    SELECT entity_id, domain_name, row_number() OVER (PARTITION BY domain_name ORDER BY i) AS rn
    FROM dev_person_versions
    WHERE age_status = 'ghoul'
)
SELECT ghoul.entity_id AS ghoul_entity_id, domitor.entity_id AS domitor_entity_id
FROM ghoul_pool ghoul
JOIN domitor_pool domitor
    ON domitor.domain_name = ghoul.domain_name
   AND domitor.rn = ((ghoul.rn - 1) % (SELECT count(*) FROM domitor_pool dp WHERE dp.domain_name = ghoul.domain_name)) + 1;

CREATE TEMP TABLE dev_blood_bond_tags AS
WITH source AS (
    SELECT gen_random_uuid() AS domitor_tag_entity_id, gen_random_uuid() AS bonded_tag_entity_id, ghoul_entity_id, domitor_entity_id
    FROM dev_blood_bond_pairs
),
inserted AS (
    INSERT INTO tag (entity_id, index_id, person_entity_id, related_tag_entity_id, related_index_tag_id, index_data_security_id, privacy_ind, current_ind)
    SELECT source.domitor_tag_entity_id, domitor_index.id, source.domitor_entity_id, NULL::UUID, NULL::UUID, NULL::UUID, FALSE, TRUE
    FROM source
    JOIN index_category bond_category
        ON bond_category.name = 'blood_bond'
    JOIN index_tag domitor_index
        ON domitor_index.name = 'domitor'
       AND domitor_index.category_id = bond_category.id
    UNION ALL
    SELECT source.bonded_tag_entity_id, bonded_index.id, source.ghoul_entity_id, source.domitor_tag_entity_id, NULL::UUID, NULL::UUID, FALSE, TRUE
    FROM source
    JOIN index_category bond_category
        ON bond_category.name = 'blood_bond'
    JOIN index_tag bonded_index
        ON bonded_index.name = 'bonded'
       AND bonded_index.category_id = bond_category.id
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'tag', id
FROM dev_blood_bond_tags;

CREATE TEMP TABLE dev_boon_versions AS
WITH boon_source AS (
    SELECT
        gen_random_uuid() AS boon_entity_id,
        child_entity_id AS debtor_entity_id,
        sire_entity_id AS creditor_entity_id,
        (ARRAY['minor', 'medium', 'major', 'life'])[1 + ((row_number() OVER (ORDER BY child_entity_id)) - 1) % 4] AS boon_name,
        ('2025-01-01T20:00:00+00'::timestamptz + (((row_number() OVER (ORDER BY child_entity_id)) - 1) * INTERVAL '9 days')) AS granted_at
    FROM dev_lineage_pairs
    UNION ALL
    SELECT
        gen_random_uuid(),
        ghoul_entity_id,
        domitor_entity_id,
        'minor',
        ('2025-02-01T20:00:00+00'::timestamptz + (((row_number() OVER (ORDER BY ghoul_entity_id)) - 1) * INTERVAL '11 days'))
    FROM dev_blood_bond_pairs
),
limited AS (
    SELECT *
    FROM boon_source
    ORDER BY granted_at
    LIMIT ${boon_count}
),
inserted AS (
    INSERT INTO boon (entity_id, debtor_entity_id, creditor_entity_id, index_id, granted_at, fulfilled_at, created_by, index_data_security_id, privacy_ind, current_ind)
    SELECT limited.boon_entity_id, limited.debtor_entity_id, limited.creditor_entity_id, index_boon.id, limited.granted_at, NULL, NULL, NULL, FALSE, TRUE
    FROM limited
    JOIN index_boon
        ON index_boon.name = limited.boon_name
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'boon', id
FROM dev_boon_versions;

CREATE TEMP TABLE dev_event_hosts AS
SELECT
    entity_id AS host_entity_id,
    domain_name,
    first_name,
    title_name,
    row_number() OVER (ORDER BY i) AS rn
FROM dev_person_versions
WHERE title_name IS NOT NULL
LIMIT ${event_count};

CREATE TEMP TABLE dev_event_records AS
WITH event_source AS (
    SELECT
        gen_random_uuid() AS event_entity_id,
        host_entity_id,
        domain_name,
        first_name,
        rn,
        CASE (rn - 1) % 5
            WHEN 0 THEN 'Court of ' || INITCAP(domain_name)
            WHEN 1 THEN INITCAP(domain_name) || ' Ledger Night'
            WHEN 2 THEN 'Salon of ' || first_name
            WHEN 3 THEN INITCAP(domain_name) || ' Harpy Briefing'
            ELSE 'Midnight Assembly of ' || INITCAP(domain_name)
        END AS event_name,
        CASE (rn - 1) % 5
            WHEN 0 THEN INITCAP(domain_name) || ', Old Elysium Hall'
            WHEN 1 THEN INITCAP(domain_name) || ', River Archive'
            WHEN 2 THEN INITCAP(domain_name) || ', Conservatory Annex'
            WHEN 3 THEN INITCAP(domain_name) || ', Prince''s Gallery'
            ELSE INITCAP(domain_name) || ', Lantern Cellar'
        END AS address,
        ('2025-03-01'::date + (((rn - 1) * 7)::integer)) AS event_date
    FROM dev_event_hosts
),
inserted AS (
    INSERT INTO event (entity_id, name, address, event_date, start_time, end_time, domain_id, host_entity_id, description, url_en, url_de, url_nl, index_data_security_id, privacy_ind, current_ind)
    SELECT
        event_source.event_entity_id,
        event_source.event_name,
        event_source.address,
        event_source.event_date,
        (event_source.event_date::timestamp AT TIME ZONE 'UTC') + INTERVAL '19 hours',
        (event_source.event_date::timestamp AT TIME ZONE 'UTC') + INTERVAL '23 hours',
        domain_tag.id,
        event_source.host_entity_id,
        'Dev-seeded event for search, history, and participant testing.',
        NULL,
        NULL,
        NULL,
        NULL,
        FALSE,
        TRUE
    FROM event_source
    JOIN index_category domain_category
        ON domain_category.name = 'domain'
    JOIN index_tag domain_tag
        ON domain_tag.name = event_source.domain_name
       AND domain_tag.category_id = domain_category.id
    RETURNING id, entity_id, host_entity_id
)
SELECT id, entity_id, host_entity_id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'event', id
FROM dev_event_records;

CREATE TEMP TABLE dev_event_participant_versions AS
WITH candidate_rows AS (
    SELECT
        dev_event_records.id AS event_id,
        dev_event_records.entity_id AS event_entity_id,
        participant.entity_id AS participant_entity_id,
        row_number() OVER (PARTITION BY dev_event_records.entity_id ORDER BY participant.i) AS participant_rank
    FROM dev_event_records
    JOIN dev_person_versions host
        ON host.entity_id = dev_event_records.host_entity_id
    JOIN dev_person_versions participant
        ON participant.entity_id <> dev_event_records.host_entity_id
       AND participant.domain_name = host.domain_name
),
limited AS (
    SELECT *
    FROM candidate_rows
    WHERE participant_rank <= 4
),
inserted AS (
    INSERT INTO event_participant (entity_id, event_entity_id, participant_entity_id, status, current_ind)
    SELECT
        gen_random_uuid(),
        limited.event_entity_id,
        limited.participant_entity_id,
        CASE limited.participant_rank
            WHEN 1 THEN 'confirmed'
            WHEN 2 THEN 'confirmed'
            WHEN 3 THEN 'maybe'
            ELSE 'invited'
        END,
        TRUE
    FROM limited
    RETURNING id
)
SELECT id
FROM inserted;

INSERT INTO metadata (item_type, item_id)
SELECT 'event_participant', id
FROM dev_event_participant_versions;

WITH seeded_user AS (
    INSERT INTO users (username, display_name, password_hash, email, language_id, active)
    SELECT
        '${seeded_username}',
        '${seeded_username}',
        '${seeded_password_hash}',
        NULLIF('${seeded_email}', ''),
        'EN',
        TRUE
    WHERE NULLIF('${seeded_username}', '') IS NOT NULL
      AND NULLIF('${seeded_password_hash}', '') IS NOT NULL
    ON CONFLICT (username) DO UPDATE
        SET display_name = EXCLUDED.display_name,
            password_hash = EXCLUDED.password_hash,
            email = EXCLUDED.email,
            language_id = EXCLUDED.language_id,
            active = EXCLUDED.active,
            updated_at = NOW()
    RETURNING id
)
INSERT INTO user_permission (id, user_id, index_user_permission_id)
SELECT gen_random_uuid(), seeded_user.id, index_user_permission.id
FROM seeded_user
JOIN index_user_permission
    ON index_user_permission.name = 'Admin'
ON CONFLICT (user_id, index_user_permission_id) DO NOTHING;

DROP TABLE IF EXISTS dev_event_participant_versions;
DROP TABLE IF EXISTS dev_event_records;
DROP TABLE IF EXISTS dev_event_hosts;
DROP TABLE IF EXISTS dev_boon_versions;
DROP TABLE IF EXISTS dev_blood_bond_tags;
DROP TABLE IF EXISTS dev_blood_bond_pairs;
DROP TABLE IF EXISTS dev_lineage_tags;
DROP TABLE IF EXISTS dev_lineage_pairs;
DROP TABLE IF EXISTS dev_base_tag_versions;
DROP TABLE IF EXISTS dev_info_versions;
DROP TABLE IF EXISTS dev_person_versions;
DROP TABLE IF EXISTS dev_people;
