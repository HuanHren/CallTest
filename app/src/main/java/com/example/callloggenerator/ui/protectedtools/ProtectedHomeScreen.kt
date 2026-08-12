package com.example.callloggenerator.ui.protectedtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Dataset
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectedHomeScreen(
    onReturnCalculator: () -> Unit,
    onSingle: () -> Unit,
    onBatch: () -> Unit,
    onRecords: () -> Unit,
    onTemplates: () -> Unit,
    onData: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("高级功能") },
                navigationIcon = {
                    IconButton(onClick = onReturnCalculator) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回计算器并锁定")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { ToolCard("单个生成", "直接写入系统通话记录", Icons.Rounded.Call, onSingle) }
            item { ToolCard("批量生成", "规划、预览并写入系统", Icons.Rounded.Dataset, onBatch) }
            item { ToolCard("系统通话记录", "读取 Android CallLog Provider", Icons.Rounded.Phone, onRecords) }
            item { ToolCard("模板", "在批量生成页面管理参数模板", Icons.AutoMirrored.Rounded.List, onTemplates) }
            item { ToolCard("数据管理", "兼容管理旧版本地数据", Icons.Rounded.Dataset, onData) }
            item { ToolCard("隐私设置", "自动锁定和截图保护", Icons.Rounded.Settings, onSettings) }
            item { ToolCard("关于", "隐私模式与系统直写说明", Icons.Rounded.Info, onAbout) }
        }
    }
}

@Composable
private fun ToolCard(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(subtitle) },
            leadingContent = { Icon(icon, contentDescription = null) }
        )
    }
}
