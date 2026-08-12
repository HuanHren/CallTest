package com.example.callloggenerator.ui.home

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogRecord
import com.example.callloggenerator.util.formatDuration
import com.example.callloggenerator.util.formatRelativeDateTime

@Composable
fun HomeRoute(
    onSingleGenerate: () -> Unit,
    onBatchGenerate: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val callType by viewModel.callType.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> viewModel.onReadPermission(granted) }
    val permissionGranted = {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onReadPermission(permissionGranted())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    HomeScreen(
        state = state,
        query = query,
        callType = callType,
        onQueryChange = viewModel::setQuery,
        onCallTypeChange = viewModel::setCallType,
        onRequestPermission = { permissionLauncher.launch(Manifest.permission.READ_CALL_LOG) },
        onRefresh = { viewModel.refresh() },
        onSingleGenerate = onSingleGenerate,
        onBatchGenerate = onBatchGenerate
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    state: HomeUiState,
    query: String,
    callType: CallType?,
    onQueryChange: (String) -> Unit,
    onCallTypeChange: (CallType?) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSingleGenerate: () -> Unit,
    onBatchGenerate: () -> Unit
) {
    var showActions by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("系统通话记录", fontWeight = FontWeight.SemiBold)
                        Text(
                            "数据来源：Android System CallLog Provider",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新系统记录")
                    }
                    Box {
                        IconButton(onClick = { showActions = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(
                            expanded = showActions,
                            onDismissRequest = { showActions = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("批量生成") },
                                onClick = { showActions = false; onBatchGenerate() }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onSingleGenerate,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("单个生成") }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                placeholder = { Text("搜索号码或联系人名称") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = callType == null,
                        onClick = { onCallTypeChange(null) },
                        label = { Text("全部") }
                    )
                }
                items(CallType.entries) { type ->
                    FilterChip(
                        selected = callType == type,
                        onClick = { onCallTypeChange(type) },
                        label = { Text(type.label) }
                    )
                }
            }
            when (state) {
                HomeUiState.PermissionRequired -> PermissionRequired(onRequestPermission)
                HomeUiState.Loading -> Centered { CircularProgressIndicator() }
                HomeUiState.Empty -> Centered { Text("系统 Provider 中没有匹配记录") }
                is HomeUiState.Error -> Centered {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is HomeUiState.Content -> SystemRecordList(state.records)
            }
        }
    }
}

@Composable
private fun PermissionRequired(onRequestPermission: () -> Unit) {
    Centered {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Phone, contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(Modifier.height(12.dp))
            Text("需要 READ_CALL_LOG 才能显示系统真实记录")
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRequestPermission) { Text("授予读取权限") }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun SystemRecordList(records: List<SystemCallLogRecord>) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(records, key = SystemCallLogRecord::id) { record -> SystemRecordCard(record) }
    }
}

@Composable
private fun SystemRecordCard(record: SystemCallLogRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    Modifier.fillMaxSize(),
                    shape = CircleShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Phone, contentDescription = null)
                } }
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    record.cachedName?.takeIf(String::isNotBlank) ?: record.number.ifBlank { "未知号码" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!record.cachedName.isNullOrBlank()) Text(
                    record.number,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "${formatRelativeDateTime(record.dateMillis)} · " +
                        "${record.callType?.label ?: "其他(${record.rawSystemType})"} · " +
                        formatDuration(record.durationSeconds),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOfNotNull(record.phoneAccountId, record.geocodedLocation)
                    .joinToString(" · ")
                    .takeIf(String::isNotBlank)
                    ?.let { Text(it, style = MaterialTheme.typography.labelSmall) }
            }
            val icon = when (record.callType) {
                CallType.INCOMING -> Icons.AutoMirrored.Rounded.CallReceived
                CallType.OUTGOING -> Icons.AutoMirrored.Rounded.CallMade
                CallType.MISSED, CallType.REJECTED, null -> Icons.AutoMirrored.Rounded.CallMissed
            }
            Icon(icon, contentDescription = record.callType?.label)
        }
    }
}
