CREATE TABLE change_set (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    occurred_at TIMESTAMPTZ NOT NULL,
    actor_user_id UUID REFERENCES users (id) ON DELETE SET NULL
);

ALTER TABLE metadata
    ADD COLUMN created_change_set_id UUID,
    ADD COLUMN deleted_change_set_id UUID;

INSERT INTO change_set (id, occurred_at, actor_user_id)
SELECT gen_random_uuid(), event.occurred_at, event.actor_user_id
FROM (
    SELECT DISTINCT seen_from AS occurred_at, created_by AS actor_user_id
    FROM metadata
    UNION
    SELECT DISTINCT seen_until AS occurred_at, deleted_by AS actor_user_id
    FROM metadata
    WHERE deleted_by IS NOT NULL
      AND seen_until <> TIMESTAMPTZ '9999-12-31 00:00:00+00'
) event;

UPDATE metadata
SET created_change_set_id = change_set.id
FROM change_set
WHERE change_set.occurred_at = metadata.seen_from
  AND change_set.actor_user_id IS NOT DISTINCT FROM metadata.created_by;

UPDATE metadata
SET deleted_change_set_id = change_set.id
FROM change_set
WHERE change_set.occurred_at = metadata.seen_until
  AND change_set.actor_user_id IS NOT DISTINCT FROM metadata.deleted_by
  AND metadata.seen_until <> TIMESTAMPTZ '9999-12-31 00:00:00+00';

ALTER TABLE metadata
    ADD CONSTRAINT fk_metadata_created_change_set
        FOREIGN KEY (created_change_set_id) REFERENCES change_set (id),
    ADD CONSTRAINT fk_metadata_deleted_change_set
        FOREIGN KEY (deleted_change_set_id) REFERENCES change_set (id);

CREATE INDEX idx_change_set_occurred_at ON change_set (occurred_at DESC);
CREATE INDEX idx_metadata_created_change_set_id ON metadata (created_change_set_id);
CREATE INDEX idx_metadata_deleted_change_set_id ON metadata (deleted_change_set_id);
