package com.smartrecover.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Applies idempotent PostgreSQL integrity constraints and indexes on startup
 * without destroying any existing records (works alongside Hibernate ddl-auto=update).
 */
@Component
@Profile("!test")
public class DatabaseMigrationRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseMigrationRunner.class);

    private static final List<String> MIGRATION_STATEMENTS = List.of(
            "ALTER TABLE claims ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0",
            "ALTER TABLE found_items ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0",
            "CREATE INDEX IF NOT EXISTS idx_lost_items_user_id ON lost_items (user_id)",
            "CREATE INDEX IF NOT EXISTS idx_lost_items_status_created ON lost_items (status, created_at DESC)",
            "CREATE INDEX IF NOT EXISTS idx_found_items_user_id ON found_items (user_id)",
            "CREATE INDEX IF NOT EXISTS idx_found_items_status_created ON found_items (status, created_at DESC)",
            "CREATE INDEX IF NOT EXISTS idx_matches_lost_item ON matches (lost_item_id)",
            "CREATE INDEX IF NOT EXISTS idx_matches_found_item ON matches (found_item_id)",
            "CREATE INDEX IF NOT EXISTS idx_matches_status ON matches (status)",
            "CREATE INDEX IF NOT EXISTS idx_claims_user_id ON claims (user_id)",
            "CREATE INDEX IF NOT EXISTS idx_claims_found_item_id ON claims (found_item_id)",
            "CREATE INDEX IF NOT EXISTS idx_claims_status_created ON claims (status, created_at DESC)",
            "CREATE INDEX IF NOT EXISTS idx_notifications_user_read_created ON notifications (user_id, is_read, created_at DESC)",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_claims_active_unique ON claims (user_id, found_item_id) WHERE status IN ('PENDING', 'APPROVED')",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_claims_single_approved ON claims (found_item_id) WHERE status = 'APPROVED'",
            "CREATE UNIQUE INDEX IF NOT EXISTS idx_matches_unique_pair ON matches (lost_item_id, found_item_id)"
    );

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        int applied = 0;
        for (String sql : MIGRATION_STATEMENTS) {
            try {
                jdbcTemplate.execute(sql);
                applied++;
            } catch (Exception e) {
                // Keep startup safe on legacy DBs that may already hold duplicate rows;
                // log warning without exposing data or crashing existing deployments.
                log.warn("Skipped DB migration statement ({}) — inspect existing rows for duplicates before enforcing constraint: {}",
                        abbreviate(sql), e.getClass().getSimpleName());
            }
        }
        log.info("Database integrity migration check complete ({}/{} statements ensured).",
                applied, MIGRATION_STATEMENTS.size());
    }

    private String abbreviate(String sql) {
        return sql.length() > 64 ? sql.substring(0, 64) + "..." : sql;
    }
}
