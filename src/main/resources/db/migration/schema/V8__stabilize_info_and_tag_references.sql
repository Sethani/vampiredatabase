ALTER TABLE info
    ADD COLUMN person_entity_id UUID;

UPDATE info
SET person_entity_id = person.entity_id
FROM person
WHERE person.id = info.person_id;

ALTER TABLE info
    ALTER COLUMN person_entity_id SET NOT NULL;

CREATE INDEX idx_info_person_entity_id ON info (person_entity_id);

ALTER TABLE tag
    ADD COLUMN person_entity_id UUID,
    ADD COLUMN related_tag_entity_id UUID;

UPDATE tag
SET person_entity_id = person.entity_id
FROM person
WHERE person.id = tag.person_id;

UPDATE tag
SET related_tag_entity_id = related_tag.entity_id
FROM tag related_tag
WHERE related_tag.id = tag.related_tag_id;

ALTER TABLE tag
    ALTER COLUMN person_entity_id SET NOT NULL;

CREATE INDEX idx_tag_person_entity_id ON tag (person_entity_id);
CREATE INDEX idx_tag_related_tag_entity_id ON tag (related_tag_entity_id);
