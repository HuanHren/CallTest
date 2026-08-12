package com.example.callloggenerator.data.systemcalllog

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.CallLog
import androidx.core.content.ContextCompat
import com.example.callloggenerator.domain.systemcalllog.InspectedSystemCall
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogCapability
import com.example.callloggenerator.domain.systemcalllog.SystemDeviceInfo

class SystemCallLogSchemaInspector(
    private val context: Context,
    private val contentResolver: ContentResolver = context.contentResolver
) {
    fun inspect(): SystemCallLogCapability {
        val readGranted = hasPermission(Manifest.permission.READ_CALL_LOG)
        val writeGranted = hasPermission(Manifest.permission.WRITE_CALL_LOG)
        if (!readGranted) return capability(
            readGranted = false,
            writeGranted = writeGranted,
            error = "缺少 READ_CALL_LOG，无法探测 Provider schema"
        )

        return try {
            val cursor = contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                null,
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            ) ?: return capability(readGranted, writeGranted, error = "CallLog Provider 返回空 Cursor")
            cursor.use {
                val columns = it.columnNames.toList().sorted()
                val inspectedColumns = IMPORTANT_FIELDS.filter(columns::contains)
                val calls = buildList {
                    while (it.moveToNext() && size < MAX_RECENT_RECORDS) {
                        add(InspectedSystemCall(inspectedColumns.associateWith { field ->
                            val index = it.getColumnIndex(field)
                            if (index < 0 || it.isNull(index)) null else it.getString(index)
                        }))
                    }
                }
                capability(
                    readGranted = readGranted,
                    writeGranted = writeGranted,
                    providerAvailable = true,
                    columns = columns,
                    recentCalls = calls
                )
            }
        } catch (error: SecurityException) {
            capability(readGranted, writeGranted, error = "Provider 拒绝读取：${error.message}")
        } catch (error: Exception) {
            capability(readGranted, writeGranted, error = "Provider 探测失败：${error.message}")
        }
    }

    fun availableColumns(): Set<String> {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) return emptySet()
        return runCatching {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                null,
                "1=0",
                null,
                null
            )?.use { it.columnNames.toSet() }.orEmpty()
        }.getOrDefault(emptySet())
    }

    fun fieldExists(field: String): Boolean {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) return false
        return runCatching {
            contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(field),
                "1=0",
                null,
                null
            )?.use { it.getColumnIndex(field) >= 0 } == true
        }.getOrDefault(false)
    }

    private fun capability(
        readGranted: Boolean,
        writeGranted: Boolean,
        providerAvailable: Boolean = false,
        columns: List<String> = emptyList(),
        recentCalls: List<InspectedSystemCall> = emptyList(),
        error: String? = null
    ) = SystemCallLogCapability(
        device = SystemDeviceInfo(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdk = Build.VERSION.SDK_INT,
            miuiVersion = readSystemProperty("ro.miui.ui.version.name"),
            abis = Build.SUPPORTED_ABIS.toList()
        ),
        readPermissionGranted = readGranted,
        writePermissionGranted = writeGranted,
        providerAvailable = providerAvailable,
        availableColumns = columns,
        importantFieldPresence = IMPORTANT_FIELDS.associateWith(columns::contains),
        recentCalls = recentCalls,
        diagnosticError = error
    )

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun readSystemProperty(name: String): String? = runCatching {
        Runtime.getRuntime().exec(arrayOf("getprop", name)).inputStream.bufferedReader().use {
            it.readLine()?.trim()?.takeIf(String::isNotEmpty)
        }
    }.getOrNull()

    companion object {
        const val FIELD_SIM_ID = "simid"
        const val FIELD_SUBSCRIPTION_ID = "subscription_id"
        const val FIELD_SUBSCRIPTION_COMPONENT_NAME = "subscription_component_name"
        const val FIELD_MISSED_REASON = "missed_reason"
        const val FIELD_RING_DURATION = "ring_duration"
        const val FIELD_RING_TIME = "ring_time"
        const val FIELD_CLOUD_ANTISPAM_TYPE = "cloud_antispam_type"
        const val FIELD_CLOUD_ANTISPAM_TYPE_TAG = "cloud_antispam_type_tag"

        val IMPORTANT_FIELDS = listOf(
            CallLog.Calls._ID,
            CallLog.Calls.NUMBER,
            CallLog.Calls.DATE,
            CallLog.Calls.DURATION,
            CallLog.Calls.TYPE,
            CallLog.Calls.PHONE_ACCOUNT_ID,
            CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME,
            FIELD_SIM_ID,
            FIELD_SUBSCRIPTION_ID,
            FIELD_SUBSCRIPTION_COMPONENT_NAME,
            FIELD_MISSED_REASON,
            FIELD_RING_DURATION,
            FIELD_RING_TIME,
            FIELD_CLOUD_ANTISPAM_TYPE,
            FIELD_CLOUD_ANTISPAM_TYPE_TAG
        )

        private const val MAX_RECENT_RECORDS = 10
    }
}
