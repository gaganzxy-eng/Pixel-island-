package com.example.pixelisland

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandCoordinatorState
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.PermissionStatus
import com.example.pixelisland.model.TimerMode
import com.example.pixelisland.ui.components.DynamicIslandPill
import com.example.pixelisland.ui.components.IslandCallbacks
import com.example.pixelisland.ui.screens.OnboardingScreen
import com.example.pixelisland.ui.screens.PrivacyPermissionsScreen
import com.example.ui.theme.PixelIslandTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PixelIslandUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `dynamic island pill expands notification card on tap and handles dismiss`() {
    var presentation by mutableStateOf(IslandPresentationState.COMPACT)
    var dismissed = false

    val notification = IslandActivity.NotificationActivity(
      id = "n1",
      key = "key1",
      packageName = "com.chat.app",
      appName = "Messages",
      title = "Sam",
      text = "On my way to Pixel Studio!",
      canDismiss = true,
    )

    composeTestRule.setContent {
      PixelIslandTheme {
        DynamicIslandPill(
          coordinatorState = IslandCoordinatorState(
            primaryActivity = notification,
            presentationState = presentation,
          ),
          settings = IslandSettings(),
          callbacks = IslandCallbacks(
            onTapPill = {
              presentation = if (presentation == IslandPresentationState.EXPANDED) {
                IslandPresentationState.COMPACT
              } else {
                IslandPresentationState.EXPANDED
              }
            },
            onDismissNotification = { dismissed = true },
          ),
          showSimulatedCameraDot = true,
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dynamic_island_pill").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithText("On my way to Pixel Studio!").assertIsDisplayed()
    composeTestRule.onNodeWithTag("island_notif_dismiss").assertIsDisplayed().performClick()
    assertTrue(dismissed)
  }

  @Test
  fun `expanded timer card renders controls and invokes play pause`() {
    var toggled = false
    val timer = IslandActivity.TimerActivity(
      label = "Focus 5m",
      mode = TimerMode.COUNTDOWN,
      remainingMs = 240_000L,
      totalMs = 300_000L,
      elapsedMs = 60_000L,
      isRunning = true,
      isCompleted = false,
    )

    composeTestRule.setContent {
      PixelIslandTheme {
        DynamicIslandPill(
          coordinatorState = IslandCoordinatorState(
            primaryActivity = timer,
            presentationState = IslandPresentationState.EXPANDED,
          ),
          settings = IslandSettings(),
          callbacks = IslandCallbacks(
            onTimerPlayPause = { toggled = true },
          ),
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("04:00").assertIsDisplayed()
    composeTestRule.onNodeWithTag("island_timer_play_pause").performClick()
    assertTrue(toggled)
  }

  @Test
  fun `onboarding screen progresses through permission explanation and skip`() {
    var completed = false

    composeTestRule.setContent {
      PixelIslandTheme {
        OnboardingScreen(
          permissionStatus = PermissionStatus(canDrawOverlays = true),
          onRequestOverlay = {},
          onRequestNotificationListener = {},
          onRequestPostNotifications = {},
          onComplete = { completed = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pixel Island").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_next_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Permission Transparency").assertIsDisplayed()
    composeTestRule.onNodeWithTag("onboarding_skip_button").performClick()
    assertTrue(completed)
  }

  @Test
  fun `privacy screen displays privacy policy dialog without network permission`() {
    composeTestRule.setContent {
      PixelIslandTheme {
        PrivacyPermissionsScreen(
          permissionStatus = PermissionStatus(),
          onOpenOverlaySettings = {},
          onOpenNotificationListenerSettings = {},
          onRequestPostNotifications = {},
          onRequestPhoneState = {},
          onOpenBatteryOptimization = {},
          onResetSettings = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("view_privacy_policy_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("1. Offline & Zero Network Access").assertIsDisplayed()
  }
}
