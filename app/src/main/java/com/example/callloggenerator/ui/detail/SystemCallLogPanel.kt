package com.example.callloggenerator.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogCapability
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogDeleteResult
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncInfo
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult

@Composable
internal fun SystemCallLogPanel(
    record: CallLog,
    syncInfo: SystemCallLogSyncInfo?,
    operationState: SystemCallLogOperationState,
    onWriteRequested: () -> Unit,
    onDeleteRequested: () -> Unit,
    onInspectRequested: () -> Unit
) {
    var confirmWrite by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isLoading = operationState is SystemCallLogOperationState.Loading

    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("系统通话记录", style = MaterialTheme.typography.titleMedium)
            Text(
                if (syncInfo == null) "尚未写入 Android CallLog Provider"
                else "已同步到系统\n${syncInfo.systemUri}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    if (syncInfo == null) confirmWrite = true else onWriteRequested()
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (syncInfo == null) "写入系统通话记录" else "已同步到系统（点击查看状态）")
            }
            if (syncInfo != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = !isLoading,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("删除本 App 写入的系统记录") }
            }
            TextButton(
                onClick = onInspectRequested,
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) { Text("诊断本机 CallLog Provider") }

            OperationResult(operationState)
        }
    }

    if (confirmWrite) {
        AlertDialog(
            onDismissRequest = { confirmWrite = false },
            title = { Text("写入系统通话记录？") },
            text = {
                Text("将把 ${record.phoneNumber} 的这一条记录写入系统电话数据库。不会自动批量同步。")
            },
            confirmButton = {
                TextButton(onClick = { confirmWrite = false; onWriteRequested() }) {
                    Text("确认写入")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWrite = false }) { Text("取消") }
            }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除系统记录？") },
            text = { Text("只会删除本 App 保存了精确 systemUri 的这一条系统记录。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteRequested() }) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
    if (operationState is SystemCallLogOperationState.Diagnosis) {
        CapabilityDialog(operationState.capability)
    }
}

@Composable
private fun OperationResult(state: SystemCallLogOperationState) {
    val text = when (state) {
        SystemCallLogOperationState.Idle -> return
        is SystemCallLogOperationState.Loading -> state.message
        is SystemCallLogOperationState.WriteFinished -> state.result.toDisplayText()
        is SystemCallLogOperationState.DeleteFinished -> state.result.toDisplayText()
        is SystemCallLogOperationState.Diagnosis -> return
    }
    Text(text, style = MaterialTheme.typography.bodySmall)
}

private fun SystemCallLogWriteResult.toDisplayText(): String = when (this) {
    is SystemCallLogWriteResult.Success ->
        "Provider 写入及回读验证成功。\nURI: $uri\n" +
            "NUMBER=${verified.number}\nDATE=${verified.dateMillis}\n" +
            "TYPE=${verified.systemType}\nDURATION=${verified.durationSeconds}\n\n" +
            "现在请打开：MIUI 电话 → 最近通话，检查测试号码是否出现。"
    is SystemCallLogWriteResult.AlreadySynced -> "该本地记录已经同步，未重复写入。\nURI: $uri"
    is SystemCallLogWriteResult.PermissionDenied ->
        "权限不足：${missingPermissions.joinToString()}"
    SystemCallLogWriteResult.ProviderUnavailable -> "设备未提供可用的 CallLog Provider。"
    SystemCallLogWriteResult.InsertReturnedNull -> "Provider insert 返回 null，未确认写入。"
    is SystemCallLogWriteResult.VerificationFailed ->
        "insert 已返回 URI，但回读验证失败。为防止重复写入，已保存同步标记。\nURI: $uri\n$reason"
    is SystemCallLogWriteResult.SecurityError -> "系统拒绝访问：$message"
    is SystemCallLogWriteResult.InvalidRecord -> "记录无效：$message"
    is SystemCallLogWriteResult.UnknownError -> "未知错误：$message"
}

private fun SystemCallLogDeleteResult.toDisplayText(): String = when (this) {
    SystemCallLogDeleteResult.Success -> "本 App 写入的系统记录已删除。"
    SystemCallLogDeleteResult.NotTracked -> "没有可安全删除的同步记录。"
    is SystemCallLogDeleteResult.PermissionDenied -> "删除权限不足：${missingPermissions.joinToString()}"
    is SystemCallLogDeleteResult.SecurityError -> "系统拒绝删除：$message"
    is SystemCallLogDeleteResult.Failed -> "删除失败：$message"
}

@Composable
private fun CapabilityDialog(capability: SystemCallLogCapability) {
    var visible by remember(capability) { mutableStateOf(true) }
    if (!visible) return
    AlertDialog(
        onDismissRequest = { visible = false },
        title = { Text("CallLog Provider 诊断") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val device = capability.device
                Text("Device: ${device.manufacturer} ${device.model}")
                Text("Android: ${device.androidVersion} / SDK ${device.sdk}")
                Text("MIUI: ${device.miuiVersion ?: "Not Found"}")
                Text("ABI: ${device.abis.joinToString()}")
                Text("READ_CALL_LOG: ${yesNo(capability.readPermissionGranted)}")
                Text("WRITE_CALL_LOG: ${yesNo(capability.writePermissionGranted)}")
                Text("CallLog Provider: ${yesNo(capability.providerAvailable)}")
                capability.diagnosticError?.let { Text("Error: $it") }
                Text("重点字段", style = MaterialTheme.typography.titleSmall)
                capability.importantFieldPresence.forEach { (field, exists) ->
                    Text("$field: ${if (exists) "Exists" else "Not Found"}")
                }
                Text("Available columns", style = MaterialTheme.typography.titleSmall)
                Text(capability.availableColumns.joinToString().ifBlank { "无可读取字段" })
                Text("最近真实记录（最多 10 条）", style = MaterialTheme.typography.titleSmall)
                if (capability.recentCalls.isEmpty()) Text("无可读取记录")
                capability.recentCalls.forEachIndexed { index, call ->
                    Text("#${index + 1} ${call.fields.entries.joinToString { "${it.key}=${it.value}" }}")
                }
            }
        },
        confirmButton = { TextButton(onClick = { visible = false }) { Text("关闭") } }
    )
}

private fun yesNo(value: Boolean) = if (value) "Granted / Exists" else "Denied / Not Found"
