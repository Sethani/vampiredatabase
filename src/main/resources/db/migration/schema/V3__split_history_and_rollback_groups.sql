ALTER TABLE metadata
    DROP CONSTRAINT fk_metadata_created_change_set,
    DROP CONSTRAINT fk_metadata_deleted_change_set;

ALTER TABLE change_set
    RENAME TO history_group;

DROP INDEX IF EXISTS idx_change_set_occurred_at;
CREATE INDEX idx_history_group_occurred_at ON history_group (occurred_at DESC);

CREATE TABLE rollback_group (
    id UUID PRIMARY KEY,
    history_group_id UUID NOT NULL REFERENCES history_group (id) ON DELETE CASCADE
);

CREATE TABLE rollback_group_person (
    rollback_group_id UUID NOT NULL REFERENCES rollback_group (id) ON DELETE CASCADE,
    person_entity_id UUID NOT NULL,
    PRIMARY KEY (rollback_group_id, person_entity_id)
);

CREATE TABLE change_set (
    id UUID PRIMARY KEY,
    rollback_group_id UUID NOT NULL REFERENCES rollback_group (id) ON DELETE CASCADE,
    person_entity_id UUID
);

CREATE TEMP TABLE metadata_owner_person AS
SELECT
    metadata.id AS metadata_id,
    CASE
        WHEN metadata.item_type = 'person' THEN person.entity_id
        WHEN metadata.item_type = 'info' THEN info_person.entity_id
        WHEN metadata.item_type = 'tag' THEN tag_person.entity_id
        WHEN metadata.item_type = 'event_participant' THEN event_participant.participant_entity_id
        ELSE NULL
    END AS person_entity_id
FROM metadata
         LEFT JOIN person
                   ON metadata.item_type = 'person'
                       AND metadata.item_id = person.id
         LEFT JOIN info
                   ON metadata.item_type = 'info'
                       AND metadata.item_id = info.id
         LEFT JOIN person info_person
                   ON info.person_id = info_person.id
         LEFT JOIN tag
                   ON metadata.item_type = 'tag'
                       AND metadata.item_id = tag.id
         LEFT JOIN person tag_person
                   ON tag.person_id = tag_person.id
         LEFT JOIN event_participant
                   ON metadata.item_type = 'event_participant'
                       AND metadata.item_id = event_participant.id;

CREATE TEMP TABLE history_group_owner_person AS
SELECT DISTINCT history_group_id, person_entity_id
FROM (
         SELECT metadata.created_change_set_id AS history_group_id, metadata_owner_person.person_entity_id
         FROM metadata
                  JOIN metadata_owner_person
                       ON metadata_owner_person.metadata_id = metadata.id
         WHERE metadata.created_change_set_id IS NOT NULL

         UNION

         SELECT metadata.deleted_change_set_id AS history_group_id, metadata_owner_person.person_entity_id
         FROM metadata
                  JOIN metadata_owner_person
                       ON metadata_owner_person.metadata_id = metadata.id
         WHERE metadata.deleted_change_set_id IS NOT NULL
     ) owner_person
WHERE history_group_id IS NOT NULL
  AND person_entity_id IS NOT NULL;

INSERT INTO rollback_group (id, history_group_id)
SELECT id, id
FROM history_group;

INSERT INTO rollback_group_person (rollback_group_id, person_entity_id)
SELECT DISTINCT history_group_id, person_entity_id
FROM (
         SELECT metadata.created_change_set_id AS history_group_id, metadata_owner_person.person_entity_id
         FROM metadata
                  JOIN metadata_owner_person
                       ON metadata_owner_person.metadata_id = metadata.id
         WHERE metadata.created_change_set_id IS NOT NULL
           AND metadata_owner_person.person_entity_id IS NOT NULL

         UNION

         SELECT metadata.deleted_change_set_id AS history_group_id, metadata_owner_person.person_entity_id
         FROM metadata
                  JOIN metadata_owner_person
                       ON metadata_owner_person.metadata_id = metadata.id
         WHERE metadata.deleted_change_set_id IS NOT NULL
           AND metadata_owner_person.person_entity_id IS NOT NULL

         UNION

         SELECT metadata.created_change_set_id AS history_group_id, related_person.entity_id
         FROM metadata
                  JOIN tag
                       ON metadata.item_type = 'tag'
                           AND metadata.item_id = tag.id
                  JOIN tag related_tag
                       ON related_tag.id = tag.related_tag_id
                  JOIN person related_person
                       ON related_person.id = related_tag.person_id
         WHERE metadata.created_change_set_id IS NOT NULL

         UNION

         SELECT metadata.deleted_change_set_id AS history_group_id, related_person.entity_id
         FROM metadata
                  JOIN tag
                       ON metadata.item_type = 'tag'
                           AND metadata.item_id = tag.id
                  JOIN tag related_tag
                       ON related_tag.id = tag.related_tag_id
                  JOIN person related_person
                       ON related_person.id = related_tag.person_id
         WHERE metadata.deleted_change_set_id IS NOT NULL
     ) affected_person
WHERE history_group_id IS NOT NULL
  AND person_entity_id IS NOT NULL;

CREATE TEMP TABLE history_group_change_set_map AS
SELECT history_group_id, person_entity_id, gen_random_uuid() AS change_set_id
FROM history_group_owner_person;

INSERT INTO history_group_change_set_map (history_group_id, person_entity_id, change_set_id)
SELECT history_group.id, NULL, gen_random_uuid()
FROM history_group
WHERE NOT EXISTS(
    SELECT 1
    FROM history_group_owner_person
    WHERE history_group_owner_person.history_group_id = history_group.id
);

INSERT INTO change_set (id, rollback_group_id, person_entity_id)
SELECT change_set_id, history_group_id, person_entity_id
FROM history_group_change_set_map;

UPDATE metadata
SET created_change_set_id = history_group_change_set_map.change_set_id
FROM metadata_owner_person,
     history_group_change_set_map
WHERE metadata_owner_person.metadata_id = metadata.id
  AND history_group_change_set_map.history_group_id = metadata.created_change_set_id
  AND history_group_change_set_map.person_entity_id IS NOT DISTINCT FROM metadata_owner_person.person_entity_id
  AND metadata.created_change_set_id IS NOT NULL;

UPDATE metadata
SET deleted_change_set_id = history_group_change_set_map.change_set_id
FROM metadata_owner_person,
     history_group_change_set_map
WHERE metadata_owner_person.metadata_id = metadata.id
  AND history_group_change_set_map.history_group_id = metadata.deleted_change_set_id
  AND history_group_change_set_map.person_entity_id IS NOT DISTINCT FROM metadata_owner_person.person_entity_id
  AND metadata.deleted_change_set_id IS NOT NULL;

ALTER TABLE metadata
    ADD CONSTRAINT fk_metadata_created_change_set
        FOREIGN KEY (created_change_set_id) REFERENCES change_set (id),
    ADD CONSTRAINT fk_metadata_deleted_change_set
        FOREIGN KEY (deleted_change_set_id) REFERENCES change_set (id);

CREATE INDEX idx_rollback_group_history_group_id ON rollback_group (history_group_id);
CREATE INDEX idx_rollback_group_person_person_entity_id ON rollback_group_person (person_entity_id);
CREATE INDEX idx_change_set_rollback_group_id ON change_set (rollback_group_id);
CREATE INDEX idx_change_set_person_entity_id ON change_set (person_entity_id);
CREATE UNIQUE INDEX uq_change_set_rollback_group_person
    ON change_set (rollback_group_id, person_entity_id)
    WHERE person_entity_id IS NOT NULL;
