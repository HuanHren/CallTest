package com.example.callloggenerator.ui.batch

import android.Manifest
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.R
import com.example.callloggenerator.domain.generator.CallTypeStrategy
import com.example.callloggenerator.domain.generator.DateRule
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.generator.NumberSelectionMode
import com.example.callloggenerator.domain.generator.SimStrategy
import com.example.callloggenerator.domain.generator.SlotApplicationMode
import com.example.callloggenerator.domain.generator.TimeGenerationMode
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.ui.components.HelperText
import com.example.callloggenerator.util.formatDuration
import com.example.callloggenerator.util.formatFullDateTime
import kotlinx.coroutines.flow.collectLatest

@Composable
fun BatchGenerateRoute(
    onBack: () -> Unit,
    viewModel: BatchGenerateViewModel = viewModel(factory = BatchGenerateViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val required = listOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.WRITE_CALL_LOG,
            Manifest.permission.READ_PHONE_STATE
        )
        val missing = required.filter { permission ->
            grants[permission] != true && ContextCompat.checkSelfPermission(
                context,
                permission
            ) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) viewModel.permissionsGranted() else viewModel.permissionDenied(missing)
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALL_LOG,
                    Manifest.permission.WRITE_CALL_LOG,
                    Manifest.permission.READ_PHONE_STATE
                )
            )
        }
    }
    BatchGenerateScreen(state, onBack, viewModel)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchGenerateScreen(
    state: BatchGenerateUiState,
    onBack: () -> Unit,
    viewModel: BatchGenerateViewModel
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("批量生成 · 系统直写") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { HelperText(R.string.helper_batch_intro) }
            item { SectionTitle("号码来源") }
            item {
                ChoiceChips(
                    listOf(NumberSourceMode.SPECIFIED to "指定号码", NumberSourceMode.REGION_RANDOM to "归属地随机"),
                    state.numberSourceMode
                ) { viewModel.updateState { copy(numberSourceMode = it) } }
            }
            if (state.numberSourceMode == NumberSourceMode.SPECIFIED) {
                item {
                    OutlinedTextField(
                        value = state.specifiedNumbers,
                        onValueChange = { value -> viewModel.updateState { copy(specifiedNumbers = value) } },
                        label = { Text("输入号码，一个一行") },
                        supportingText = { Text("当前有效号码：${state.validNumbers.size}") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4
                    )
                }
                item { HelperText(R.string.helper_batch_numbers) }
                item {
                    ChoiceChips(
                        listOf(NumberSelectionMode.SEQUENTIAL to "顺序", NumberSelectionMode.RANDOM to "随机"),
                        state.numberSelectionMode
                    ) { viewModel.updateState { copy(numberSelectionMode = it) } }
                }
                item {
                    HelperText(
                        if (state.numberSelectionMode == NumberSelectionMode.SEQUENTIAL) {
                            R.string.helper_batch_number_sequential
                        } else {
                            R.string.helper_batch_number_random
                        }
                    )
                }
                item {
                    ChoiceChips(
                        listOf(SlotApplicationMode.REPEAT_DAILY to "号码可重复", SlotApplicationMode.UNIQUE_IN_RANGE to "范围内不重复"),
                        state.applicationMode
                    ) { viewModel.updateState { copy(applicationMode = it) } }
                }
                item {
                    HelperText(
                        if (state.applicationMode == SlotApplicationMode.REPEAT_DAILY) {
                            R.string.helper_batch_number_repeat
                        } else {
                            R.string.helper_batch_number_unique
                        }
                    )
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextField(state.province, "省份（可选）", Modifier.weight(1f)) {
                            viewModel.updateState { copy(province = it) }
                        }
                        TextField(state.city, "城市（可选）", Modifier.weight(1f)) {
                            viewModel.updateState { copy(city = it) }
                        }
                    }
                }
                item { HelperText(R.string.helper_batch_region_unavailable) }
            }
            item { SectionTitle("生成数量") }
            item {
                NumberField(state.requestedCount, "1～300") {
                    viewModel.setDigits({ copy(requestedCount = it) }, it)
                }
            }
            item { HelperText(R.string.helper_batch_count) }
            item { SectionTitle("日期范围") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateButton("开始日期", state.startDate, { value -> viewModel.updateState { copy(startDate = value) } }, Modifier.weight(1f))
                    DateButton("结束日期", state.endDate, { value -> viewModel.updateState { copy(endDate = value) } }, Modifier.weight(1f))
                }
            }
            item { HelperText(R.string.helper_batch_dates) }
            item {
                ChoiceChips(
                    listOf(DateRule.EVERY_DAY to "每天", DateRule.LEGAL_WORKDAY to "周一至周五") ,
                    state.dateRule
                ) { viewModel.updateState { copy(dateRule = it) } }
            }
            item {
                HelperText(
                    if (state.dateRule == DateRule.EVERY_DAY) {
                        R.string.helper_batch_every_day
                    } else {
                        R.string.helper_batch_workday
                    }
                )
            }
            item { SectionTitle("时间生成模式") }
            item {
                ChoiceChips(
                    listOf(TimeGenerationMode.RANDOM_WITHIN_SLOTS to "范围内随机", TimeGenerationMode.RANDOM_INTERVAL to "开始间隔随机"),
                    state.timeMode
                ) { viewModel.updateState { copy(timeMode = it) } }
            }
            item {
                HelperText(
                    if (state.timeMode == TimeGenerationMode.RANDOM_WITHIN_SLOTS) {
                        R.string.helper_batch_time_random
                    } else {
                        R.string.helper_batch_time_interval
                    }
                )
            }
            if (state.timeMode == TimeGenerationMode.RANDOM_INTERVAL) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateButton(
                            "第一条日期",
                            state.intervalStart.toLocalDate(),
                            { date -> viewModel.updateState { copy(intervalStart = date.atTime(intervalStart.toLocalTime())) } },
                            Modifier.weight(1f)
                        )
                        TextField(
                            state.intervalStart.toLocalTime().toString(),
                            "开始时间 HH:mm",
                            Modifier.weight(1f)
                        ) { text ->
                            runCatching { java.time.LocalTime.parse(text) }.getOrNull()?.let { time ->
                                viewModel.updateState { copy(intervalStart = intervalStart.toLocalDate().atTime(time)) }
                            }
                        }
                    }
                }
                item { HelperText(R.string.helper_batch_interval_start) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(state.minIntervalSeconds, "最小间隔（秒）", Modifier.weight(1f)) {
                            viewModel.setDigits({ copy(minIntervalSeconds = it) }, it)
                        }
                        NumberField(state.maxIntervalSeconds, "最大间隔（秒）", Modifier.weight(1f)) {
                            viewModel.setDigits({ copy(maxIntervalSeconds = it) }, it)
                        }
                    }
                }
                item { HelperText(R.string.helper_batch_interval_range) }
            }
            item { SectionTitle("生成时段（最多 5 个，HH:mm）") }
            item { HelperText(R.string.helper_batch_slots) }
            itemsIndexed(state.timeSlots) { index, slot ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(slot.start, "开始", Modifier.weight(1f)) { viewModel.setTimeSlot(index, start = it) }
                    TextField(slot.end, "结束", Modifier.weight(1f)) { viewModel.setTimeSlot(index, end = it) }
                    IconButton(onClick = { viewModel.removeTimeSlot(index) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除时段")
                    }
                }
            }
            item {
                OutlinedButton(onClick = viewModel::addTimeSlot, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" 新增时段")
                }
            }
            item { SectionTitle("通话时长（秒）") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(state.minDurationSeconds, "最短", Modifier.weight(1f)) {
                        viewModel.setDigits({ copy(minDurationSeconds = it) }, it)
                    }
                    NumberField(state.maxDurationSeconds, "最长", Modifier.weight(1f)) {
                        viewModel.setDigits({ copy(maxDurationSeconds = it) }, it)
                    }
                }
            }
            item { HelperText(R.string.helper_batch_duration) }
            item { SectionTitle("通话类型") }
            item {
                ChoiceChips(
                    listOf<Pair<CallType?, String>>(null to "随机") + CallType.entries.map { it to it.label },
                    state.fixedCallType
                ) { viewModel.updateState { copy(fixedCallType = it) } }
            }
            item {
                HelperText(
                    if (state.fixedCallType == null) {
                        R.string.helper_batch_type_weighted
                    } else {
                        R.string.helper_batch_type_fixed
                    }
                )
            }
            if (state.fixedCallType == null) item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CallType.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { type ->
                                NumberField(state.typeWeights[type].orEmpty(), "${type.label}权重", Modifier.weight(1f)) { value ->
                                    viewModel.updateState { copy(typeWeights = typeWeights + (type to value.filter(Char::isDigit))) }
                                }
                            }
                        }
                    }
                }
            }
            item { SectionTitle("SIM 策略") }
            item {
                ChoiceChips(
                    listOf<Pair<SimSlot?, String>>(null to "随机") + listOf(SimSlot.SIM_1 to "SIM 1", SimSlot.SIM_2 to "SIM 2"),
                    state.fixedSim
                ) { selected ->
                    if (selected == null || selected in state.availableSimSlots) {
                        viewModel.updateState { copy(fixedSim = selected) }
                    }
                }
            }
            item { HelperText("当前检测到：${state.availableSimSlots.joinToString { it.label }}") }
            item { HelperText(R.string.helper_batch_sim) }
            item { SectionTitle("保存模板") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextField(state.presetName, "模板名称", Modifier.weight(1f), viewModel::setPresetName)
                    Button(onClick = viewModel::savePreset) { Text("保存") }
                }
            }
            item { HelperText(R.string.helper_batch_preset) }
            if (state.presets.isNotEmpty()) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.presets) { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.loadPreset(preset) },
                            label = { Text(preset.name) },
                            trailingIcon = {
                                IconButton(onClick = { viewModel.deletePreset(preset) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除模板")
                                }
                            }
                        )
                    }
                }
            }
            item { HelperText(R.string.helper_batch_preview) }
            item { OperationStatus(state.operation) }
            item {
                Button(
                    onClick = viewModel::requestPreview,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.isBusy) CircularProgressIndicator(strokeWidth = 2.dp)
                    else Text("批量生成 · 先预览")
                }
            }
        }
    }

    val preview = state.operation as? BatchOperationState.Preview
    if (preview != null) PreviewDialog(preview, state, viewModel::confirmWrite, viewModel::dismissOperation)
    val completed = state.operation as? BatchOperationState.Completed
    if (completed != null) ResultDialog(completed.result) {
        viewModel.dismissOperation()
        onBack()
    }
}

