package com.example.callloggenerator.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.callloggenerator.data.dao.CallLogDao
import com.example.callloggenerator.data.dao.GenerationPresetDao
import com.example.callloggenerator.data.dao.SystemCallLogSyncDao
import com.example.callloggenerator.data.entity.CallLogEntity
import com.example.callloggenerator.data.entity.GenerationPresetEntity
import com.example.callloggenerator.data.entity.SystemCallLogSyncEntity

@Database(
    entities = [CallLogEntity::class, GenerationPresetEntity::class, SystemCallLogSyncEntity::class],
    version = 3,
    exportSchema = true
)
abstract class CallLogDatabase : RoomDatabase() {
    abstract fun callLogDao(): CallLogDao
    abstract fun generationPresetDao(): GenerationPresetDao
    abstract fun systemCallLogSyncDao(): SystemCallLogSyncDao

    companion object {
        @Volatile
        private var instance: CallLogDatabase? = null

        fun getInstance(context: Context): CallLogDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CallLogDatabase::class.java,
                    "call_log_generator.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `generation_presets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `payload` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_generation_presets_name` " +
                        "ON `generation_presets` (`name`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `system_call_log_syncs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `localRecordId` INTEGER NOT NULL,
                        `systemUri` TEXT NOT NULL,
                        `fingerprint` TEXT NOT NULL,
                        `syncedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_system_call_log_syncs_localRecordId` " +
                        "ON `system_call_log_syncs` (`localRecordId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_system_call_log_syncs_fingerprint` " +
                        "ON `system_call_log_syncs` (`fingerprint`)"
                )
            }
        }
    }
}
