package com.example.callloggenerator.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.callloggenerator.data.database.CallLogDatabase
import com.example.callloggenerator.data.entity.CallLogEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    private lateinit var database: CallLogDatabase
    private lateinit var manager: BackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, CallLogDatabase::class.java).build()
        manager = BackupManager(context.contentResolver, database)
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun normalExport_containsVersionExportTimeAndRecords() = runBlocking {
        database.callLogDao().insert(entity())
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "backup-manager-export-test.json")
        manager.exportTo(Uri.fromFile(file))
        val root = JSONObject(file.readText())
        assertEquals(1, root.getInt("version"))
        assertTrue(root.getLong("exportTime") > 0L)
        assertEquals(1, root.getJSONArray("records").length())
        file.delete()
    }

    @Test
    fun normalImport_appendsValidatedRecord() = runBlocking {
        val prepared = manager.prepareImport(manager.encodeBackup(listOf(entity()), 42L))
        val result = manager.commitImport(prepared, ImportStrategy.APPEND)
        assertEquals(1, result.importedRecords)
        assertEquals("张三", database.callLogDao().getAll().single().name)
    }

    @Test
    fun unsupportedVersion_isRejected() = runBlocking {
        val json = JSONObject(manager.encodeBackup(listOf(entity()), 42L)).put("version", 99).toString()
        val error = runCatching { manager.prepareImport(json) }.exceptionOrNull()
        assertTrue(error?.message?.contains("不支持的备份版本") == true)
    }

    @Test
    fun corruptedJson_isRejected() = runBlocking {
        val error = runCatching { manager.prepareImport("{broken") }.exceptionOrNull()
        assertTrue(error?.message?.contains("JSON 文件损坏") == true)
    }

    @Test
    fun missingField_isReportedAsInvalidPreviewRecord() = runBlocking {
        val root = JSONObject(manager.encodeBackup(listOf(entity()), 42L))
        root.getJSONArray("records").getJSONObject(0).remove("phoneNumber")
        val preview = manager.prepareImport(root.toString()).preview
        assertEquals(1, preview.invalidRecords)
        assertEquals(0, preview.validRecords)
    }

    @Test
    fun illegalEnum_isReportedAsInvalidPreviewRecord() = runBlocking {
        val root = JSONObject(manager.encodeBackup(listOf(entity()), 42L))
        root.getJSONArray("records").getJSONObject(0).put("callType", "INVALID")
        assertEquals(1, manager.prepareImport(root.toString()).preview.invalidRecords)
    }

    @Test
    fun illegalDuration_isReportedAsInvalidPreviewRecord() = runBlocking {
        val root = JSONObject(manager.encodeBackup(listOf(entity()), 42L))
        root.getJSONArray("records").getJSONObject(0).put("durationSeconds", -1)
        assertEquals(1, manager.prepareImport(root.toString()).preview.invalidRecords)
    }

    @Test
    fun stableFingerprint_detectsDatabaseAndFileDuplicates() = runBlocking {
        database.callLogDao().insert(entity())
        val json = manager.encodeBackup(listOf(entity(), entity()), 42L)
        val preview = manager.prepareImport(json).preview
        assertEquals(2, preview.duplicateRecords)
        assertEquals(0, preview.validRecords)
    }

    @Test
    fun replaceFailure_rollsBackDeleteAndPreservesOriginalDatabase() = runBlocking {
        database.callLogDao().insert(entity(name = "原记录"))
        val replacement = entity(name = "新记录", phone = "13900139000", timestamp = 999L)
        val prepared = manager.prepareImport(manager.encodeBackup(listOf(replacement), 42L))
        database.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER fail_call_log_import
            BEFORE INSERT ON call_logs
            BEGIN SELECT RAISE(ABORT, 'simulated insert failure'); END
            """.trimIndent()
        )

        val failure = runCatching { manager.commitImport(prepared, ImportStrategy.REPLACE) }.exceptionOrNull()
        database.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_call_log_import")

        assertTrue(failure != null)
        assertEquals(listOf("原记录"), database.callLogDao().getAll().map { it.name })
    }

    private fun entity(
        name: String = "张三",
        phone: String = "13800138000",
        timestamp: Long = 123L
    ) = CallLogEntity(
        name = name,
        phoneNumber = phone,
        callType = "INCOMING",
        startTimestamp = timestamp,
        durationSeconds = 30,
        simSlot = "SIM_1",
        location = "河南郑州",
        avatarUri = null,
        isAnswered = true,
        createdAt = 10,
        updatedAt = 10
    )
}
