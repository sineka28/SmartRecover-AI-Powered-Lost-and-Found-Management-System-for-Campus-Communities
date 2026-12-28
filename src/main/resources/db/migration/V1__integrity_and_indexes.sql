-- SmartRecover idempotent PostgreSQL integrity & performance migration.
-- Safe to run on existing databases: uses IF NOT EXISTS and never drops/deletes rows.

-- 1. Optimistic locking columns
ALTER TABLE claims ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
ALTER TABLE found_items ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

-- 2. Performance indexes for foreign keys, status filters, and ordering
CREATE INDEX IF NOT EXISTS idx_lost_items_user_id ON lost_items (user_id);
CREATE INDEX IF NOT EXISTS idx_lost_items_status_created ON lost_items (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_found_items_user_id ON found_items (user_id);
CREATE INDEX IF NOT EXISTS idx_found_items_status_created ON found_items (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_matches_lost_item ON matches (lost_item_id);
CREATE INDEX IF NOT EXISTS idx_matches_found_item ON matches (found_item_id);
CREATE INDEX IF NOT EXISTS idx_matches_status ON matches (status);

CREATE INDEX IF NOT EXISTS idx_claims_user_id ON claims (user_id);
CREATE INDEX IF NOT EXISTS idx_claims_found_item_id ON claims (found_item_id);
CREATE INDEX IF NOT EXISTS idx_claims_status_created ON claims (status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_notifications_user_read_created ON notifications (user_id, is_read, created_at DESC);

-- 3. Partial unique indexes enforcing claim & match integrity at the DB level
CREATE UNIQUE INDEX IF NOT EXISTS idx_claims_active_unique
    ON claims (user_id, found_item_id)
    WHERE status IN ('PENDING', 'APPROVED');

CREATE UNIQUE INDEX IF NOT EXISTS idx_claims_single_approved
    ON claims (found_item_id)
    WHERE status = 'APPROVED';

CREATE UNIQUE INDEX IF NOT EXISTS idx_matches_unique_pair
    ON matches (lost_item_id, found_item_id);
