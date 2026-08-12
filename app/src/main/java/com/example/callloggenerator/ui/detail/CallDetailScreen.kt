package com.example.callloggenerator.ui.detail

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncInfo
import com.example.callloggenerator.util.formatDuration
import com.example.callloggenerator.util.formatFullDateTime
import kotlinx.coroutines.flow.collectLatest

@Composable
fun CallDetailRoute(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onCopy: (Long) -> Unit,
    viewModel: DetailViewModel = viewModel(factory = DetailViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val systemState by viewModel.systemState.collectAsStateWithLifecycle()
    val syncInfo by viewModel.syncInfo.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var pendingPermissionAction by remember { mutableStateOf<PermissionAction?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val action = pendingPermissionAction
        pendingPermissionAction = null
        when (action) {
            PermissionAction.WRITE -> {
                val required = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
                val missing = required.filter { permission ->
                    grants[permission] != true && ContextCompat.checkSelfPermission(
                        context,
                        permission
                    ) != PackageManager.PERMISSION_GRANTED
                }
                val record = (state as? DetailUiState.Content)?.record
                if (missing.isEmpty() && record != null) {
                    viewModel.writeToSystem(record)
                } else {
                    viewModel.reportPermissionDenied(missing)
                }
            }
            PermissionAction.INSPECT -> {
                val granted = grants[Manifest.permission.READ_CALL_LOG] == true ||
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CALL_LOG
                    ) == PackageManager.PERMISSION_GRANTED
                if (granted) viewModel.inspectSystemProvider()
                else viewModel.reportPermissionDenied(listOf(Manifest.permission.READ_CALL_LOG))
            }
            null -> Unit
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                DetailEvent.Deleted -> onBack()
                is DetailEvent.Copied -> onCopy(event.newRecordId)
                is DetailEvent.Error -> snackbar.showSnackbar(event.message)
            }
        }
    }
    CallDetailScreen(
        state = state,
        systemState = systemState,
        syncInfo = syncInfo,
        onBack = onBack,
        onEdit = onEdit,
        onCopy = viewModel::copy,
        onDelete = viewModel::delete,
        onWriteSystem = { record ->
            if (syncInfo != null) {
                viewModel.writeToSystem(record)
            } else {
                pendingPermissionAction = PermissionAction.WRITE
                val permissions = buildList {
                    add(Manifest.permission.READ_CALL_LOG)
                    add(Manifest.permission.WRITE_CALL_LOG)
                    if (record.simSlot != SimSlot.HIDDEN) add(Manifest.permission.READ_PHONE_STATE)
                }
                permissionLauncher.launch(permissions.toTypedArray())
            }
        },
        onDeleteSystem = viewModel::deleteFromSystem,
        onInspectSystem = {
            pendingPermissionAction = PermissionAction.INSPECT
            permissionLauncher.launch(arrayOf(Manifest.permission.READ_CALL_LOG))
        },
        snackbar = snackbar
    )
}

private enum class PermissionAction { WRITE, INSPECT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CallDetailScreen(
    state: DetailUiState,
    systemState: SystemCallLogOperationState,
    syncInfo: SystemCallLogSyncInfo?,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onCopy: (CallLog) -> Unit,
    onDelete: (CallLog) -> Unit,
    onWriteSystem: (CallLog) -> Unit,
    onDeleteSystem: () -> Unit,
    onInspectSystem: () -> Unit,
    snackbar: SnackbarHostState
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("通话详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            when (state) {
                DetailUiState.Loading -> CircularProgressIndicator()
                is DetailUiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                is DetailUiState.Content -> DetailContent(
                    record = state.record,
                    systemState = systemState,
                    syncInfo = syncInfo,
                    onEdit = onEdit,
                    onCopy = onCopy,
                    onDelete = onDelete,
                    onWriteSystem = onWriteSystem,
                    onDeleteSystem = onDeleteSystem,
                    onInspectSystem = onInspectSystem
                )
            }
        }
    }
}

@Composable
private fun DetailContent(
    record: CallLog,
    systemState: SystemCallLogOperationState,
    syncInfo: SystemCallLogSyncInfo?,
    onEdit: (Long) -> Unit,
    onCopy: (CallLog) -> Unit,
    onDelete: (CallLog) -> Unit,
    onWriteSystem: (CallLog) -> Unit,
    onDeleteSystem: () -> Unit,
    onInspectSystem: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.size(88.dp),
            shape = CircleShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (record.avatarUri != null && record.name.isNotBlank()) {
                    Text(record.name.take(1).uppercase(), style = MaterialTheme.typography.headlineLarge)
                } else {
                    Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(38.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(record.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(record.phoneNumber, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                DetailRow("归属地", record.location.ifBlank { "未设置" })
                DetailRow("通话类型", record.callType.label)
                DetailRow("SIM", record.simSlot.label)
                DetailRow("日期时间", formatFullDateTime(record.startTimestamp))
                DetailRow("通话持续时间", formatDuration(record.durationSeconds))
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onEdit(record.id) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.Edit, contentDescription = null)
                Text(" 编辑")
            }
            OutlinedButton(onClick = { onCopy(record) }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                Text(" 复制")
            }
            OutlinedButton(
                onClick = { confirmDelete = true },
                enabled = syncInfo == null,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                Text(" 删除")
            }
        }
        if (syncInfo != null) {
            Text(
                "如需删除本地记录，请先删除本 App 写入的系统记录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(20.dp))
        SystemCallLogPanel(
            record = record,
            syncInfo = syncInfo,
            operationState = systemState,
            onWriteRequested = { onWriteSystem(record) },
            onDeleteRequested = onDeleteSystem,
            onInspectRequested = onInspectSystem
        )
        Spacer(Modifier.height(24.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除通话记录？") },
            text = { Text("此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(record) }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}
