DO $$
DECLARE
    open_ended CONSTANT TIMESTAMPTZ := TIMESTAMPTZ '9999-12-31 00:00:00+00';
    seed_seen_from CONSTANT TIMESTAMPTZ := TIMESTAMPTZ '2026-01-15 19:00:00+00';

    first_name_info_id UUID;
    last_name_info_id UUID;
    appearance_info_id UUID;

    camarilla_tag_id UUID;
    elder_tag_index_id UUID;
    ancilla_tag_index_id UUID;
    sheriff_tag_index_id UUID;
    utrecht_tag_index_id UUID;
    sire_tag_index_id UUID;
    childe_tag_index_id UUID;
    domitor_tag_index_id UUID;
    ghoul_tag_index_id UUID;
    ventrue_tag_index_id UUID;
    toreador_tag_index_id UUID;
    gangrel_tag_index_id UUID;
    tremere_tag_index_id UUID;

    wilhelm_person_version_id UUID := '00000000-0000-0000-0000-000000000101';
    wilhelm_person_entity_id  UUID := '10000000-0000-0000-0000-000000000101';
    andreas_person_version_id UUID := '00000000-0000-0000-0000-000000000102';
    andreas_person_entity_id  UUID := '10000000-0000-0000-0000-000000000102';
    marcus_person_version_id UUID := '00000000-0000-0000-0000-000000000103';
    marcus_person_entity_id  UUID := '10000000-0000-0000-0000-000000000103';
    elodie_person_version_id UUID := '00000000-0000-0000-0000-000000000104';
    elodie_person_entity_id  UUID := '10000000-0000-0000-0000-000000000104';
    quinn_person_version_id UUID := '00000000-0000-0000-0000-000000000105';
    quinn_person_entity_id  UUID := '10000000-0000-0000-0000-000000000105';
    david_person_version_id UUID := '00000000-0000-0000-0000-000000000106';
    david_person_entity_id  UUID := '10000000-0000-0000-0000-000000000106';
    clara_person_version_id UUID := '00000000-0000-0000-0000-000000000107';
    clara_person_entity_id  UUID := '10000000-0000-0000-0000-000000000107';

    wilhelm_elder_tag_version_id UUID := '20000000-0000-0000-0000-000000000201';
    wilhelm_elder_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000201';
    andreas_ancilla_tag_version_id UUID := '20000000-0000-0000-0000-000000000202';
    andreas_ancilla_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000202';
    marcus_ancilla_tag_version_id UUID := '20000000-0000-0000-0000-000000000203';
    marcus_ancilla_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000203';
    elodie_sheriff_tag_version_id UUID := '20000000-0000-0000-0000-000000000204';
    elodie_sheriff_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000204';
    quinn_domitor_tag_version_id UUID := '20000000-0000-0000-0000-000000000205';
    quinn_domitor_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000205';
    david_ghoul_tag_version_id UUID := '20000000-0000-0000-0000-000000000206';
    david_ghoul_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000206';
    quinn_sire_tag_version_id UUID := '20000000-0000-0000-0000-000000000207';
    quinn_sire_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000207';
    clara_childe_tag_version_id UUID := '20000000-0000-0000-0000-000000000208';
    clara_childe_tag_entity_id  UUID := '21000000-0000-0000-0000-000000000208';
