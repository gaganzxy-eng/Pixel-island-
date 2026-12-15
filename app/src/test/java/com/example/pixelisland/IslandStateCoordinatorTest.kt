package com.example.pixelisland

import com.example.pixelisland.data.SettingsRepository
import com.example.pixelisland.model.ActivityCategory
import com.example.pixelisland.model.IslandActivity
import com.example.pixelisland.model.IslandPresentationState
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.model.PersistedTimerSnapshot
import com.example.pixelisland.model.TimerMode
import com.example.pixelisland.system.IslandStateCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
  fun `idle state respects showWhenIdle and expands Quick Hub even when no activity is running`() {
    val coordinator = createCoordinator()
    assertEquals(IslandPresentationState.IDLE, coordinator.state.value.presentationState)

    coordinator.toggleExpanded()
    assertEquals(IslandPresentationState.EXPANDED, coordinator.state.value.presentationState)
    assertNull(coordinator.state.value.primaryActivity)

    coordinator.setExpanded(false)
    coordinator.updateSettings(IslandSettings(showWhenIdle = false))
    assertEquals(IslandPresentationState.HIDDEN, coordinator.state.value.presentationState)
  }

  @Test
  fun `supports four simultaneous activities, gesture switching, and secondary promotion without losing state`() {
    val coordinator = createCoordinator()

    val media = IslandActivity.MediaActivity(
      packageName = "com.spotify.music",
      appName = "Spotify",
      title = "Track One",
      artist = "Artist",
      album = "Album",
      isPlaying = true,
      positionMs = 15_000L,
      durationMs = 180_000L,
      audioOutputLabel = "Bluetooth",
    )
    val timer = IslandActivity.TimerActivity(
      id = "timer_1",
      label = "Focus",
      mode = TimerMode.COUNTDOWN,
      remainingMs = 120_000L,
      totalMs = 300_000L,
      elapsedMs = 180_000L,
      isRunning = true,
      isCompleted = false,
    )
    val charging = IslandActivity.ChargingActivity(
      percentage = 82,
      isCharging = true,
      isFull = false,
      sourceLabel = "Fast Charge",
      wattsEstimate = 25f,
    )
    val notif = IslandActivity.NotificationActivity(
      id = "notif_k1",
      key = "k1",
      packageName = "com.whatsapp",
      appName = "WhatsApp",
      title = "Alex",
      text = "Ready?",
    )

    coordinator.setMedia(media)
    coordinator.upsertTimer(timer)
    coordinator.showCharging(charging)
    coordinator.showNotification(notif)

    // Notification/Charging transient alerts promote briefly while Timer and Media coexist cleanly
    val active = coordinator.state.value.activeActivities
    assertEquals(4, active.size)
    assertEquals(IslandPresentationState.MINIMAL, coordinator.state.value.presentationState)

    // Switch through active activities
    val firstId = coordinator.state.value.primaryActivity?.id
    coordinator.switchToNextActivity()
    val secondId = coordinator.state.value.primaryActivity?.id
    assertTrue(firstId != secondId)

    // Promote secondary badge to primary
    val expectedPromoted = coordinator.state.value.secondaryActivity?.id
    coordinator.promoteSecondaryToPrimary()
    assertEquals(expectedPromoted, coordinator.state.value.primaryActivity?.id)

    // Switch backwards returns cleanly
    coordinator.switchToPreviousActivity()
    assertEquals(4, coordinator.state.value.activeActivities.size)

    // Dismissing transient notification restores priority order without harming media/timer
    coordinator.dismissNotificationByKey("k1")
    assertTrue(coordinator.state.value.activeActivities.any { it is IslandActivity.MediaActivity })
    assertTrue(coordinator.state.value.activeActivities.any { it is IslandActivity.TimerActivity })
  }

  @Test
  fun `supports multiple simultaneous timers and configurable priority order`() {
    val coordinator = createCoordinator()
    coordinator.upsertTimer(
      IslandActivity.TimerActivity(
        id = "timer_1",
        label = "Tea",
        mode = TimerMode.COUNTDOWN,
        remainingMs = 180_000L,
        totalMs = 180_000L,
        elapsedMs = 0L,
        isRunning = true,
        isCompleted = false,
      ),
    )
    coordinator.upsertTimer(
      IslandActivity.TimerActivity(
        id = "timer_2",
        label = "Workout",
        mode = TimerMode.COUNTDOWN,
        remainingMs = 600_000L,
        totalMs = 600_000L,
        elapsedMs = 0L,
        isRunning = true,
        isCompleted = false,
      ),
    )
    coordinator.setMedia(
      IslandActivity.MediaActivity(
        packageName = "com.google.android.apps.youtube.music",
        appName = "YouTube Music",
        title = "Focus Mix",
        artist = "YT",
        album = "",
        isPlaying = true,
        positionMs = 10_000L,
        durationMs = 200_000L,
      ),
    )

    assertEquals(2, coordinator.state.value.activeTimers.size)
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.TimerActivity)

    // Customize priority: place MEDIA above TIMER
    val customOrder = listOf(
      ActivityCategory.CALL,
      ActivityCategory.MEDIA,
      ActivityCategory.TIMER,
      ActivityCategory.NOTIFICATION,
      ActivityCategory.CHARGING,
      ActivityCategory.VOLUME,
      ActivityCategory.TORCH,
    )
    coordinator.updateSettings(IslandSettings(activityPriorityOrder = customOrder))
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.MediaActivity)
  }

  @Test
  fun `blocked packages, duplicate group notifications, and queue advancement work properly`() {
    val coordinator = createCoordinator()
    coordinator.updateSettings(
      IslandSettings(
        enableNotifications = true,
        blockedPackages = setOf("com.noisy.app"),
      ),
    )

    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_1",
        key = "k1",
        packageName = "com.noisy.app",
        appName = "Noisy",
        title = "Spam",
        text = "Ignored",
      ),
    )
    assertNull(coordinator.state.value.primaryActivity)

    // Same app + groupKey + title replaces cleanly without inflating queue
    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_wa_1",
        key = "wa_1",
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        title = "Sam",
        text = "First",
        groupKey = "grp_sam",
      ),
    )
    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_wa_2",
        key = "wa_2",
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        title = "Sam",
        text = "Updated message",
        groupKey = "grp_sam",
      ),
    )
    assertEquals(1, coordinator.state.value.notificationQueueSize)

    // Different sender queues alongside
    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_ig_1",
        key = "ig_1",
        packageName = "com.instagram.android",
        appName = "Instagram",
        title = "Mia",
        text = "Sent a reel",
        groupKey = "grp_mia",
      ),
    )
    assertEquals(2, coordinator.state.value.notificationQueueSize)

    coordinator.dismissNotificationByKey("ig_1")
    assertEquals(1, coordinator.state.value.notificationQueueSize)

    coordinator.clearNotificationMemory()
    assertEquals(0, coordinator.state.value.notificationQueueSize)
    assertNull(coordinator.state.value.primaryActivity)
  }

  @Test
  fun `torch activity, calibration mode, and persisted timer snapshot roundtrip`() {
    val coordinator = createCoordinator()
    coordinator.setTorch(true)
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.TorchActivity)

    coordinator.setTorch(false)
    assertNull(coordinator.state.value.primaryActivity)

    coordinator.updateSettings(IslandSettings(showWhenIdle = false))
    assertEquals(IslandPresentationState.HIDDEN, coordinator.state.value.presentationState)

    coordinator.setCalibrationMode(true)
    assertEquals(IslandPresentationState.COMPACT, coordinator.state.value.presentationState)

    val snapshot = PersistedTimerSnapshot(
      id = "timer_7",
      label = "Coffee | Roast",
      mode = TimerMode.COUNTDOWN,
      remainingMs = 45_000L,
      totalMs = 120_000L,
      elapsedMs = 75_000L,
      isRunning = true,
      isCompleted = false,
      savedWallClockMs = 1_700_000_000_000L,
      lapsMs = listOf(12_000L, 25_000L),
    )
    val serialized = SettingsRepository.serializeTimerSnapshots(listOf(snapshot))
    val restored = SettingsRepository.deserializeTimerSnapshots(serialized)
    assertEquals(1, restored.size)
    assertEquals("timer_7", restored[0].id)
    assertFalse(restored[0].isCompleted)
    assertEquals(listOf(12_000L, 25_000L), restored[0].lapsMs)
    assertEquals(45_000L, restored[0].remainingMs)
  }

  @Test
  fun `volume and torch activities surface ahead of simultaneous media, timer, and notifications`() {
    val coordinator = createCoordinator()
    coordinator.setMedia(
      IslandActivity.MediaActivity(
        packageName = "com.spotify.music",
        appName = "Spotify",
        title = "Track",
        artist = "Artist",
        album = "Album",
        isPlaying = true,
        positionMs = 10_000L,
        durationMs = 180_000L,
      ),
    )
    coordinator.upsertTimer(
      IslandActivity.TimerActivity(
        id = "timer_focus",
        label = "Focus",
        mode = TimerMode.COUNTDOWN,
        remainingMs = 120_000L,
        totalMs = 300_000L,
        elapsedMs = 180_000L,
        isRunning = true,
        isCompleted = false,
      ),
    )
    coordinator.showNotification(
      IslandActivity.NotificationActivity(
        id = "notif_msg",
        key = "msg_1",
        packageName = "com.whatsapp",
        appName = "WhatsApp",
        title = "Sam",
        text = "Hey",
        isImportant = true,
      ),
    )

    coordinator.setTorch(true)
    assertTrue(
      coordinator.state.value.activeActivities.any { it is IslandActivity.TorchActivity },
    )
    coordinator.showVolume(
      IslandActivity.VolumeActivity(
        streamType = 3,
        streamLabel = "Media Volume",
        currentLevel = 8,
        maxLevel = 15,
        isMuted = false,
      ),
    )
    assertTrue(coordinator.state.value.primaryActivity is IslandActivity.VolumeActivity)

    coordinator.dismissNotificationByKey("msg_1")
    coordinator.setMedia(
      IslandActivity.MediaActivity(
        packageName = "com.spotify.music",
        appName = "Spotify",
        title = "Track",
        artist = "Artist",
        album = "Album",
        isPlaying = true,
        positionMs = 11_000L,
        durationMs = 180_000L,
      ),
    )
    assertTrue(coordinator.state.value.activeActivities.any { it is IslandActivity.TorchActivity })
  }
}
