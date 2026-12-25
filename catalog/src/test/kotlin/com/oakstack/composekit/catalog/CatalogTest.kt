package com.oakstack.composekit.catalog

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CatalogTest {
    @get:Rule
    val screen = createAndroidComposeRule<CatalogActivity>()

    @Test
    fun `the chosen theme is still there after a restart of the screen`() {
        screen.onNodeWithContentDescription("Brick").performClick()
        screen.onNodeWithText("Dark").performClick()
        screen.activityRule.scenario.recreate()
        screen.onNodeWithContentDescription("Brick").assertIsSelected()
        screen.onNodeWithText("Dark").assertIsSelected()
    }

    @Test
    fun `the form refuses a name that is taken`() {
        screen.onNode(hasText("Email") and hasSetTextAction()).performTextInput("a@b")
        screen.onNode(hasText("User name") and hasSetTextAction()).performTextInput("Somchai")
        screen.onNodeWithText("Create account").performScrollTo().performClick()
        screen.waitUntil(5_000) { screen.onAllNodes(hasText("This name is taken")).fetchSemanticsNodes().isNotEmpty() }
    }
}