BEGIN
    SELECT id INTO first_name_info_id FROM index_info WHERE name = 'first_name';
    SELECT id INTO last_name_info_id FROM index_info WHERE name = 'last_name';
    SELECT id INTO appearance_info_id FROM index_info WHERE name = 'appearance';

    SELECT id INTO camarilla_tag_id FROM index_tag WHERE name = 'camarilla';
    SELECT id INTO elder_tag_index_id FROM index_tag WHERE name = 'elder';
    SELECT id INTO ancilla_tag_index_id FROM index_tag WHERE name = 'ancilla';
    SELECT id INTO sheriff_tag_index_id FROM index_tag WHERE name = 'sheriff';
    SELECT id INTO utrecht_tag_index_id FROM index_tag WHERE name = 'utrecht';
    SELECT id INTO sire_tag_index_id FROM index_tag WHERE name = 'sire';
    SELECT id INTO childe_tag_index_id FROM index_tag WHERE name = 'childe';
    SELECT id INTO domitor_tag_index_id FROM index_tag WHERE name = 'domitor';
    SELECT id INTO ghoul_tag_index_id FROM index_tag WHERE name = 'ghoul';
    SELECT id INTO ventrue_tag_index_id FROM index_tag WHERE name = 'ventrue';
    SELECT id INTO toreador_tag_index_id FROM index_tag WHERE name = 'toreador';
    SELECT id INTO gangrel_tag_index_id FROM index_tag WHERE name = 'gangrel';
    SELECT id INTO tremere_tag_index_id FROM index_tag WHERE name = 'tremere';

    INSERT INTO person (id, entity_id, privacy_ind, current_ind)
    VALUES
        (wilhelm_person_version_id, wilhelm_person_entity_id, FALSE, TRUE),
        (andreas_person_version_id, andreas_person_entity_id, FALSE, TRUE),
        (marcus_person_version_id, marcus_person_entity_id, FALSE, TRUE),
        (elodie_person_version_id, elodie_person_entity_id, FALSE, TRUE),
        (quinn_person_version_id, quinn_person_entity_id, FALSE, TRUE),
        (david_person_version_id, david_person_entity_id, FALSE, TRUE),
        (clara_person_version_id, clara_person_entity_id, FALSE, TRUE);

    INSERT INTO metadata (item_type, item_id, seen_from, seen_until)
    VALUES
        ('person', wilhelm_person_version_id, seed_seen_from, open_ended),
        ('person', andreas_person_version_id, seed_seen_from, open_ended),
        ('person', marcus_person_version_id, seed_seen_from, open_ended),
        ('person', elodie_person_version_id, seed_seen_from, open_ended),
        ('person', quinn_person_version_id, seed_seen_from, open_ended),
        ('person', david_person_version_id, seed_seen_from, open_ended),
        ('person', clara_person_version_id, seed_seen_from, open_ended);

    INSERT INTO info (id, entity_id, index_id, value, person_id, privacy_ind, current_ind)
    VALUES
        ('30000000-0000-0000-0000-000000000301', '31000000-0000-0000-0000-000000000301', first_name_info_id, 'Wilhelm', wilhelm_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000302', '31000000-0000-0000-0000-000000000302', last_name_info_id, 'van Rijn', wilhelm_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000303', '31000000-0000-0000-0000-000000000303', first_name_info_id, 'Andreas', andreas_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000304', '31000000-0000-0000-0000-000000000304', last_name_info_id, 'Backlund', andreas_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000305', '31000000-0000-0000-0000-000000000305', first_name_info_id, 'Marcus', marcus_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000306', '31000000-0000-0000-0000-000000000306', last_name_info_id, 'Vale', marcus_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000307', '31000000-0000-0000-0000-000000000307', first_name_info_id, 'Elodie', elodie_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000308', '31000000-0000-0000-0000-000000000308', last_name_info_id, 'Durand', elodie_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000309', '31000000-0000-0000-0000-000000000309', first_name_info_id, 'Quinn', quinn_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000310', '31000000-0000-0000-0000-000000000310', last_name_info_id, 'Ashdown', quinn_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000311', '31000000-0000-0000-0000-000000000311', first_name_info_id, 'David', david_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000312', '31000000-0000-0000-0000-000000000312', last_name_info_id, 'Miller', david_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000313', '31000000-0000-0000-0000-000000000313', first_name_info_id, 'Clara', clara_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000314', '31000000-0000-0000-0000-000000000314', last_name_info_id, 'Mercier', clara_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000315', '31000000-0000-0000-0000-000000000315', appearance_info_id, 'A composed elder with a precise old-world wardrobe.', wilhelm_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000316', '31000000-0000-0000-0000-000000000316', appearance_info_id, 'Always looks ready to deliver a report to someone important.', andreas_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000317', '31000000-0000-0000-0000-000000000317', appearance_info_id, 'Keeps the peace in Utrecht with a patient stare and a measured voice.', elodie_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000318', '31000000-0000-0000-0000-000000000318', appearance_info_id, 'Looks like someone who is always making three plans at once.', quinn_person_version_id, FALSE, TRUE),
        ('30000000-0000-0000-0000-000000000319', '31000000-0000-0000-0000-000000000319', appearance_info_id, 'Too alert for a servant, but too careful to look anyone in the eye for long.', david_person_version_id, FALSE, TRUE);

    INSERT INTO metadata (item_type, item_id, seen_from, seen_until)
    SELECT 'info', info_id, seed_seen_from, open_ended
    FROM (
        VALUES
            ('30000000-0000-0000-0000-000000000301'::UUID),
            ('30000000-0000-0000-0000-000000000302'::UUID),
            ('30000000-0000-0000-0000-000000000303'::UUID),
            ('30000000-0000-0000-0000-000000000304'::UUID),
            ('30000000-0000-0000-0000-000000000305'::UUID),
            ('30000000-0000-0000-0000-000000000306'::UUID),
            ('30000000-0000-0000-0000-000000000307'::UUID),
            ('30000000-0000-0000-0000-000000000308'::UUID),
            ('30000000-0000-0000-0000-000000000309'::UUID),
            ('30000000-0000-0000-0000-000000000310'::UUID),
            ('30000000-0000-0000-0000-000000000311'::UUID),
            ('30000000-0000-0000-0000-000000000312'::UUID),
            ('30000000-0000-0000-0000-000000000313'::UUID),
            ('30000000-0000-0000-0000-000000000314'::UUID),
            ('30000000-0000-0000-0000-000000000315'::UUID),
            ('30000000-0000-0000-0000-000000000316'::UUID),
            ('30000000-0000-0000-0000-000000000317'::UUID),
            ('30000000-0000-0000-0000-000000000318'::UUID),
            ('30000000-0000-0000-0000-000000000319'::UUID)
    ) AS seed_infos(info_id);

    INSERT INTO tag (
        id,
        entity_id,
        index_id,
        person_id,
        related_tag_id,
        related_index_tag_id,
        privacy_ind,
        current_ind)
    VALUES
        ('20000000-0000-0000-0000-000000000211', '21000000-0000-0000-0000-000000000211', camarilla_tag_id, wilhelm_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000212', '21000000-0000-0000-0000-000000000212', camarilla_tag_id, andreas_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000213', '21000000-0000-0000-0000-000000000213', camarilla_tag_id, marcus_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000214', '21000000-0000-0000-0000-000000000214', camarilla_tag_id, elodie_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000215', '21000000-0000-0000-0000-000000000215', camarilla_tag_id, quinn_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000216', '21000000-0000-0000-0000-000000000216', ventrue_tag_index_id, wilhelm_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000217', '21000000-0000-0000-0000-000000000217', toreador_tag_index_id, andreas_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000218', '21000000-0000-0000-0000-000000000218', gangrel_tag_index_id, elodie_person_version_id, NULL, NULL, FALSE, TRUE),
        ('20000000-0000-0000-0000-000000000219', '21000000-0000-0000-0000-000000000219', tremere_tag_index_id, quinn_person_version_id, NULL, NULL, FALSE, TRUE),
        (wilhelm_elder_tag_version_id, wilhelm_elder_tag_entity_id, elder_tag_index_id, wilhelm_person_version_id, NULL, NULL, FALSE, TRUE),
        (andreas_ancilla_tag_version_id, andreas_ancilla_tag_entity_id, ancilla_tag_index_id, andreas_person_version_id, wilhelm_elder_tag_version_id, NULL, FALSE, TRUE),
        (marcus_ancilla_tag_version_id, marcus_ancilla_tag_entity_id, ancilla_tag_index_id, marcus_person_version_id, wilhelm_elder_tag_version_id, NULL, FALSE, TRUE),
        (elodie_sheriff_tag_version_id, elodie_sheriff_tag_entity_id, sheriff_tag_index_id, elodie_person_version_id, NULL, utrecht_tag_index_id, FALSE, TRUE),
        (quinn_domitor_tag_version_id, quinn_domitor_tag_entity_id, domitor_tag_index_id, quinn_person_version_id, NULL, NULL, FALSE, TRUE),
        (david_ghoul_tag_version_id, david_ghoul_tag_entity_id, ghoul_tag_index_id, david_person_version_id, quinn_domitor_tag_version_id, NULL, FALSE, TRUE),
        (quinn_sire_tag_version_id, quinn_sire_tag_entity_id, sire_tag_index_id, quinn_person_version_id, NULL, NULL, FALSE, TRUE),
        (clara_childe_tag_version_id, clara_childe_tag_entity_id, childe_tag_index_id, clara_person_version_id, quinn_sire_tag_version_id, NULL, FALSE, TRUE);

    INSERT INTO metadata (item_type, item_id, seen_from, seen_until)
    SELECT 'tag', tag_id, seed_seen_from, open_ended
    FROM (
        VALUES
            ('20000000-0000-0000-0000-000000000211'::UUID),
            ('20000000-0000-0000-0000-000000000212'::UUID),
            ('20000000-0000-0000-0000-000000000213'::UUID),
            ('20000000-0000-0000-0000-000000000214'::UUID),
            ('20000000-0000-0000-0000-000000000215'::UUID),
            ('20000000-0000-0000-0000-000000000216'::UUID),
            ('20000000-0000-0000-0000-000000000217'::UUID),
            ('20000000-0000-0000-0000-000000000218'::UUID),
            ('20000000-0000-0000-0000-000000000219'::UUID),
            (wilhelm_elder_tag_version_id),
            (andreas_ancilla_tag_version_id),
            (marcus_ancilla_tag_version_id),
            (elodie_sheriff_tag_version_id),
            (quinn_domitor_tag_version_id),
            (david_ghoul_tag_version_id),
            (quinn_sire_tag_version_id),
            (clara_childe_tag_version_id)
    ) AS seed_tags(tag_id);
END $$;
