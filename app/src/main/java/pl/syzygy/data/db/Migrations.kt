package pl.syzygy.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Explicit Room migrations (CLAUDE.md: never fallbackToDestructiveMigration). The SQL is copied from the schema
 * Room exports to app/schemas, so the migrated database matches a fresh one exactly.
 */
object Migrations {

    /** Version 2: combinations of phases (step 9). Existing data is untouched. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `combination` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                    "`notify` INTEGER NOT NULL, `lead_time_min` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `combination_condition` (`combination_id` TEXT NOT NULL, " +
                    "`sort_order` INTEGER NOT NULL, `cycle_id` TEXT NOT NULL, `phase_id` TEXT NOT NULL, " +
                    "PRIMARY KEY(`combination_id`, `sort_order`), " +
                    "FOREIGN KEY(`combination_id`) REFERENCES `combination`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`cycle_id`) REFERENCES `cycle`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                    "FOREIGN KEY(`phase_id`) REFERENCES `phase`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_combination_condition_cycle_id` ON `combination_condition` (`cycle_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_combination_condition_phase_id` ON `combination_condition` (`phase_id`)",
            )
        }
    }

    val ALL = arrayOf(MIGRATION_1_2)
}