@Composable
private fun PreviewDialog(
    preview: BatchOperationState.Preview,
    state: BatchGenerateUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("生成预览：${preview.calls.size} 条系统记录") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item { Text("日期：${state.startDate} ～ ${state.endDate}") }
                item { Text("时段：${state.timeSlots.joinToString { "${it.start}～${it.end}" }}") }
                item { Text("时长：${state.minDurationSeconds}～${state.maxDurationSeconds} 秒") }
                if (state.timeMode == TimeGenerationMode.RANDOM_INTERVAL) item {
                    Text("结束后间隔：${state.minIntervalSeconds}～${state.maxIntervalSeconds} 秒")
                }
                if (preview.containsFuture) item {
                    Text("此次任务包含未来时间记录，确认后将一次性继续。", color = MaterialTheme.colorScheme.error)
                }
                items(preview.calls.take(5)) { call -> SampleCall(call) }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("确认写入系统") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun SampleCall(call: GeneratedCall) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp)) {
            Text(call.phoneNumber.masked())
            Text(formatFullDateTime(call.startTimestamp))
            Text("${call.callType.label} · ${formatDuration(call.durationSeconds)} · ${call.simSlot.label}")
        }
    }
}

@Composable
private fun OperationStatus(operation: BatchOperationState) {
    when (operation) {
        BatchOperationState.Idle -> Unit
        BatchOperationState.Planning -> Text("正在规划并执行完整校验…")
        is BatchOperationState.Preview -> Unit
        is BatchOperationState.Writing -> Column {
            Text("正在写入系统通话记录 ${operation.progress.completed} / ${operation.progress.requested}")
            LinearProgressIndicator(
                progress = { operation.progress.completed.toFloat() / operation.progress.requested.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth()
            )
            Text("成功：${operation.progress.success}　失败：${operation.progress.failed}")
        }
        is BatchOperationState.Completed -> Unit
        is BatchOperationState.Error -> Text(operation.message, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun ResultDialog(result: com.example.callloggenerator.domain.systemcalllog.BatchSystemWriteResult, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (result.failed == 0) "批量写入完成" else "批量写入部分成功") },
        text = {
            LazyColumn {
                item { Text("请求：${result.requested}\n成功：${result.success}\n失败：${result.failed}") }
                items(result.failures.take(20)) { Text("#${it.index} ${it.maskedNumber}: ${it.reason}") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭并刷新系统记录") } }
    )
}

@Composable
private fun <T> ChoiceChips(options: List<Pair<T, String>>, selected: T, onSelected: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelected(value) }, label = { Text(label) })
        }
    }
}

@Composable
private fun NumberField(value: String, label: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
        singleLine = true
    )
}

@Composable
private fun TextField(value: String, label: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, modifier = modifier, label = { Text(label) }, singleLine = true)
}

private fun String.masked() = if (length > 7) take(3) + "****" + takeLast(4) else "****"
