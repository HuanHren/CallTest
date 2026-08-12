package com.example.callloggenerator.ui.calculator

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.callloggenerator.domain.calculator.CalculatorEngine
import com.example.callloggenerator.domain.calculator.CalculatorOperator
import com.example.callloggenerator.domain.calculator.CalculatorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CalculatorViewModel(
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val engine = CalculatorEngine()
    private val mutableState = MutableStateFlow(
        CalculatorState(
            display = savedStateHandle["display"] ?: "0",
            accumulator = savedStateHandle["accumulator"],
            pendingOperator = savedStateHandle.get<String>("operator")?.let(CalculatorOperator::valueOf),
            replaceDisplay = savedStateHandle["replace"] ?: false,
            expression = savedStateHandle["expression"] ?: "",
            error = savedStateHandle["error"]
        )
    )
    val state: StateFlow<CalculatorState> = mutableState.asStateFlow()

    fun digit(value: Char) = update { engine.digit(it, value) }
    fun decimal() = update(engine::decimal)
    fun operator(value: CalculatorOperator) = update { engine.operator(it, value) }
    fun equals() = update(engine::equals)
    fun percent() = update(engine::percent)
    fun toggleSign() = update(engine::toggleSign)
    fun backspace() = update(engine::backspace)
    fun clear() = save(engine.clear())

    private fun update(transform: (CalculatorState) -> CalculatorState) {
        save(transform(state.value))
    }

    private fun save(value: CalculatorState) {
        mutableState.value = value
        savedStateHandle["display"] = value.display
        savedStateHandle["accumulator"] = value.accumulator
        savedStateHandle["operator"] = value.pendingOperator?.name
        savedStateHandle["replace"] = value.replaceDisplay
        savedStateHandle["expression"] = value.expression
        savedStateHandle["error"] = value.error
    }
}
