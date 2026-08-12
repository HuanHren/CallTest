package com.example.callloggenerator.data.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.example.callloggenerator.data.database.CallLogDatabase
import com.example.callloggenerator.data.entity.CallLogEntity
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.validation.validateContactName
import com.example.callloggenerator.domain.validation.validatePhoneNumber
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupManager(
    private val contentResolver: ContentResolver,
    private val database: CallLogDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun exportTo(uri: Uri): Int = withContext(ioDispatcher) {
        val records = database.callLogDao().getAll()
        val json = encodeBackup(records, System.currentTimeMillis())
        val output = requireNotNull(contentResolver.openOutputStream(uri, "wt")) {
            "无法打开导出文件"
        }
        output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
        records.size
    }

    /** Reads and validates a selected document without mutating the database. */
    suspend fun previewImport(uri: Uri): PreparedImport = withContext(ioDispatcher) {
        val input = requireNotNull(contentResolver.openInputStream(uri)) { "无法打开导入文件" }
        prepareImport(input.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    suspend fun prepareImport(json: String): PreparedImport = withContext(ioDispatcher) {
        val parsed = decodeBackup(json)
        val existingFingerprints = database.callLogDao().getAll().mapTo(hashSetOf()) {
            it.fingerprint()
        }
        val fingerprintsInFile = hashSetOf<CallLogFingerprint>()
        val uniqueRecords = mutableListOf<CallLogEntity>()
        val appendRecords = mutableListOf<CallLogEntity>()
        var duplicates = 0

        parsed.records.forEach { record ->
            val fingerprint = record.fingerprint()
            if (!fingerprintsInFile.add(fingerprint)) {
                duplicates++
            } else {
                uniqueRecords += record
                if (fingerprint in existingFingerprints) duplicates++ else appendRecords += record
            }
        }
        val timestamps = uniqueRecords.map(CallLogEntity::startTimestamp)
        return@withContext PreparedImport(
            preview = ImportPreview(
                totalRecords = parsed.totalRecords,
                validRecords = appendRecords.size,
                invalidRecords = parsed.errors.size,
                duplicateRecords = duplicates,
                earliestTimestamp = timestamps.minOrNull(),
                latestTimestamp = timestamps.maxOrNull(),
                callTypeStatistics = uniqueRecords.groupingBy(CallLogEntity::callType).eachCount(),
                validationErrors = parsed.errors.take(MAX_PREVIEW_ERRORS)
            ),
            appendRecords = appendRecords,
            replaceRecords = uniqueRecords
        )
    }

    suspend fun commitImport(
        prepared: PreparedImport,
        strategy: ImportStrategy
    ): ImportResult = withContext(ioDispatcher) {
        val records = when (strategy) {
            ImportStrategy.APPEND -> prepared.appendRecords
            ImportStrategy.REPLACE -> prepared.replaceRecords
        }.map { it.copy(id = 0) }

        database.withTransaction {
            if (strategy == ImportStrategy.REPLACE) database.callLogDao().deleteAll()
            if (records.isNotEmpty()) database.callLogDao().insertAll(records)
        }
        ImportResult(
            importedRecords = records.size,
            skippedDuplicates = if (strategy == ImportStrategy.APPEND) {
                prepared.preview.duplicateRecords
            } else {
                prepared.preview.totalRecords - prepared.preview.invalidRecords - records.size
            },
            strategy = strategy
        )
    }

    internal fun encodeBackup(records: List<CallLogEntity>, exportTime: Long): String =
        JSONObject()
            .put("version", BACKUP_VERSION)
            .put("exportTime", exportTime)
            .put("records", JSONArray().apply { records.forEach { put(it.toJson()) } })
            .toString(2)

    private fun decodeBackup(text: String): ParsedBackup {
        val root = try {
            JSONObject(text)
        } catch (error: JSONException) {
            throw IllegalArgumentException("JSON 文件损坏：${error.message}", error)
        }
        try {
            require(root.getInt("version") == BACKUP_VERSION) { "不支持的备份版本" }
            require(root.has("exportTime")) { "缺少 exportTime" }
            root.getLong("exportTime")
            val array = root.getJSONArray("records")
            val records = mutableListOf<CallLogEntity>()
            val errors = mutableListOf<String>()
            repeat(array.length()) { index ->
                runCatching { array.getJSONObject(index).toValidatedEntity(index) }
                    .onSuccess(records::add)
                    .onFailure { errors += (it.message ?: "第 ${index + 1} 条记录无效") }
            }
            return ParsedBackup(array.length(), records, errors)
        } catch (error: JSONException) {
            throw IllegalArgumentException("JSON 格式或字段无效：${error.message}", error)
        }
    }

    private fun JSONObject.toValidatedEntity(index: Int): CallLogEntity {
        val position = "第 ${index + 1} 条记录"
        val name = getString("name").trim()
        val phoneNumber = getString("phoneNumber").trim()
        val callType = getString("callType")
        val simSlot = getString("simSlot")
        val startTimestamp = getLong("startTimestamp")
        val durationSeconds = getLong("durationSeconds")
        val createdAt = getLong("createdAt")
        val updatedAt = getLong("updatedAt")
        validateContactName(name)?.let { throw IllegalArgumentException("$position：$it") }
        validatePhoneNumber(phoneNumber)?.let { throw IllegalArgumentException("$position：$it") }
        require(CallType.entries.any { it.name == callType }) { "$position 通话类型无效" }
        require(SimSlot.entries.any { it.name == simSlot }) { "$position SIM 无效" }
        require(startTimestamp >= 0 && createdAt >= 0 && updatedAt >= 0) { "$position 时间字段无效" }
        require(durationSeconds >= 0) { "$position 持续时间无效" }
        return CallLogEntity(
            id = optLong("id", 0).coerceAtLeast(0),
            name = name,
            phoneNumber = phoneNumber,
            callType = callType,
            startTimestamp = startTimestamp,
            durationSeconds = durationSeconds,
            simSlot = simSlot,
            location = getString("location"),
            avatarUri = if (isNull("avatarUri")) null else getString("avatarUri"),
            isAnswered = getBoolean("isAnswered"),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun CallLogEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("phoneNumber", phoneNumber)
        .put("callType", callType)
        .put("startTimestamp", startTimestamp)
        .put("durationSeconds", durationSeconds)
        .put("simSlot", simSlot)
        .put("location", location)
        .put("avatarUri", avatarUri ?: JSONObject.NULL)
        .put("isAnswered", isAnswered)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)

    private data class ParsedBackup(
        val totalRecords: Int,
        val records: List<CallLogEntity>,
        val errors: List<String>
    )

    private companion object {
        const val BACKUP_VERSION = 1
        const val MAX_PREVIEW_ERRORS = 5
    }
}
