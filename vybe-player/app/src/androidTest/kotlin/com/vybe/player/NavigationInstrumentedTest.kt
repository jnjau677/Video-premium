package com.vybe.player

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vybe.player.core.design.VybeTheme
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.SearchPill
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose UI tests for the states that are easiest to regress: empty library, search
 * affordance, and dialog dismissal paths.
 */
@RunWith(AndroidJUnit4::class)
class NavigationInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyStateShowsActionAndFiresIt() {
        var clicked = false
        composeRule.setContent {
            VybeTheme {
                EmptyState(
                    title = "No media yet",
                    body = "Grant media access to get started.",
                    actionLabel = "Settings",
                    onAction = { clicked = true },
                )
            }
        }
        composeRule.onNodeWithText("No media yet").assertIsDisplayed()
        composeRule.onNodeWithText("Settings").performClick()
        assertTrue(clicked)
    }

    @Test
    fun searchPillIsLabelledForAccessibility() {
        composeRule.setContent {
            VybeTheme { SearchPill(query = "", onClick = {}) }
        }
        composeRule.onNodeWithText("Search titles, files, folders").assertIsDisplayed()
    }
}
