package com.example.callloggenerator.ui.calculator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.callloggenerator.domain.calculator.CalculatorOperator

@Composable
fun CalculatorRoute(
    onAdvanced: () -> Unit,
    onSettings: () -> Unit,
    viewModel: CalculatorViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalculatorScreen(
        display = state.display,
        expression = state.expression,
        onAdvanced = onAdvanced,
        onSettings = onSettings,
        onDigit = viewModel::digit,
        onDecimal = viewModel::decimal,
        onOperator = viewModel::operator,
        onEquals = viewModel::equals,
        onPercent = viewModel::percent,
        onSign = viewModel::toggleSign,
        onBackspace = viewModel::backspace,
        onClear = viewModel::clear
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalculatorScreen(
    display: String,
    expression: String,
    onAdvanced: () -> Unit,
    onSettings: () -> Unit,
    onDigit: (Char) -> Unit,
    onDecimal: () -> Unit,
    onOperator: (CalculatorOperator) -> Unit,
    onEquals: () -> Unit,
    onPercent: () -> Unit,
    onSign: () -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("计算器") },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "更多")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("高级功能") },
                            onClick = { menuOpen = false; onAdvanced() }
                        )
                        DropdownMenuItem(
                            text = { Text("设置") },
                            onClick = { menuOpen = false; onSettings() }
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.Bottom
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                expression,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                display,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(20.dp))
            CalculatorRow(
                CalcKey("AC", onClear, true),
                CalcKey("±", onSign, true),
                CalcKey("%", onPercent, true),
                CalcKey("÷", { onOperator(CalculatorOperator.DIVIDE) }, true)
            )
            CalculatorRow(
                CalcKey("7", { onDigit('7') }), CalcKey("8", { onDigit('8') }),
                CalcKey("9", { onDigit('9') }), CalcKey("×", { onOperator(CalculatorOperator.MULTIPLY) }, true)
            )
            CalculatorRow(
                CalcKey("4", { onDigit('4') }), CalcKey("5", { onDigit('5') }),
                CalcKey("6", { onDigit('6') }), CalcKey("−", { onOperator(CalculatorOperator.SUBTRACT) }, true)
            )
            CalculatorRow(
                CalcKey("1", { onDigit('1') }), CalcKey("2", { onDigit('2') }),
                CalcKey("3", { onDigit('3') }), CalcKey("+", { onOperator(CalculatorOperator.ADD) }, true)
            )
            CalculatorRow(
                CalcKey("⌫", onBackspace), CalcKey("0", { onDigit('0') }),
                CalcKey(".", onDecimal), CalcKey("=", onEquals, true)
            )
        }
    }
}

private data class CalcKey(val label: String, val action: () -> Unit, val accent: Boolean = false)

@Composable
private fun CalculatorRow(vararg keys: CalcKey) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        keys.forEach { key ->
            Button(
                onClick = key.action,
                modifier = Modifier.weight(1f).height(64.dp),
                shape = RoundedCornerShape(22.dp),
                colors = if (key.accent) ButtonDefaults.buttonColors()
                else ButtonDefaults.filledTonalButtonColors()
            ) {
                if (key.label == "⌫") Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "退格")
                else Text(key.label, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}
