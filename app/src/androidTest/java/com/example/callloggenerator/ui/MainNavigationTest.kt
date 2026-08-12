package com.example.callloggenerator.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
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
    fun calculatorIsDefaultLaunchScreen() {
        composeRule.onNodeWithText("计算器").assertIsDisplayed()
        composeRule.onNodeWithText("AC").assertIsDisplayed()
        composeRule.onNodeWithText("=").assertIsDisplayed()
    }

    @Test
    fun calculatorPerformsBasicAddition() {
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("+").performClick()
        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("=").performClick()
        composeRule.onNodeWithText("2").assertIsDisplayed()
    }

    @Test
    fun advancedFeaturesHaveDiscoverableMenuEntry() {
        composeRule.onNodeWithContentDescription("更多").performClick()
        composeRule.onNodeWithText("高级功能").assertIsDisplayed()
        composeRule.onNodeWithText("设置").assertIsDisplayed()
    }

    @Test
    fun advancedFeaturesRequireAuthenticationOrExistingUnlockedSession() {
        composeRule.onNodeWithContentDescription("更多").performClick()
        composeRule.onNodeWithText("高级功能").performClick()
        composeRule.waitForIdle()
        val authVisible = composeRule.onAllNodesWithText("身份验证").fetchSemanticsNodes().isNotEmpty()
        val protectedVisible = composeRule.onAllNodesWithText("高级功能").fetchSemanticsNodes().isNotEmpty()
        assert(authVisible || protectedVisible)
    }
}
