package com.example.pixelisland

import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.TimerMode
import com.example.pixelisland.system.IslandStateCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class IslandStateCoordinatorTest {

  private fun createCoordinator(): IslandStateCoordinator {
    val scope = TestScope(UnconfinedTestDispatcher())
    return IslandStateCoordinator(scope)
  }

  @Test
  fun `idle state respects showWhenIdle setting`() {
    val coordinator = createCoordinator()
    assertEquals(IslandPresentationState.IDLE, coordinator.state.value.presentationState)

    coordinator.updateSettings(IslandSettings(showWhenIdle = false))
    assertEquals(IslandPresentationState.HIDDEN, coordinator.state.value.presentationState)
  }

  @Test
  fun `prioritizes call over media and activates minimal split for timer plus media`() {
    val coordinator = createCoordinator()

    coordinator.setMedia(
      IslandActivity.MediaActivity(
        packageName = "com.spotify.music",
        appName = "Spotify",
        title = "Track One",
        artist = "Artist",
        album = "Album",
        isPlaying = true,
        positionMs = 15_000L,
        durationMs = 180_000L,
      ),
    )
    assertEquals(IslandPresentationState.COMPACT, coordinator.state.value.presentationState)
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.MediaActivity)

    coordinator.setTimer(
      IslandActivity.TimerActivity(
        label = "Focus",
        mode = TimerMode.COUNTDOWN,
        remainingMs = 120_000L,
        totalMs = 300_000L,
        elapsedMs = 180_000L,
        isRunning = true,
        isCompleted = false,
      ),
    )
    assertEquals(IslandPresentationState.MINIMAL, coordinator.state.value.presentationState)
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.TimerActivity)
    assertTrue(coordinator.state.value.secondaryActivity is IslandActivity.MediaActivity)

    coordinator.setCall(
      IslandActivity.CallActivity(
        callerLabel = "Jane",
        callStateLabel = "In call",
        isIncoming = false,
        isOngoing = true,
        startedAtElapsedMs = 100L,
      ),
    )
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.CallActivity)
  }

  @Test
  fun `blocked packages and revocation clear notification memory immediately`() {
    val coordinator = createCoordinator()
    coordinator.updateSettings(
      IslandSettings(
        enableNotifications = true,
        blockedPackages = setOf("com.noisy.app"),
      ),
    )

    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "1",
        key = "k1",
        packageName = "com.noisy.app",
        appName = "Noisy",
        title = "Spam",
        text = "Ignored",
      ),
    )
    assertNull(coordinator.state.value.primaryActivity)

    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "2",
        key = "k2",
        packageName = "com.allowed.app",
        appName = "Allowed",
        title = "Hello",
        text = "Message",
      ),
    )
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.NotificationActivity)

    coordinator.clearNotificationMemory()
    assertNull(coordinator.state.value.primaryActivity)
  }

  @Test
  fun `calibration mode overrides presentation state to compact`() {
    val coordinator = createCoordinator()
    coordinator.updateSettings(IslandSettings(showWhenIdle = false))
    assertEquals(IslandPresentationState.HIDDEN, coordinator.state.value.presentationState)

    coordinator.setCalibrationMode(true)
    assertEquals(IslandPresentationState.COMPACT, coordinator.state.value.presentationState)
  }
}
