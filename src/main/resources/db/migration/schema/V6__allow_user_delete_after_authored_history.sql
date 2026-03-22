ALTER TABLE metadata
    DROP CONSTRAINT IF EXISTS fk_metadata_created_by,
    DROP CONSTRAINT IF EXISTS fk_metadata_deleted_by;

ALTER TABLE metadata
    ADD CONSTRAINT fk_metadata_created_by
        FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT fk_metadata_deleted_by
        FOREIGN KEY (deleted_by) REFERENCES users (id) ON DELETE SET NULL;

ALTER TABLE boon
    DROP CONSTRAINT IF EXISTS fk_boon_created_by,
    ALTER COLUMN created_by DROP NOT NULL;

ALTER TABLE boon
    ADD CONSTRAINT fk_boon_created_by
        FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE SET NULL;
