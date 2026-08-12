package com.example.callloggenerator.data.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CallLogMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CallLogDatabase::class.java.canonicalName,
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate1To2_preservesCallsAndCreatesPresetTable() {
        helper.createDatabase(TEST_DB_1_2, 1).apply {
            execSQL(
                """
                INSERT INTO call_logs
                (name, phoneNumber, callType, startTimestamp, durationSeconds, simSlot,
                 location, avatarUri, isAnswered, createdAt, updatedAt)
                VALUES ('原记录', '13800138000', 'INCOMING', 123, 30, 'SIM_1',
                        '河南郑州', NULL, 1, 10, 10)
                """.trimIndent()
            )
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DB_1_2,
            2,
            true,
            CallLogDatabase.MIGRATION_1_2
        ).use { db ->
            db.query("SELECT name FROM call_logs").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals("原记录", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM generation_presets").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    @Test
    fun migrate2To3_preservesExistingDataAndCreatesSyncTable() {
        helper.createDatabase(TEST_DB_2_3, 2).apply {
            execSQL(
                """
                INSERT INTO call_logs
                (name, phoneNumber, callType, startTimestamp, durationSeconds, simSlot,
                 location, avatarUri, isAnswered, createdAt, updatedAt)
                VALUES ('迁移记录', '13900139000', 'OUTGOING', 456, 45, 'SIM_2',
                        '北京', NULL, 1, 20, 20)
                """.trimIndent()
            )
            execSQL(
                """
                INSERT INTO generation_presets (name, payload, createdAt, updatedAt)
                VALUES ('原预设', '{}', 20, 20)
                """.trimIndent()
            )
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DB_2_3,
            3,
            true,
            CallLogDatabase.MIGRATION_2_3
        ).use { db ->
            db.query("SELECT phoneNumber FROM call_logs").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals("13900139000", cursor.getString(0))
            }
            db.query("SELECT name FROM generation_presets").use { cursor ->
                assertEquals(true, cursor.moveToFirst())
                assertEquals("原预设", cursor.getString(0))
            }
            db.query("SELECT COUNT(*) FROM system_call_log_syncs").use { cursor ->
                cursor.moveToFirst()
                assertEquals(0, cursor.getInt(0))
            }
        }
    }

    private companion object {
        const val TEST_DB_1_2 = "migration-1-2.db"
        const val TEST_DB_2_3 = "migration-2-3.db"
    }
}
