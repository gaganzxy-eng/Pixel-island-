package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.pixelisland.PixelIslandApp
import com.example.pixelisland.system.CutoutHelper
import com.example.pixelisland.system.PermissionHelper
import com.example.pixelisland.ui.AppDestination
import com.example.pixelisland.ui.PixelIslandViewModel
import com.example.pixelisland.ui.components.IslandCallbacks
import com.example.pixelisland.ui.screens.CustomizeScreen
import com.example.pixelisland.ui.screens.ModulesScreen
import com.example.pixelisland.ui.screens.OnboardingScreen
import com.example.pixelisland.ui.screens.PrivacyPermissionsScreen
import com.example.pixelisland.ui.screens.StudioScreen
import com.example.ui.theme.PixelIslandTheme

class MainActivity : ComponentActivity() {

  private val viewModel: PixelIslandViewModel by viewModels()

  private val postNotifLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    viewModel.refreshPermissions()
  }

  private val phoneStateLauncher = registerForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) {
    viewModel.refreshPermissions()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val app = application as PixelIslandApp
    app.coordinator.updateCutoutMetrics(CutoutHelper.readCutoutMetrics(this))

    setContent {
      val settings by viewModel.settingsState.collectAsStateWithLifecycle()
      val coordinatorState by viewModel.coordinatorState.collectAsStateWithLifecycle()
      val permissionStatus by viewModel.permissionStatus.collectAsStateWithLifecycle()
      val apps by viewModel.filteredApps.collectAsStateWithLifecycle()
      val searchQuery by viewModel.appSearchQuery.collectAsStateWithLifecycle()
      val bannerMessage by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
      val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()

      val lifecycleOwner = LocalLifecycleOwner.current
      DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
          if (event == Lifecycle.Event.ON_RESUME) {
            viewModel.refreshPermissions()
            viewModel.loadInstalledApps()
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      val snackbarHostState = remember { SnackbarHostState() }
      LaunchedEffect(bannerMessage) {
        if (bannerMessage != null) {
          snackbarHostState.showSnackbar(bannerMessage!!)
          viewModel.clearBannerMessage()
        }
      }

      PixelIslandTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset,
      ) {
        val context = LocalContext.current
        val requestPostNotifs: () -> Unit = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        }
        val requestPhoneState: () -> Unit = {
          phoneStateLauncher.launch(Manifest.permission.READ_PHONE_STATE)
        }
        val openOverlaySettings: () -> Unit = {
          runCatching { context.startActivity(PermissionHelper.overlaySettingsIntent(context)) }
        }
        val openNotifListenerSettings: () -> Unit = {
          runCatching { context.startActivity(PermissionHelper.notificationListenerSettingsIntent()) }
        }
        val openBatterySettings: () -> Unit = {
          runCatching {
            context.startActivity(PermissionHelper.batteryOptimizationSettingsIntent(context))
          }.onFailure {
            runCatching { context.startActivity(PermissionHelper.batteryOptimizationListIntent()) }
          }
        }

        if (!settings.onboardingCompleted) {
          Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
          ) { innerPadding ->
            OnboardingScreen(
              permissionStatus = permissionStatus,
              onRequestOverlay = openOverlaySettings,
              onRequestNotificationListener = openNotifListenerSettings,
              onRequestPostNotifications = requestPostNotifs,
              onComplete = { viewModel.completeOnboarding() },
              modifier = Modifier.padding(innerPadding),
            )
          }
        } else {
          PixelIslandMainShell(
            viewModel = viewModel,
            settings = settings,
            coordinatorState = coordinatorState,
            permissionStatus = permissionStatus,
            apps = apps,
            searchQuery = searchQuery,
            isTorchOn = isTorchOn,
            snackbarHostState = snackbarHostState,
            onOpenOverlaySettings = openOverlaySettings,
            onOpenNotifListenerSettings = openNotifListenerSettings,
            onRequestPostNotifs = requestPostNotifs,
            onRequestPhoneState = requestPhoneState,
            onOpenBatterySettings = openBatterySettings,
          )
        }
      }
    }
  }
}

