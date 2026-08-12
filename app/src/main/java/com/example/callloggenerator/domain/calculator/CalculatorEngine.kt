package com.example.callloggenerator.domain.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class CalculatorState(
    val display: String = "0",
    val accumulator: String? = null,
    val pendingOperator: CalculatorOperator? = null,
    val replaceDisplay: Boolean = false,
    val expression: String = "",
    val error: String? = null
)

enum class CalculatorOperator(val symbol: String) {
    ADD("+"), SUBTRACT("−"), MULTIPLY("×"), DIVIDE("÷")
}

class CalculatorEngine {
    fun digit(state: CalculatorState, digit: Char): CalculatorState {
        require(digit in '0'..'9')
        val value = when {
            state.error != null || state.replaceDisplay -> digit.toString()
            state.display == "0" -> digit.toString()
            state.display == "-0" -> "-$digit"
            state.display.length >= MAX_DISPLAY_LENGTH -> state.display
            else -> state.display + digit
        }
        return state.copy(display = value, replaceDisplay = false, error = null)
    }

    fun decimal(state: CalculatorState): CalculatorState {
        if (state.error != null || state.replaceDisplay) {
            return state.copy(display = "0.", replaceDisplay = false, error = null)
        }
        if ('.' in state.display) return state
        return state.copy(display = state.display + ".")
    }

    fun operator(state: CalculatorState, operator: CalculatorOperator): CalculatorState {
        if (state.error != null) return clear()
        if (state.pendingOperator != null && !state.replaceDisplay) {
            val evaluated = evaluate(state)
            if (evaluated.error != null) return evaluated
            return evaluated.copy(
                accumulator = evaluated.display,
                pendingOperator = operator,
                replaceDisplay = true,
                expression = "${evaluated.display} ${operator.symbol}"
            )
        }
        return state.copy(
            accumulator = state.accumulator ?: normalized(state.display),
            pendingOperator = operator,
            replaceDisplay = true,
            expression = "${state.accumulator ?: normalized(state.display)} ${operator.symbol}"
        )
    }

    fun equals(state: CalculatorState): CalculatorState {
        if (state.error != null || state.pendingOperator == null || state.accumulator == null) return state
        return evaluate(state).copy(accumulator = null, pendingOperator = null, replaceDisplay = true)
    }

    fun percent(state: CalculatorState): CalculatorState {
        if (state.error != null) return clear()
        val value = parse(state.display).divide(BigDecimal(100), MATH_CONTEXT)
        return state.copy(display = format(value), replaceDisplay = true)
    }

    fun toggleSign(state: CalculatorState): CalculatorState {
        if (state.error != null) return clear()
        val display = when {
            state.display.startsWith("-") -> state.display.drop(1)
            state.display == "0" -> "-0"
            else -> "-${state.display}"
        }
        return state.copy(display = display)
    }

    fun backspace(state: CalculatorState): CalculatorState {
        if (state.error != null || state.replaceDisplay) return clear()
        val next = state.display.dropLast(1).takeUnless { it.isEmpty() || it == "-" } ?: "0"
        return state.copy(display = next)
    }

    fun clear(): CalculatorState = CalculatorState()

    private fun evaluate(state: CalculatorState): CalculatorState {
        val left = parse(requireNotNull(state.accumulator))
        val right = parse(state.display)
        val result = when (state.pendingOperator) {
            CalculatorOperator.ADD -> left.add(right, MATH_CONTEXT)
            CalculatorOperator.SUBTRACT -> left.subtract(right, MATH_CONTEXT)
            CalculatorOperator.MULTIPLY -> left.multiply(right, MATH_CONTEXT)
            CalculatorOperator.DIVIDE -> {
                if (right.compareTo(BigDecimal.ZERO) == 0) {
                    return state.copy(
                        display = "错误",
                        expression = "不能除以零",
                        error = "不能除以零",
                        accumulator = null,
                        pendingOperator = null,
                        replaceDisplay = true
                    )
                }
                left.divide(right, MATH_CONTEXT)
            }
            null -> right
        }
        val formatted = format(result)
        return state.copy(
            display = formatted,
            expression = "${state.accumulator} ${state.pendingOperator?.symbol} ${state.display} =",
            error = null
        )
    }

    private fun parse(value: String): BigDecimal = value.removeSuffix(".").let {
        if (it == "-0") BigDecimal.ZERO else BigDecimal(it)
    }

    private fun normalized(value: String) = format(parse(value))

    private fun format(value: BigDecimal): String = value
        .setScale(DISPLAY_SCALE, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()

    private companion object {
        val MATH_CONTEXT = MathContext(16, RoundingMode.HALF_UP)
        const val DISPLAY_SCALE = 10
        const val MAX_DISPLAY_LENGTH = 18
    }
}
