package com.example.callloggenerator.ui.batch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewModelScope
import com.example.callloggenerator.CallLogApplication
import com.example.callloggenerator.data.repository.GenerationPresetRepository
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.generator.BatchGenerationParams
import com.example.callloggenerator.domain.generator.BatchGenerationPlanner
import com.example.callloggenerator.domain.generator.CallTypeStrategy
import com.example.callloggenerator.domain.generator.DateRule
import com.example.callloggenerator.domain.generator.GenerationPlanResult
import com.example.callloggenerator.domain.generator.GenerationPreset
import com.example.callloggenerator.domain.generator.GeneratedCall
import com.example.callloggenerator.domain.generator.NumberSelectionMode
import com.example.callloggenerator.domain.generator.NumberSource
import com.example.callloggenerator.domain.generator.SimStrategy
import com.example.callloggenerator.domain.generator.SlotApplicationMode
import com.example.callloggenerator.domain.generator.TimeGenerationMode
import com.example.callloggenerator.domain.generator.TimeSlot
import com.example.callloggenerator.domain.generator.WeekdayFallbackWorkdayProvider
import com.example.callloggenerator.domain.model.CallType
import com.example.callloggenerator.domain.model.SimSlot
import com.example.callloggenerator.domain.systemcalllog.BatchSystemCallLogService
import com.example.callloggenerator.domain.systemcalllog.BatchSystemWriteProgress
import com.example.callloggenerator.domain.systemcalllog.BatchSystemWriteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class NumberSourceMode { SPECIFIED, REGION_RANDOM }

data class TimeSlotInput(val start: String, val end: String)

sealed interface BatchOperationState {
    data object Idle : BatchOperationState
    data object Planning : BatchOperationState
    data class Preview(val calls: List<GeneratedCall>, val containsFuture: Boolean) : BatchOperationState
    data class Writing(val progress: BatchSystemWriteProgress) : BatchOperationState
    data class Completed(val result: BatchSystemWriteResult) : BatchOperationState
    data class Error(val message: String) : BatchOperationState
}

sealed interface BatchEvent {
    data object RequestPermissions : BatchEvent
}

data class BatchGenerateUiState(
    val numberSourceMode: NumberSourceMode = NumberSourceMode.SPECIFIED,
    val specifiedNumbers: String = "13800138000\n13912345678",
    val province: String = "",
    val city: String = "",
    val numberSelectionMode: NumberSelectionMode = NumberSelectionMode.SEQUENTIAL,
    val applicationMode: SlotApplicationMode = SlotApplicationMode.REPEAT_DAILY,
    val requestedCount: String = "10",
    val startDate: LocalDate = LocalDate.now().minusDays(1),
    val endDate: LocalDate = LocalDate.now(),
    val dateRule: DateRule = DateRule.EVERY_DAY,
    val timeMode: TimeGenerationMode = TimeGenerationMode.RANDOM_WITHIN_SLOTS,
    val intervalStart: LocalDateTime = LocalDateTime.now().minusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0),
    val timeSlots: List<TimeSlotInput> = listOf(
        TimeSlotInput("09:00", "12:00"),
        TimeSlotInput("13:30", "18:00")
    ),
    val minIntervalSeconds: String = "3",
    val maxIntervalSeconds: String = "300",
    val minDurationSeconds: String = "1",
    val maxDurationSeconds: String = "300",
    val fixedCallType: CallType? = null,
    val typeWeights: Map<CallType, String> = mapOf(
        CallType.OUTGOING to "40",
        CallType.INCOMING to "40",
        CallType.MISSED to "15",
        CallType.REJECTED to "5"
    ),
    val fixedSim: SimSlot? = SimSlot.SIM_1,
    val availableSimSlots: Set<SimSlot> = setOf(SimSlot.SIM_1, SimSlot.SIM_2),
    val operation: BatchOperationState = BatchOperationState.Idle,
    val presets: List<GenerationPreset> = emptyList(),
    val presetName: String = ""
) {
    val validNumbers: List<String> get() = BatchGenerationPlanner.normalizeNumbers(specifiedNumbers.lines())
    val isBusy: Boolean get() = operation is BatchOperationState.Planning || operation is BatchOperationState.Writing
}

