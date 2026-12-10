package pl.syzygy.data.db

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import pl.syzygy.data.repository.CombinationRepository
import pl.syzygy.data.repository.CycleRepository
import pl.syzygy.data.repository.PhaseRepository
import pl.syzygy.domain.model.Combination
import pl.syzygy.domain.model.CombinationCondition
import java.io.File

/**
 * SPEC.md: an update from the version without combinations keeps all data. The old database is built from the
 * schema Room exported for version 1; Room then checks that the migrated schema equals a fresh version 2.
 */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "migration-test.db"

    private fun createVersion1() {
        context.deleteDatabase(name)
        val schema = Json.parseToJsonElement(File("schemas/pl.syzygy.data.db.SyzygyDatabase/1.json").readText())
            .jsonObject.getValue("database").jsonObject
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    schema.getValue("entities").jsonArray.forEach { entity ->
                        val table = entity.jsonObject.getValue("tableName").jsonPrimitive.content
                        db.execSQL(entity.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        entity.jsonObject["indices"]?.jsonArray?.forEach { index ->
                            db.execSQL(index.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                        }
                    }
                    schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase.use { db ->
            db.execSQL(
                "INSERT INTO phase (id, name, color, icon, notify_on_entry, notify_on_overlap, overlap_threshold, lead_time_min) " +
                    "VALUES ('p1', 'Szczyt', -1, '🌑', 1, 0, 2, 60)",
            )
            db.execSQL(
                "INSERT INTO cycle (id, name, time_type, calendar_unit, length_min, start, notifications_enabled, sort_order, archived) " +
                    "VALUES ('c1', 'Sen', 'FIXED', NULL, 1440, '2026-12-01T06:00', 1, 0, 0)",
            )
            db.execSQL(
                "INSERT INTO segment (id, cycle_id, phase_id, sort_order, duration_min, all_day, fills_rest) " +
                    "VALUES ('s1', 'c1', 'p1', 0, 0, 0, 1)",
            )
        }
    }

    @Test
    fun `version 1 data survives the migration and combinations work afterwards`() = runTest {
        createVersion1()
        val db = Room.databaseBuilder(context, SyzygyDatabase::class.java, name)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        try {
            val phases = PhaseRepository(db).observePhases().first()
            assertEquals(listOf("Szczyt"), phases.map { it.name })
            assertEquals(60, phases.single().leadTimeMin)
            val cycle = CycleRepository(db).getCycle("c1")!!
            assertEquals("Sen", cycle.name)
            assertEquals(listOf("s1"), cycle.segments.map { it.id })

            val combinations = CombinationRepository(db)
            val combination = Combination("k", "K", listOf(CombinationCondition("c1", "p1"), CombinationCondition("c1", "p1")))
            combinations.save(combination)
            assertEquals(combination, combinations.getCombination("k"))
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
