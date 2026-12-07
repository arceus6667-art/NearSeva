package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `main activity launches NearSevaApp with ActivityResultRegistryOwner and renders guest home`() {
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("service_search_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_customer_home").assertIsDisplayed()
    }
}
