package com.example.callloggenerator.data.systemcalllog

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CallLog as AndroidCallLog
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.systemcalllog.PhoneAccountMapping
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogCapability
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogDeleteResult
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogRecord
import com.example.callloggenerator.domain.systemcalllog.VerifiedSystemCallLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidSystemCallLogRepository(
    private val context: Context,
    private val contentResolver: ContentResolver = context.contentResolver,
    private val mapper: SystemCallLogMapper = SystemCallLogMapper(),
    private val inspector: SystemCallLogSchemaInspector = SystemCallLogSchemaInspector(context),
    private val phoneAccountResolver: AndroidPhoneAccountResolver = AndroidPhoneAccountResolver(context),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SystemCallLogRepository {
    override suspend fun writeAndVerify(
        record: GeneratedCall,
        phoneAccount: PhoneAccountMapping?
    ): SystemCallLogWriteResult = withContext(ioDispatcher) {
        val missingPermissions = REQUIRED_WRITE_PERMISSIONS.filterNot(::hasPermission)
        if (missingPermissions.isNotEmpty()) {
            return@withContext SystemCallLogWriteResult.PermissionDenied(missingPermissions)
        }
        val mapped = try {
            mapper.map(record, phoneAccount)
        } catch (error: IllegalArgumentException) {
            return@withContext SystemCallLogWriteResult.InvalidRecord(error.message ?: "记录无效")
        }
        val columns = inspector.availableColumns()
        if (columns.isEmpty()) return@withContext SystemCallLogWriteResult.ProviderUnavailable
        val includePhoneAccount = phoneAccount != null &&
            AndroidCallLog.Calls.PHONE_ACCOUNT_ID in columns &&
            AndroidCallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME in columns

        try {
            val insertedUri = contentResolver.insert(
                AndroidCallLog.Calls.CONTENT_URI,
                mapped.toContentValues(includePhoneAccount)
            ) ?: return@withContext SystemCallLogWriteResult.InsertReturnedNull
            verifyInserted(insertedUri, mapped)?.let { verified ->
                SystemCallLogWriteResult.Success(insertedUri.toString(), verified)
            } ?: SystemCallLogWriteResult.VerificationFailed(
                uri = insertedUri.toString(),
                reason = "返回 URI 无法回读，或 NUMBER/DATE/TYPE/DURATION 与写入值不一致"
            )
        } catch (error: SecurityException) {
            SystemCallLogWriteResult.SecurityError(error.message ?: "系统拒绝写入通话记录")
        } catch (error: IllegalArgumentException) {
            SystemCallLogWriteResult.ProviderUnavailable
        } catch (error: Exception) {
            SystemCallLogWriteResult.UnknownError(error.message ?: "写入系统通话记录失败")
        }
    }

    override suspend fun deleteTrackedUri(systemUri: String): SystemCallLogDeleteResult =
        withContext(ioDispatcher) {
            val missing = listOf(Manifest.permission.WRITE_CALL_LOG).filterNot(::hasPermission)
            if (missing.isNotEmpty()) return@withContext SystemCallLogDeleteResult.PermissionDenied(missing)
            val uri = runCatching { systemUri.toUri() }.getOrNull()
                ?: return@withContext SystemCallLogDeleteResult.Failed("保存的系统 URI 无效")
            if (!isOwnedCallLogItemUri(uri)) {
                return@withContext SystemCallLogDeleteResult.Failed("拒绝删除非 CallLog 单条记录 URI")
            }
            try {
                if (contentResolver.delete(uri, null, null) > 0) SystemCallLogDeleteResult.Success
                else SystemCallLogDeleteResult.Failed("系统记录不存在或未被删除")
            } catch (error: SecurityException) {
                SystemCallLogDeleteResult.SecurityError(error.message ?: "系统拒绝删除")
            } catch (error: Exception) {
                SystemCallLogDeleteResult.Failed(error.message ?: "删除系统记录失败")
            }
        }

    override suspend fun inspectCapability(): SystemCallLogCapability = withContext(ioDispatcher) {
        inspector.inspect()
    }

    override suspend fun resolvePhoneAccount(simSlot: SimSlot): PhoneAccountMapping? =
        withContext(ioDispatcher) { phoneAccountResolver.resolve(simSlot) }

    override suspend fun availableSimSlots(): Set<SimSlot> = withContext(ioDispatcher) {
        buildSet {
            if (phoneAccountResolver.resolve(SimSlot.SIM_1) != null) add(SimSlot.SIM_1)
            if (phoneAccountResolver.resolve(SimSlot.SIM_2) != null) add(SimSlot.SIM_2)
        }
    }

    override suspend fun readRecords(
        query: String,
        callType: CallType?
    ): List<SystemCallLogRecord> = withContext(ioDispatcher) {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) {
            throw SecurityException("缺少 READ_CALL_LOG")
        }
        val available = inspector.availableColumns()
        if (available.isEmpty()) return@withContext emptyList()
        val optionalColumns = listOf(
            AndroidCallLog.Calls.CACHED_NAME,
            AndroidCallLog.Calls.PHONE_ACCOUNT_ID,
            AndroidCallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
            AndroidCallLog.Calls.GEOCODED_LOCATION
        ).filter(available::contains)
        val projection = (listOf(
            AndroidCallLog.Calls._ID,
            AndroidCallLog.Calls.NUMBER,
            AndroidCallLog.Calls.DATE,
            AndroidCallLog.Calls.DURATION,
            AndroidCallLog.Calls.TYPE
        ) + optionalColumns).toTypedArray()
        val normalizedQuery = query.trim()
        contentResolver.query(
            AndroidCallLog.Calls.CONTENT_URI,
            projection,
            null,
            null,
            "${AndroidCallLog.Calls.DATE} DESC"
        )?.use { cursor ->
            buildList {
                while (cursor.moveToNext() && size < MAX_READ_RECORDS) {
                    val systemType = cursor.getInt(
                        cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.TYPE)
                    )
                    val mappedType = systemType.toLocalCallType()
                    val number = cursor.stringOrNull(AndroidCallLog.Calls.NUMBER).orEmpty()
                    val name = cursor.stringOrNull(AndroidCallLog.Calls.CACHED_NAME)
                    if (callType != null && mappedType != callType) continue
                    if (normalizedQuery.isNotEmpty() &&
                        !number.contains(normalizedQuery, ignoreCase = true) &&
                        name?.contains(normalizedQuery, ignoreCase = true) != true
                    ) continue
                    add(
                        SystemCallLogRecord(
                            id = cursor.getLong(cursor.getColumnIndexOrThrow(AndroidCallLog.Calls._ID)),
                            number = number,
                            cachedName = name,
                            dateMillis = cursor.getLong(
                                cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.DATE)
                            ),
                            durationSeconds = cursor.getLong(
                                cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.DURATION)
                            ),
                            callType = mappedType,
                            rawSystemType = systemType,
                            phoneAccountId = cursor.stringOrNull(AndroidCallLog.Calls.PHONE_ACCOUNT_ID),
                            phoneAccountComponentName = cursor.stringOrNull(
                                AndroidCallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME
                            ),
                            geocodedLocation = cursor.stringOrNull(
                                AndroidCallLog.Calls.GEOCODED_LOCATION
                            )
                        )
                    )
                }
            }
        }.orEmpty()
    }

    private fun verifyInserted(
        uri: Uri,
        expected: com.example.callloggenerator.domain.systemcalllog.MappedSystemCallLog
    ): VerifiedSystemCallLog? {
        val projection = arrayOf(
            AndroidCallLog.Calls.NUMBER,
            AndroidCallLog.Calls.DATE,
            AndroidCallLog.Calls.TYPE,
            AndroidCallLog.Calls.DURATION
        )
        return contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val actual = VerifiedSystemCallLog(
                number = cursor.getString(cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.NUMBER)),
                dateMillis = cursor.getLong(cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.DATE)),
                durationSeconds = cursor.getLong(
                    cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.DURATION)
                ),
                systemType = cursor.getInt(cursor.getColumnIndexOrThrow(AndroidCallLog.Calls.TYPE))
            )
            actual.takeIf {
                it.number == expected.number &&
                    it.dateMillis == expected.dateMillis &&
                    it.durationSeconds == expected.durationSeconds &&
                    it.systemType == expected.systemType
            }
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun isOwnedCallLogItemUri(uri: Uri): Boolean =
        uri.scheme == ContentResolver.SCHEME_CONTENT &&
            uri.authority == AndroidCallLog.Calls.CONTENT_URI.authority &&
            uri.pathSegments.size == AndroidCallLog.Calls.CONTENT_URI.pathSegments.size + 1 &&
            uri.pathSegments.take(AndroidCallLog.Calls.CONTENT_URI.pathSegments.size) ==
            AndroidCallLog.Calls.CONTENT_URI.pathSegments &&
            uri.lastPathSegment?.toLongOrNull() != null

    private companion object {
        const val MAX_READ_RECORDS = 500
        val REQUIRED_WRITE_PERMISSIONS = listOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG
        )
    }
}

private fun android.database.Cursor.stringOrNull(column: String): String? {
    val index = getColumnIndex(column)
    return if (index < 0 || isNull(index)) null else getString(index)
}

private fun Int.toLocalCallType(): CallType? = when (this) {
    AndroidCallLog.Calls.INCOMING_TYPE -> CallType.INCOMING
    AndroidCallLog.Calls.OUTGOING_TYPE -> CallType.OUTGOING
    AndroidCallLog.Calls.MISSED_TYPE -> CallType.MISSED
    AndroidCallLog.Calls.REJECTED_TYPE -> CallType.REJECTED
    else -> null
}
