package com.example.callloggenerator.ui.editor

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.R
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogWriteResult
import com.example.callloggenerator.ui.components.HelperText
import com.example.callloggenerator.util.formatEditorDate
import com.example.callloggenerator.util.formatEditorTime
import kotlinx.coroutines.flow.collectLatest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun EditorRoute(
    onBack: () -> Unit,
    viewModel: EditorViewModel = viewModel(factory = EditorViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var confirmFuture by remember { mutableStateOf(false) }
    var writeResult by remember { mutableStateOf<SystemCallLogWriteResult?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val required = listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG)
        val missing = required.filter { permission ->
            grants[permission] != true && ContextCompat.checkSelfPermission(
                context,
                permission
            ) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) viewModel.writePreparedToSystem()
        else viewModel.reportPermissionDenied(missing)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { event ->
            when (event) {
                EditorEvent.Saved -> onBack()
                is EditorEvent.RequestPermissions -> {
                    val permissions = buildList {
                        add(Manifest.permission.READ_CALL_LOG)
                        add(Manifest.permission.WRITE_CALL_LOG)
                        if (event.includePhoneState) add(Manifest.permission.READ_PHONE_STATE)
                    }
                    permissionLauncher.launch(permissions.toTypedArray())
                }
                EditorEvent.FutureConfirmationRequired -> confirmFuture = true
                is EditorEvent.WriteFinished -> writeResult = event.result
                is EditorEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    EditorScreen(
        state = state,
        isEditing = viewModel.isEditing,
        onBack = onBack,
        onNameChange = viewModel::setName,
        onPhoneChange = viewModel::setPhone,
        onCallTypeChange = viewModel::setCallType,
        onTimestampChange = viewModel::setTimestamp,
        onDurationHoursChange = viewModel::setDurationHours,
        onDurationMinutesChange = viewModel::setDurationMinutes,
        onDurationSecondsChange = viewModel::setDurationSeconds,
        onSimSlotChange = viewModel::setSimSlot,
        onLocationChange = viewModel::setLocation,
        onAvatarModeChange = viewModel::setAvatarUsesInitial,
        onSave = viewModel::save,
        snackbarHostState = snackbarHostState
    )

    if (confirmFuture) {
        AlertDialog(
            onDismissRequest = { confirmFuture = false },
            title = { Text("确认未来时间") },
            text = { Text("你正在创建未来时间的系统通话记录。确认继续写入吗？") },
            confirmButton = {
                TextButton(onClick = { confirmFuture = false; viewModel.save(allowFuture = true) }) {
                    Text("继续")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmFuture = false }) { Text("取消") }
            }
        )
    }
    writeResult?.let { result ->
        AlertDialog(
            onDismissRequest = { writeResult = null },
            title = { Text(if (result is SystemCallLogWriteResult.Success) "已写入系统通话记录" else "生成结果") },
            text = { Text(result.toSingleGenerationMessage()) },
            confirmButton = {
                TextButton(onClick = {
                    writeResult = null
                    if (result is SystemCallLogWriteResult.Success) onBack()
                }) { Text(if (result is SystemCallLogWriteResult.Success) "返回系统记录" else "关闭") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(
    state: EditorUiState,
    isEditing: Boolean,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onCallTypeChange: (CallType) -> Unit,
    onTimestampChange: (Long) -> Unit,
    onDurationHoursChange: (String) -> Unit,
    onDurationMinutesChange: (String) -> Unit,
    onDurationSecondsChange: (String) -> Unit,
    onSimSlotChange: (SimSlot) -> Unit,
    onLocationChange: (String) -> Unit,
    onAvatarModeChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    snackbarHostState: SnackbarHostState
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (isEditing) "编辑本地旧记录" else "单个生成"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when {
            state.isLoading -> androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            state.loadError != null -> androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) { Text(state.loadError, color = MaterialTheme.colorScheme.error) }
            else -> EditorForm(
                state = state,
                isEditing = isEditing,
                modifier = Modifier.padding(padding),
                onNameChange = onNameChange,
                onPhoneChange = onPhoneChange,
                onCallTypeChange = onCallTypeChange,
                onTimestampChange = onTimestampChange,
                onDurationHoursChange = onDurationHoursChange,
                onDurationMinutesChange = onDurationMinutesChange,
                onDurationSecondsChange = onDurationSecondsChange,
                onSimSlotChange = onSimSlotChange,
                onLocationChange = onLocationChange,
                onAvatarModeChange = onAvatarModeChange,
                onSave = onSave
            )
        }
    }
}

@Composable
private fun EditorForm(
    state: EditorUiState,
    isEditing: Boolean,
    modifier: Modifier = Modifier,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onCallTypeChange: (CallType) -> Unit,
    onTimestampChange: (Long) -> Unit,
    onDurationHoursChange: (String) -> Unit,
    onDurationMinutesChange: (String) -> Unit,
    onDurationSecondsChange: (String) -> Unit,
    onSimSlotChange: (SimSlot) -> Unit,
    onLocationChange: (String) -> Unit,
    onAvatarModeChange: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HelperText(
                if (isEditing) "此页面仅用于编辑应用中已有的旧记录。"
                else androidx.compose.ui.res.stringResource(R.string.helper_single_intro)
            )
        }
        item { SectionTitle(if (isEditing) "联系人" else "号码") }
        if (isEditing) {
            item {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("姓名") },
                    singleLine = true,
                    isError = state.nameError != null,
                    supportingText = state.nameError?.let { message -> { Text(message) } }
                )
            }
        }
        item {
            OutlinedTextField(
                value = state.phoneNumber,
                onValueChange = onPhoneChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("手机号码") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = state.phoneError != null,
                supportingText = state.phoneError?.let { message -> { Text(message) } }
            )
        }
        if (!isEditing) item { HelperText(R.string.helper_single_number) }

        item { SectionTitle("通话信息") }
        item {
            ChoiceRow(
                values = CallType.entries,
                selected = state.callType,
                label = CallType::label,
                onSelected = onCallTypeChange
            )
        }
        if (!isEditing) item {
            HelperText(
                if (state.callType == CallType.MISSED || state.callType == CallType.REJECTED) {
                    R.string.helper_single_type_unanswered
                } else {
                    R.string.helper_single_type_answered
                }
            )
        }
        item {
            DateTimeFields(
                timestamp = state.startTimestamp,
                onTimestampChange = onTimestampChange
            )
        }
        if (!isEditing) item { HelperText(R.string.helper_single_datetime) }
        item {
            Column {
                Text("通话时长", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DurationField("小时", state.durationHours, onDurationHoursChange, Modifier.weight(1f))
                    DurationField("分钟", state.durationMinutes, onDurationMinutesChange, Modifier.weight(1f))
                    DurationField("秒", state.durationSeconds, onDurationSecondsChange, Modifier.weight(1f))
                }
                state.durationError?.let {
                    Text(
                        it,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        if (!isEditing) item { HelperText(R.string.helper_single_duration) }

        item { SectionTitle("SIM 卡") }
        item {
            Column {
                ChoiceRow(
                    values = if (isEditing) SimSlot.entries else listOf(SimSlot.SIM_1, SimSlot.SIM_2),
                    selected = state.simSlot,
                    label = SimSlot::label,
                    onSelected = onSimSlotChange
                )
            }
        }
        if (!isEditing) item { HelperText(R.string.helper_single_sim) }
        if (isEditing) {
            item {
                OutlinedTextField(
                    value = state.location,
                    onValueChange = onLocationChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("归属地（可选）") },
                    placeholder = { Text("例如：河南 郑州") },
                    singleLine = true
                )
            }
            item {
                Column {
                    Text("头像", style = MaterialTheme.typography.labelLarge)
                    ChoiceRow(
                        values = listOf(true, false),
                        selected = state.avatarUsesInitial,
                        label = { if (it) "姓名首字母" else "默认头像" },
                        onSelected = onAvatarModeChange
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = !state.isSaving
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.width(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    when {
                        state.isSaving -> "正在写入系统并验证"
                        isEditing -> "保存本地旧记录"
                        else -> "开始生成"
                    }
                )
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

private fun SystemCallLogWriteResult.toSingleGenerationMessage(): String = when (this) {
    is SystemCallLogWriteResult.Success ->
        "系统通话记录写入并验证成功。\n" +
            "号码：${verified.number}\n时间戳：${verified.dateMillis}\n" +
            "系统类型：${verified.systemType}\n时长：${verified.durationSeconds} 秒\n\n" +
            "请打开 MIUI 电话 → 最近通话，确认该号码是否出现。"
    is SystemCallLogWriteResult.AlreadySynced -> "该记录已经写入：$uri"
    is SystemCallLogWriteResult.PermissionDenied -> "缺少权限：${missingPermissions.joinToString()}"
    SystemCallLogWriteResult.ProviderUnavailable -> "系统通话记录服务不可用。"
    SystemCallLogWriteResult.InsertReturnedNull -> "系统没有返回写入结果。"
    is SystemCallLogWriteResult.VerificationFailed -> "记录已提交，但回读验证失败：$reason"
    is SystemCallLogWriteResult.SecurityError -> "系统拒绝访问：$message"
    is SystemCallLogWriteResult.InvalidRecord -> "记录无效：$message"
    is SystemCallLogWriteResult.UnknownError -> "写入失败：$message"
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun <T> ChoiceRow(
    values: List<T>,
    selected: T,
    label: (T) -> String,
    onSelected: (T) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(values) { value ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelected(value) },
                label = { Text(label(value)) }
            )
        }
    }
}

@Composable
private fun DateTimeFields(timestamp: Long, onTimestampChange: (Long) -> Unit) {
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    val dateTime = Instant.ofEpochMilli(timestamp).atZone(zone)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = {
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val selectedDate = LocalDate.of(year, month + 1, day)
                        onTimestampChange(
                            selectedDate.atTime(dateTime.toLocalTime()).atZone(zone).toInstant().toEpochMilli()
                        )
                    },
                    dateTime.year,
                    dateTime.monthValue - 1,
                    dateTime.dayOfMonth
                ).show()
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(formatEditorDate(timestamp))
        }
        OutlinedButton(
            onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        onTimestampChange(
                            dateTime.toLocalDate().atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
                        )
                    },
                    dateTime.hour,
                    dateTime.minute,
                    true
                ).show()
            }
        ) {
            Icon(Icons.Rounded.Schedule, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(formatEditorTime(timestamp))
        }
    }
}

@Composable
private fun DurationField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
    )
}
