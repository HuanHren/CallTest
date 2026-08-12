package com.example.callloggenerator.ui.backup

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.callloggenerator.data.backup.BackupManager
import com.example.callloggenerator.data.backup.ImportStrategy
import com.example.callloggenerator.data.entity.CallLogEntity
import com.example.callloggenerator.data.database.CallLogDatabase
import com.example.callloggenerator.ui.theme.CallLogGeneratorTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportPreviewUiTest {
    @get:Rule
    val composeRule = createComposeRule()
    private var database: CallLogDatabase? = null

    @After
    fun tearDown() = database?.close()

    @Test
    fun parsedJsonPreview_displaysValidatedCountsAndRange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, CallLogDatabase::class.java).build()
        database = db
        val manager = BackupManager(context.contentResolver, db)
        val json = manager.encodeBackup(listOf(entity()), 42L)
        val preview = runBlocking { manager.prepareImport(json).preview }

        composeRule.setContent {
            CallLogGeneratorTheme {
                DataManagementScreen(
                    state = DataManagementUiState(
                        operation = DataOperationState.Success("文件校验完成"),
                        preview = preview,
                        strategy = ImportStrategy.APPEND
                    ),
                    onBack = {},
                    onExport = {},
                    onSelectImport = {},
                    onStrategyChange = {},
                    onConfirmImport = {},
                    onCancelPreview = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("JSON 导入预览").assertIsDisplayed()
        composeRule.onNodeWithText("共 1 条记录").assertIsDisplayed()
        composeRule.onNodeWithText("有效：1").assertIsDisplayed()
        composeRule.onNodeWithText("无效：0").assertIsDisplayed()
    }

    private fun entity() = CallLogEntity(
        name = "张三",
        phoneNumber = "13800138000",
        callType = "INCOMING",
        startTimestamp = 1_786_464_000_000,
        durationSeconds = 30,
        simSlot = "SIM_1",
        location = "河南郑州",
        avatarUri = null,
        isAnswered = true,
        createdAt = 10,
        updatedAt = 10
    )
}
