package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name and package id match Pixel Island specification`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Pixel Island", context.getString(R.string.app_name))
    assertEquals("com.pixelisland.app", context.packageName)
  }

  @Test
  fun `manifest respects privacy boundaries without invasive permissions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo = context.packageManager.getPackageInfo(
      context.packageName,
      PackageManager.GET_PERMISSIONS,
    )
    val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()

    assertTrue(requested.contains(Manifest.permission.SYSTEM_ALERT_WINDOW))
    assertFalse(requested.contains(Manifest.permission.INTERNET))
    assertFalse(requested.contains(Manifest.permission.READ_CONTACTS))
    assertFalse(requested.contains(Manifest.permission.RECORD_AUDIO))
    assertFalse(requested.contains(Manifest.permission.ACCESS_FINE_LOCATION))
    assertFalse(requested.contains(Manifest.permission.ACCESS_COARSE_LOCATION))
    assertFalse(requested.contains(Manifest.permission.BIND_ACCESSIBILITY_SERVICE))
    assertFalse(requested.contains(Manifest.permission.ANSWER_PHONE_CALLS))
    assertFalse(requested.contains(Manifest.permission.QUERY_ALL_PACKAGES))
  }
}
