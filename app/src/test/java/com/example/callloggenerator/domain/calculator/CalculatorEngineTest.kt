package com.example.callloggenerator.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CalculatorEngineTest {
    private val engine = CalculatorEngine()

    @Test fun onePlusOne() = assertEquals("2", calculate("1", CalculatorOperator.ADD, "1"))
    @Test fun tenMinusThree() = assertEquals("7", calculate("10", CalculatorOperator.SUBTRACT, "3"))
    @Test fun fiveTimesSix() = assertEquals("30", calculate("5", CalculatorOperator.MULTIPLY, "6"))
    @Test fun tenDividedByTwo() = assertEquals("5", calculate("10", CalculatorOperator.DIVIDE, "2"))

    @Test fun decimalCalculation() {
        var state = input("1")
        state = engine.decimal(state)
        state = engine.digit(state, '5')
        state = engine.operator(state, CalculatorOperator.ADD)
        state = engine.digit(state, '2')
        assertEquals("3.5", engine.equals(state).display)
    }

    @Test fun negativeNumber() {
        var state = input("5")
        state = engine.toggleSign(state)
        assertEquals("-5", state.display)
    }

    @Test fun divideByZeroReturnsError() {
        var state = input("10")
        state = engine.operator(state, CalculatorOperator.DIVIDE)
        state = engine.digit(state, '0')
        state = engine.equals(state)
        assertNotNull(state.error)
        assertEquals("错误", state.display)
    }

    @Test fun clearResetsEverything() {
        assertEquals(CalculatorState(), engine.clear())
    }

    @Test fun backspaceRemovesLastDigit() {
        assertEquals("12", engine.backspace(input("123")).display)
    }

    @Test fun continuousCalculationUsesPreviousResult() {
        var state = input("2")
        state = engine.operator(state, CalculatorOperator.ADD)
        state = engine.digit(state, '3')
        state = engine.operator(state, CalculatorOperator.MULTIPLY)
        state = engine.digit(state, '4')
        assertEquals("20", engine.equals(state).display)
    }

    private fun calculate(left: String, operator: CalculatorOperator, right: String): String {
        var state = input(left)
        state = engine.operator(state, operator)
        right.forEach { state = engine.digit(state, it) }
        return engine.equals(state).display
    }

    private fun input(value: String): CalculatorState {
        var state = engine.clear()
        value.forEach { state = engine.digit(state, it) }
        return state
    }
}
