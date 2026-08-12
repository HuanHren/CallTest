package com.example.callloggenerator.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.data.backup.ImportPreview
import com.example.callloggenerator.data.backup.ImportStrategy
import com.example.callloggenerator.util.formatEditorDate
import java.time.LocalDate

@Composable
fun DataManagementRoute(
    onBack: () -> Unit,
    viewModel: DataManagementViewModel = viewModel(factory = DataManagementViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportTo) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::previewImport) }

    DataManagementScreen(
        state = state,
        onBack = onBack,
        onExport = { exportLauncher.launch("call-log-backup-${LocalDate.now()}.json") },
        onSelectImport = {
            importLauncher.launch(arrayOf("application/json", "text/json", "text/plain"))
        },
        onStrategyChange = viewModel::setStrategy,
        onConfirmImport = viewModel::confirmImport,
        onCancelPreview = viewModel::cancelPreview
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DataManagementScreen(
    state: DataManagementUiState,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onSelectImport: () -> Unit,
    onStrategyChange: (ImportStrategy) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelPreview: () -> Unit
) {
    var confirmReplace by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("数据管理") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "使用 Android 文件选择器导入或导出，不需要存储权限。选择文件后必须预览并确认才会写入数据库。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Button(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "导出全部记录为 JSON" },
                    enabled = !state.isWorking
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Text("  导出 JSON")
                }
            }
            item {
                OutlinedButton(
                    onClick = onSelectImport,
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "选择 JSON 文件并预览" },
                    enabled = !state.isWorking
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null)
                    Text("  选择 JSON 并预览")
                }
            }
            item { OperationStatus(state.operation) }
            state.preview?.let { preview ->
                item { ImportPreviewCard(preview) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("导入策略", style = MaterialTheme.typography.titleMedium)
                        StrategyRow(
                            label = "追加（默认跳过完全重复记录）",
                            selected = state.strategy == ImportStrategy.APPEND,
                            onClick = { onStrategyChange(ImportStrategy.APPEND) }
                        )
                        StrategyRow(
                            label = "替换（事务内删除并插入）",
                            selected = state.strategy == ImportStrategy.REPLACE,
                            onClick = { onStrategyChange(ImportStrategy.REPLACE) }
                        )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onCancelPreview,
                            modifier = Modifier.weight(1f),
                            enabled = !state.isWorking
                        ) { Text("取消") }
                        Button(
                            onClick = {
                                if (state.strategy == ImportStrategy.REPLACE) confirmReplace = true
                                else onConfirmImport()
                            },
                            modifier = Modifier.weight(1f),
                            enabled = !state.isWorking && when (state.strategy) {
                                ImportStrategy.APPEND -> preview.validRecords > 0
                                ImportStrategy.REPLACE -> preview.totalRecords > preview.invalidRecords
                            }
                        ) { Text("确认导入") }
                    }
                }
            }
        }
    }

    if (confirmReplace) {
        AlertDialog(
            onDismissRequest = { confirmReplace = false },
            title = { Text("替换全部本地记录？") },
            text = { Text("删除和插入会在同一个 Room 事务中执行；任一步失败都会完整回滚。") },
            confirmButton = {
                TextButton(onClick = { confirmReplace = false; onConfirmImport() }) { Text("替换") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReplace = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun OperationStatus(operation: DataOperationState) {
    when (operation) {
        DataOperationState.Idle -> Unit
        is DataOperationState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
            Text(operation.message)
        }
        is DataOperationState.Success -> Text(operation.message, color = MaterialTheme.colorScheme.primary)
        is DataOperationState.Error -> Text(operation.message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ImportPreviewCard(preview: ImportPreview) {
    Card(Modifier.fillMaxWidth().semantics { contentDescription = "JSON 导入预览" }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("导入预览", style = MaterialTheme.typography.titleLarge)
            Text("共 ${preview.totalRecords} 条记录")
            Text("有效：${preview.validRecords}")
            Text("无效：${preview.invalidRecords}")
            Text("可能重复：${preview.duplicateRecords}（追加时默认跳过）")
            val range = if (preview.earliestTimestamp != null && preview.latestTimestamp != null) {
                "${formatEditorDate(preview.earliestTimestamp)} ～ ${formatEditorDate(preview.latestTimestamp)}"
            } else "无"
            Text("时间范围：$range")
            if (preview.callTypeStatistics.isNotEmpty()) {
                Text("类型：" + preview.callTypeStatistics.entries.joinToString { "${it.key} ${it.value}" })
            }
            preview.validationErrors.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun StrategyRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}
