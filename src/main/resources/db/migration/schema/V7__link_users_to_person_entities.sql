ALTER TABLE users
    ADD COLUMN person_entity_id UUID;

UPDATE users
SET person_entity_id = person.entity_id
FROM person
WHERE users.person_id = person.id;

ALTER TABLE users
    DROP CONSTRAINT IF EXISTS fk_users_person,
    DROP COLUMN person_id;
