CREATE TABLE rollback_group_target (
    rollback_group_id UUID NOT NULL REFERENCES rollback_group (id) ON DELETE CASCADE,
    target_type TEXT NOT NULL,
    target_entity_id UUID NOT NULL,
    PRIMARY KEY (rollback_group_id, target_type, target_entity_id)
);

ALTER TABLE change_set
    ADD COLUMN owner_type TEXT,
    ADD COLUMN owner_entity_id UUID;

INSERT INTO rollback_group_target (rollback_group_id, target_type, target_entity_id)
SELECT rollback_group_id, 'person', person_entity_id
FROM rollback_group_person;

UPDATE change_set
SET owner_type = 'person',
    owner_entity_id = person_entity_id
WHERE person_entity_id IS NOT NULL;

CREATE TEMP TABLE event_participant_change_set_owner AS
SELECT DISTINCT
    change_set.id AS change_set_id,
    event_participant.event_entity_id
FROM change_set
         JOIN metadata
              ON metadata.created_change_set_id = change_set.id
                  OR metadata.deleted_change_set_id = change_set.id
         JOIN event_participant
              ON metadata.item_type = 'event_participant'
                  AND metadata.item_id = event_participant.id;

UPDATE change_set
SET owner_type = 'event',
    owner_entity_id = event_participant_change_set_owner.event_entity_id
FROM event_participant_change_set_owner
WHERE event_participant_change_set_owner.change_set_id = change_set.id;

DELETE FROM rollback_group_target
USING rollback_group,
      change_set,
      event_participant_change_set_owner
WHERE rollback_group_target.rollback_group_id = rollback_group.id
  AND change_set.rollback_group_id = rollback_group.id
  AND event_participant_change_set_owner.change_set_id = change_set.id;

INSERT INTO rollback_group_target (rollback_group_id, target_type, target_entity_id)
SELECT DISTINCT change_set.rollback_group_id, 'event', event_participant_change_set_owner.event_entity_id
FROM change_set
         JOIN event_participant_change_set_owner
              ON event_participant_change_set_owner.change_set_id = change_set.id;

ALTER TABLE change_set
    ALTER COLUMN owner_type SET NOT NULL;

CREATE INDEX idx_rollback_group_target_target_lookup
    ON rollback_group_target (target_type, target_entity_id);
CREATE INDEX idx_change_set_owner_lookup
    ON change_set (owner_type, owner_entity_id);

DROP INDEX IF EXISTS idx_rollback_group_person_person_entity_id;
DROP TABLE rollback_group_person;

DROP INDEX IF EXISTS idx_change_set_person_entity_id;
DROP INDEX IF EXISTS uq_change_set_rollback_group_person;
ALTER TABLE change_set
    DROP COLUMN person_entity_id;

ALTER TABLE event
    ADD COLUMN host_entity_id UUID;

UPDATE event
SET host_entity_id = person.entity_id
FROM person
WHERE person.id = event.host_id;

ALTER TABLE event
    DROP CONSTRAINT IF EXISTS fk_event_host;

ALTER TABLE boon
    ADD COLUMN debtor_entity_id UUID,
    ADD COLUMN creditor_entity_id UUID;

UPDATE boon
SET debtor_entity_id = debtor.entity_id,
    creditor_entity_id = creditor.entity_id
FROM person debtor,
     person creditor
WHERE debtor.id = boon.debtor_id
  AND creditor.id = boon.creditor_id;

ALTER TABLE boon
    ALTER COLUMN debtor_entity_id SET NOT NULL,
    ALTER COLUMN creditor_entity_id SET NOT NULL,
    DROP CONSTRAINT IF EXISTS fk_boon_debter,
    DROP CONSTRAINT IF EXISTS fk_boon_crediter,
    ALTER COLUMN debtor_id DROP NOT NULL,
    ALTER COLUMN creditor_id DROP NOT NULL;

ALTER TABLE event_participant
    DROP CONSTRAINT IF EXISTS fk_event_participant_event,
    DROP CONSTRAINT IF EXISTS fk_event_participant_person,
    ALTER COLUMN event_id DROP NOT NULL,
    ALTER COLUMN participant_id DROP NOT NULL;
