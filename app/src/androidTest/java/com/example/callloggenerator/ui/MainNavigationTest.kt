package com.example.callloggenerator.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.callloggenerator.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun home_isDisplayedAfterLaunch() {
        composeRule.onNodeWithText("系统通话记录").assertIsDisplayed()
        composeRule.onNodeWithText("数据来源：Android System CallLog Provider").assertIsDisplayed()
    }

    @Test
    fun homeToEditor_showsRequiredFields() {
        composeRule.onNodeWithText("单个生成").performClick()
        composeRule.onNodeWithText("单个生成").assertIsDisplayed()
        composeRule.onNodeWithText("手机号码").assertIsDisplayed()
        composeRule.onNodeWithText("开始生成").assertIsDisplayed()
    }

    @Test
    fun home_hasSystemRecordSearch() {
        composeRule.onNodeWithText("搜索号码或联系人名称").assertIsDisplayed()
    }

    @Test
    fun homeToBatchGenerate_displaysParameters() {
        openMoreMenu()
        composeRule.onNodeWithText("批量生成（待单条真机验证）").performClick()
        composeRule.onNodeWithText("批量直写尚未开放").assertIsDisplayed()
    }

    @Test
    fun home_exposesSingleSystemGenerationEntry() {
        composeRule.onNodeWithText("单个生成").assertIsDisplayed()
    }

    private fun openMoreMenu() {
        composeRule.onNodeWithContentDescription("更多").performClick()
    }

}
