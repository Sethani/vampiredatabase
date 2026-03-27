ALTER TABLE user_person_search_layout
    ADD COLUMN show_badges BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN is_shared BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN is_global_default BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE user_person_search_layout
    DROP CONSTRAINT IF EXISTS user_person_search_layout_user_id_name_key;

DROP INDEX IF EXISTS uq_user_person_search_layout_default;

ALTER TABLE user_person_search_layout
    ADD CONSTRAINT ck_user_person_search_layout_shared_default
        CHECK (NOT is_shared OR NOT is_default),
    ADD CONSTRAINT ck_user_person_search_layout_global_default
        CHECK (NOT is_global_default OR is_shared);

CREATE UNIQUE INDEX uq_user_person_search_layout_default
    ON user_person_search_layout (user_id)
    WHERE is_default AND NOT is_shared;

CREATE UNIQUE INDEX uq_user_person_search_layout_personal_name
    ON user_person_search_layout (user_id, name)
    WHERE NOT is_shared;

CREATE UNIQUE INDEX uq_user_person_search_layout_shared_name
    ON user_person_search_layout (name)
    WHERE is_shared;

CREATE UNIQUE INDEX uq_user_person_search_layout_global_default
    ON user_person_search_layout ((TRUE))
    WHERE is_global_default;
