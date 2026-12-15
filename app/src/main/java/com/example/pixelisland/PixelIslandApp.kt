package com.example.pixelisland

import android.app.Application
import com.example.pixelisland.data.InstalledAppsProvider
import com.example.pixelisland.data.SettingsRepository
import com.example.pixelisland.model.IslandSettings
import com.example.pixelisland.system.BatteryMonitor
import com.example.pixelisland.system.CallMonitor
import com.example.pixelisland.system.IslandStateCoordinator
import com.example.pixelisland.system.LockScreenMonitor
import com.example.pixelisland.system.MediaMonitor
import com.example.pixelisland.system.TimerEngine
import com.example.pixelisland.system.TorchMonitor
import com.example.pixelisland.system.VolumeMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PixelIslandApp : Application() {

  val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  lateinit var settingsRepository: SettingsRepository
    private set
  lateinit var installedAppsProvider: InstalledAppsProvider
    private set
  lateinit var coordinator: IslandStateCoordinator
    private set
  lateinit var timerEngine: TimerEngine
    private set
  lateinit var batteryMonitor: BatteryMonitor
    private set
  lateinit var volumeMonitor: VolumeMonitor
    private set
  lateinit var mediaMonitor: MediaMonitor
    private set
  lateinit var callMonitor: CallMonitor
    private set
  lateinit var lockScreenMonitor: LockScreenMonitor
    private set
  lateinit var torchMonitor: TorchMonitor
    private set

  lateinit var settingsState: StateFlow<IslandSettings>
    private set

  override fun onCreate() {
    super.onCreate()
    settingsRepository = SettingsRepository(this)
    installedAppsProvider = InstalledAppsProvider(this)
    coordinator = IslandStateCoordinator(appScope)
    timerEngine = TimerEngine(this, coordinator, settingsRepository = settingsRepository, scope = appScope)
    batteryMonitor = BatteryMonitor(this, coordinator)
    volumeMonitor = VolumeMonitor(this, coordinator, appScope)
    mediaMonitor = MediaMonitor(this, coordinator, appScope)
    callMonitor = CallMonitor(this, coordinator)
    lockScreenMonitor = LockScreenMonitor(this, coordinator)
    torchMonitor = TorchMonitor(this, coordinator)

    timerEngine.restorePersistedTimers()

    settingsState = settingsRepository.settingsFlow.stateIn(
      scope = appScope,
      started = SharingStarted.Eagerly,
      initialValue = IslandSettings(),
    )

    appScope.launch {
      settingsState.collect { settings ->
        coordinator.updateSettings(settings)
        batteryMonitor.setFullChargeAlertEnabled(settings.fullChargeAlertEnabled)
        timerEngine.setHapticEnabled(settings.hapticFeedbackEnabled)
      }
    }
  }
}