class BatchGenerateViewModel(
    private val planner: BatchGenerationPlanner,
    private val systemRepository: SystemCallLogRepository,
    private val writer: BatchSystemCallLogService,
    private val presetRepository: GenerationPresetRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow(BatchGenerateUiState())
    val uiState: StateFlow<BatchGenerateUiState> = mutableState.asStateFlow()
    private val eventChannel = Channel<BatchEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            presetRepository.observePresets()
                .catch { error -> update { copy(operation = BatchOperationState.Error(error.message ?: "读取模板失败")) } }
                .collect { update { copy(presets = it) } }
        }
    }

    fun updateState(transform: BatchGenerateUiState.() -> BatchGenerateUiState) = update {
        transform().copy(operation = BatchOperationState.Idle)
    }

    fun setDigits(transform: BatchGenerateUiState.(String) -> BatchGenerateUiState, value: String) =
        updateState { transform(value.filter(Char::isDigit)) }

    fun addTimeSlot() = updateState {
        if (timeSlots.size >= 5) copy(operation = BatchOperationState.Error("最多支持 5 个生成时段"))
        else copy(timeSlots = timeSlots + TimeSlotInput("09:00", "10:00"))
    }

    fun removeTimeSlot(index: Int) = updateState {
        copy(timeSlots = timeSlots.filterIndexed { i, _ -> i != index })
    }

    fun setTimeSlot(index: Int, start: String? = null, end: String? = null) = updateState {
        copy(timeSlots = timeSlots.mapIndexed { i, item ->
            if (i == index) item.copy(start = start ?: item.start, end = end ?: item.end) else item
        })
    }

    fun requestPreview() {
        if (mutableState.value.isBusy) return
        eventChannel.trySend(BatchEvent.RequestPermissions)
    }

    fun permissionsGranted() {
        update { copy(operation = BatchOperationState.Planning) }
        viewModelScope.launch {
            val available = runCatching { systemRepository.availableSimSlots() }.getOrDefault(emptySet())
            val effective = available.ifEmpty { mutableState.value.availableSimSlots }
            val state = mutableState.value.copy(availableSimSlots = effective)
            mutableState.value = state
            val result = withContext(Dispatchers.Default) {
                runCatching { planner.plan(state.toParams()) }
                    .getOrElse { GenerationPlanResult.InvalidParams(it.message ?: "参数解析失败") }
            }
            update {
                copy(operation = when (result) {
                    is GenerationPlanResult.Success -> BatchOperationState.Preview(
                        result.calls,
                        result.calls.any { it.startTimestamp > System.currentTimeMillis() }
                    )
                    is GenerationPlanResult.InvalidParams -> BatchOperationState.Error(result.reason)
                    is GenerationPlanResult.InsufficientTimeCapacity -> BatchOperationState.Error(
                        "当前日期、时间段、通话时长和间隔不足以容纳 ${result.requested} 条记录" +
                            (result.possible?.let { "，当前最多规划 $it 条" } ?: "")
                    )
                    is GenerationPlanResult.InsufficientNumberCapacity -> BatchOperationState.Error(
                        "范围内不重复时只有 ${result.possible} 个号码，无法生成 ${result.requested} 条"
                    )
                })
            }
        }
    }

    fun permissionDenied(missing: List<String>) = update {
        copy(operation = BatchOperationState.Error("缺少系统权限：${missing.joinToString()}"))
    }

    fun confirmWrite() {
        val preview = mutableState.value.operation as? BatchOperationState.Preview ?: return
        if (mutableState.value.isBusy) return
        val total = preview.calls.size
        update {
            copy(operation = BatchOperationState.Writing(BatchSystemWriteProgress(0, total, 0, 0)))
        }
        viewModelScope.launch {
            val result = writer.write(preview.calls) { progress ->
                mutableState.value = mutableState.value.copy(
                    operation = BatchOperationState.Writing(progress)
                )
            }
            update { copy(operation = BatchOperationState.Completed(result)) }
        }
    }

    fun dismissOperation() = update { copy(operation = BatchOperationState.Idle) }
    fun setPresetName(value: String) = update { copy(presetName = value) }

    fun savePreset() {
        val state = mutableState.value
        if (state.presetName.isBlank()) {
            update { copy(operation = BatchOperationState.Error("请输入模板名称")) }
            return
        }
        val params = runCatching { state.toParams() }.getOrElse {
            update { copy(operation = BatchOperationState.Error(it.message ?: "模板参数无效")) }
            return
        }
        viewModelScope.launch {
            runCatching {
                presetRepository.save(GenerationPreset(name = state.presetName.trim(), batchParams = params))
            }.onFailure { error ->
                update { copy(operation = BatchOperationState.Error(error.message ?: "保存模板失败")) }
            }
        }
    }

    fun loadPreset(preset: GenerationPreset) {
        val params = preset.batchParams ?: return
        mutableState.value = mutableState.value.fromParams(params).copy(
            presetName = preset.name,
            operation = BatchOperationState.Idle
        )
    }

    fun deletePreset(preset: GenerationPreset) = viewModelScope.launch {
        runCatching { presetRepository.delete(preset) }
    }.let { Unit }

    private fun BatchGenerateUiState.toParams(): BatchGenerationParams {
        val slots = timeSlots.map { TimeSlot(LocalTime.parse(it.start), LocalTime.parse(it.end)) }
        return BatchGenerationParams(
            numberSource = if (numberSourceMode == NumberSourceMode.SPECIFIED) {
                NumberSource.Specified(validNumbers, numberSelectionMode, applicationMode)
            } else NumberSource.RegionRandom(province.ifBlank { null }, city.ifBlank { null }),
            requestedCount = requestedCount.toIntOrNull() ?: error("生成数量无效"),
            startDate = startDate,
            endDate = endDate,
            dateRule = dateRule,
            timeGenerationMode = timeMode,
            timeSlots = slots,
            intervalStart = intervalStart,
            minIntervalSeconds = minIntervalSeconds.toLongOrNull() ?: error("最小间隔无效"),
            maxIntervalSeconds = maxIntervalSeconds.toLongOrNull() ?: error("最大间隔无效"),
            minDurationSeconds = minDurationSeconds.toLongOrNull() ?: error("最短时长无效"),
            maxDurationSeconds = maxDurationSeconds.toLongOrNull() ?: error("最长时长无效"),
            callTypeStrategy = fixedCallType?.let(CallTypeStrategy::Fixed)
                ?: CallTypeStrategy.Weighted(CallType.entries.associateWith { typeWeights[it]?.toIntOrNull() ?: 0 }),
            simStrategy = fixedSim?.let(SimStrategy::Fixed) ?: SimStrategy.RandomAvailable,
            availableSimSlots = availableSimSlots
        )
    }

    private fun BatchGenerateUiState.fromParams(params: BatchGenerationParams): BatchGenerateUiState {
        val specified = params.numberSource as? NumberSource.Specified
        val region = params.numberSource as? NumberSource.RegionRandom
        return copy(
            numberSourceMode = if (specified != null) NumberSourceMode.SPECIFIED else NumberSourceMode.REGION_RANDOM,
            specifiedNumbers = specified?.numbers?.joinToString("\n") ?: specifiedNumbers,
            province = region?.province.orEmpty(),
            city = region?.city.orEmpty(),
            numberSelectionMode = specified?.selectionMode ?: numberSelectionMode,
            applicationMode = specified?.applicationMode ?: applicationMode,
            requestedCount = params.requestedCount.toString(),
            startDate = params.startDate,
            endDate = params.endDate,
            dateRule = params.dateRule,
            timeMode = params.timeGenerationMode,
            intervalStart = params.intervalStart,
            timeSlots = params.timeSlots.map { TimeSlotInput(it.start.toString(), it.end.toString()) },
            minIntervalSeconds = params.minIntervalSeconds.toString(),
            maxIntervalSeconds = params.maxIntervalSeconds.toString(),
            minDurationSeconds = params.minDurationSeconds.toString(),
            maxDurationSeconds = params.maxDurationSeconds.toString(),
            fixedCallType = (params.callTypeStrategy as? CallTypeStrategy.Fixed)?.type,
            typeWeights = (params.callTypeStrategy as? CallTypeStrategy.Weighted)?.weights
                ?.mapValues { it.value.toString() } ?: typeWeights,
            fixedSim = (params.simStrategy as? SimStrategy.Fixed)?.slot,
            availableSimSlots = params.availableSimSlots
        )
    }

    private fun update(transform: BatchGenerateUiState.() -> BatchGenerateUiState) {
        mutableState.value = mutableState.value.transform()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as CallLogApplication
                return BatchGenerateViewModel(
                    planner = BatchGenerationPlanner(),
                    systemRepository = app.container.systemCallLogRepository,
                    writer = app.container.batchSystemCallLogService,
                    presetRepository = app.container.generationPresetRepository
                ) as T
            }
        }
    }
}
