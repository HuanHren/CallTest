package com.example.callloggenerator.ui.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.domain.model.CallLog
import com.example.callloggenerator.util.formatDuration
import com.example.callloggenerator.util.formatFullDateTime

@Composable
fun DemoRoute(
    onBack: () -> Unit,
    viewModel: DemoViewModel = viewModel(factory = DemoViewModel.Factory)
) {
    val records by viewModel.records.collectAsStateWithLifecycle()
    DemoScreen(records, onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DemoScreen(records: List<CallLog>, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("模拟数据预览") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "DEMO · 模拟数据 · 非 Android 系统真实通话记录",
                    modifier = Modifier.padding(12.dp).semantics { heading() },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            if (records.isEmpty()) {
                Text("暂无刚生成的模拟数据", modifier = Modifier.padding(20.dp))
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(records, key = { it.id }) { record -> DemoRecordCard(record) }
                }
            }
        }
    }
}

@Composable
private fun DemoRecordCard(record: CallLog) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(record.name, fontWeight = FontWeight.SemiBold)
                Text(record.callType.label)
            }
            Text(record.phoneNumber, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${formatFullDateTime(record.startTimestamp)} · ${formatDuration(record.durationSeconds)}")
            Text("${record.simSlot.label} · ${record.location.ifBlank { "未知归属地" }}")
        }
    }
}
