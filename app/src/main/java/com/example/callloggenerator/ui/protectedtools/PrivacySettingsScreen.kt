package com.example.callloggenerator.ui.protectedtools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.callloggenerator.security.PrivacyPreferences
import com.example.callloggenerator.security.SessionLockManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacySettingsScreen(
    preferences: PrivacyPreferences,
    lockManager: SessionLockManager,
    onBack: () -> Unit,
    onSecureChanged: (Boolean) -> Unit
) {
    var timeout by remember { mutableStateOf(preferences.lockTimeoutMillis) }
    var secure by remember { mutableStateOf(preferences.blockScreenshots) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("隐私设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("离开前台后自动锁定")
            listOf(0L to "立即", 30_000L to "30 秒", 60_000L to "1 分钟", 300_000L to "5 分钟")
                .forEach { (value, label) ->
                    FilterChip(
                        selected = timeout == value,
                        onClick = {
                            timeout = value
                            preferences.lockTimeoutMillis = value
                            lockManager.setTimeout(value)
                        },
                        label = { Text(label) }
                    )
                }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text("阻止受保护页面截图和最近任务缩略图")
                Switch(
                    checked = secure,
                    onCheckedChange = {
                        secure = it
                        preferences.blockScreenshots = it
                        onSecureChanged(it)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutPrivacyScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关于") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("CallLogGenerator Privacy Mode")
            Text("默认页面为可正常使用的计算器。高级功能需要 PIN、指纹或设备凭据认证。")
            Text("通话生成功能继续通过 Android System CallLog Provider 直接写入。")
        }
    }
}