private data class NavTabItem(
  val destination: AppDestination,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@Composable
private fun PixelIslandMainShell(
  viewModel: PixelIslandViewModel,
  settings: com.example.pixelisland.model.IslandSettings,
  coordinatorState: com.example.pixelisland.model.IslandCoordinatorState,
  permissionStatus: com.example.pixelisland.model.PermissionStatus,
  apps: List<com.example.pixelisland.model.InstalledAppInfo>,
  searchQuery: String,
  isTorchOn: Boolean,
  snackbarHostState: SnackbarHostState,
  onOpenOverlaySettings: () -> Unit,
  onOpenNotifListenerSettings: () -> Unit,
  onRequestPostNotifs: () -> Unit,
  onRequestPhoneState: () -> Unit,
  onOpenBatterySettings: () -> Unit,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: AppDestination.STUDIO.route

  val navItems = remember {
    listOf(
      NavTabItem(AppDestination.STUDIO, R.string.nav_studio, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
      NavTabItem(AppDestination.CUSTOMIZE, R.string.nav_customize, Icons.Rounded.Tune, Icons.Outlined.Tune),
      NavTabItem(AppDestination.MODULES, R.string.nav_modules, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
      NavTabItem(AppDestination.PRIVACY, R.string.nav_privacy, Icons.Rounded.Shield, Icons.Outlined.Shield),
    )
  }

  val previewCallbacks = remember(viewModel) {
    IslandCallbacks(
      onTapPill = { viewModel.toggleIslandExpanded() },
      onLongPressPill = { viewModel.toggleCalibrationMode() },
      onSwipeDismiss = { viewModel.dismissCurrentIsland() },
      onSwipeNextActivity = { viewModel.switchToNextActivity() },
      onSwipePreviousActivity = { viewModel.switchToPreviousActivity() },
      onPromoteSecondaryActivity = { viewModel.promoteSecondaryActivity() },
      onCollapse = { viewModel.collapseIsland() },
      onDragCalibration = { dx, dy ->
        viewModel.updateSettings { cur ->
          cur.copy(
            offsetXdp = (cur.offsetXdp + dx).coerceIn(
              com.example.pixelisland.model.IslandSettings.MIN_OFFSET_X_DP,
              com.example.pixelisland.model.IslandSettings.MAX_OFFSET_X_DP,
            ),
            offsetYdp = (cur.offsetYdp + dy).coerceIn(
              com.example.pixelisland.model.IslandSettings.MIN_OFFSET_Y_DP,
              com.example.pixelisland.model.IslandSettings.MAX_OFFSET_Y_DP,
            ),
          )
        }
      },
      onMediaPlayPause = { viewModel.onMediaPlayPause() },
      onMediaNext = { viewModel.onMediaNext() },
      onMediaPrevious = { viewModel.onMediaPrevious() },
      onMediaSeek = { viewModel.onMediaSeek(it) },
      onOpenMediaApp = { viewModel.onOpenMediaApp() },
      onOpenNotification = { viewModel.onOpenNotification(it) },
      onDismissNotification = { viewModel.onDismissNotification(it) },
      onOpenCallScreen = { viewModel.onOpenCallScreen() },
      onVolumeChange = { s, l -> viewModel.onVolumeChange(s, l) },
      onToggleMute = { viewModel.onToggleMute(it) },
      onTimerPlayPause = { viewModel.toggleTimerPlayPause() },
      onTimerAddMinute = { viewModel.addTimerMinute() },
      onTimerLap = { viewModel.lapTimer() },
      onTimerReset = { viewModel.resetTimer() },
      onCycleTimer = { viewModel.cycleTimer(it) },
      onToggleTorch = { viewModel.triggerTorchToggle() },
      onTurnOffTorch = { viewModel.turnOffTorch() },
      onCycleRinger = { viewModel.cycleRingerMode() },
      onStartQuickTimer = { viewModel.startCountdown(it) },
      onStartStopwatch = { viewModel.startStopwatch() },
      onTriggerVolume = { viewModel.triggerVolumePreview() },
      onOpenApp = { viewModel.collapseIsland() },
    )
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar {
            navItems.forEach { item ->
              val selected = currentRoute == item.destination.route
              val label = stringResource(item.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.destination.route) {
                    popUpTo(AppDestination.STUDIO.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_tab_${item.destination.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail {
            navItems.forEach { item ->
              val selected = currentRoute == item.destination.route
              val label = stringResource(item.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = {
                  navController.navigate(item.destination.route) {
                    popUpTo(AppDestination.STUDIO.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                  }
                },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_rail_${item.destination.route}"),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = AppDestination.STUDIO.route,
          modifier = Modifier.fillMaxSize(),
        ) {
          composable(AppDestination.STUDIO.route) {
            StudioScreen(
              settings = settings,
              coordinatorState = coordinatorState,
              permissionStatus = permissionStatus,
              callbacks = previewCallbacks,
              isTorchOn = isTorchOn,
              ringerModeLabel = viewModel.currentRingerLabel(),
              onToggleOverlay = { viewModel.setOverlayEnabled(it) },
              onRequestOverlayPermission = onOpenOverlaySettings,
              onTestIsland = { viewModel.triggerTestIsland() },
              onToggleCalibration = { viewModel.toggleCalibrationMode() },
              onUpdateSettings = { viewModel.updateSettings(it) },
              onTriggerCharging = { viewModel.triggerChargingPreview() },
              onTriggerVolume = { viewModel.triggerVolumePreview() },
              onTriggerNotification = { viewModel.triggerNotificationPreview() },
              onTriggerCall = { viewModel.triggerCallPreview() },
              onTriggerTorch = { viewModel.triggerTorchToggle() },
              onStartCountdown = { viewModel.startCountdown(it) },
              onStartStopwatch = { viewModel.startStopwatch() },
            )
          }

          composable(AppDestination.CUSTOMIZE.route) {
            CustomizeScreen(
              settings = settings,
              coordinatorState = coordinatorState,
              callbacks = previewCallbacks,
              onUpdateSettings = { viewModel.updateSettings(it) },
            )
          }

          composable(AppDestination.MODULES.route) {
            ModulesScreen(
              settings = settings,
              apps = apps,
              searchQuery = searchQuery,
              onSearchQueryChange = { viewModel.updateAppSearchQuery(it) },
              onUpdateSettings = { viewModel.updateSettings(it) },
              onToggleBlockedPackage = { viewModel.toggleBlockedPackage(it) },
              onMovePriorityUp = { viewModel.movePriorityCategoryUp(it) },
            )
          }

          composable(AppDestination.PRIVACY.route) {
            PrivacyPermissionsScreen(
              permissionStatus = permissionStatus,
              onOpenOverlaySettings = onOpenOverlaySettings,
              onOpenNotificationListenerSettings = onOpenNotifListenerSettings,
              onRequestPostNotifications = onRequestPostNotifs,
              onRequestPhoneState = onRequestPhoneState,
              onOpenBatteryOptimization = onOpenBatterySettings,
              onResetSettings = { viewModel.resetAllSettings() },
            )
          }
        }
      }
    }
  }
}
