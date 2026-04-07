ALTER TABLE event_participant
    ADD COLUMN hospitality_granted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN hospitality_comment TEXT;
