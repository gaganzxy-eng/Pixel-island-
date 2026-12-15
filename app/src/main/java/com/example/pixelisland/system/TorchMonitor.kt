package com.example.pixelisland.system

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TorchMonitor(
  context: Context,
  private val coordinator: IslandStateCoordinator,
) {

  private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
  private var registered = false

  private val _isTorchOn = MutableStateFlow(false)
  val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

  private val torchCallback = object : CameraManager.TorchCallback() {
    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
      val backId = findFlashCameraId()
      if (backId == null || cameraId == backId) {
        _isTorchOn.value = enabled
        coordinator.setTorch(enabled)
      }
    }

    override fun onTorchModeUnavailable(cameraId: String) {
      val backId = findFlashCameraId()
      if (backId == null || cameraId == backId) {
        _isTorchOn.value = false
        coordinator.setTorch(false)
      }
    }
  }

  fun start() {
    if (registered) return
    val cm = cameraManager ?: return
    runCatching {
      cm.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
      registered = true
    }
  }

  fun stop() {
    if (!registered) return
    runCatching {
      cameraManager?.unregisterTorchCallback(torchCallback)
    }
    registered = false
  }

  fun isTorchAvailable(): Boolean = findFlashCameraId() != null

  fun toggleTorch(): Boolean {
    val cm = cameraManager ?: return false
    val cameraId = findFlashCameraId() ?: return false
    val target = !_isTorchOn.value
    val success = runCatching {
      cm.setTorchMode(cameraId, target)
      true
    }.getOrDefault(false)
    if (success) {
      _isTorchOn.value = target
      coordinator.setTorch(target)
    }
    return success
  }

  fun turnOff() {
    val cm = cameraManager ?: return
    val cameraId = findFlashCameraId() ?: return
    runCatching {
      cm.setTorchMode(cameraId, false)
    }
    _isTorchOn.value = false
    coordinator.setTorch(false)
  }

  private fun findFlashCameraId(): String? {
    val cm = cameraManager ?: return null
    return runCatching {
      cm.cameraIdList.firstOrNull { id ->
        val chars = cm.getCameraCharacteristics(id)
        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        val facing = chars.get(CameraCharacteristics.LENS_FACING)
        hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
      } ?: cm.cameraIdList.firstOrNull { id ->
        cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
      }
    }.getOrNull()
  }
}
