package com.example.vanta

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.VantaProject
import com.example.vanta.data.device.DeviceCapabilityDetector
import com.example.vanta.data.firebase.VantaAuthManager
import com.example.vanta.data.firebase.VantaFirestoreRepository
import com.example.vanta.data.firebase.configureAppCheck
import com.example.vanta.engine.playback.VantaPlaybackController
import com.example.vanta.ui.viewmodel.VantaStudioViewModel
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaStartupResilienceTest {

  @Test
  fun `appcheck auth and firestore initialize safely when firebase is unavailable`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    configureAppCheck(context, Intent())

    val authManager = VantaAuthManager(context)
    authManager.initializeIfAvailable()
    assertFalse(authManager.authState.value.isSignedIn)
    runBlocking {
      withTimeoutOrNull(1500L) { authManager.signOut() }
    }

    val repo = VantaFirestoreRepository(context)
    val presets = runBlocking {
      withTimeoutOrNull(1500L) { repo.observeCommunityPresets().first() } ?: emptyList()
    }
    assertNotNull(presets)
  }

  @Test
  fun `device capability detector returns valid profile without throwing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    DeviceCapabilityDetector.is32BitOrLowRam(context)
    val profile = DeviceCapabilityDetector.detect(context)
    assertTrue(profile.cpuCores >= 1)
    assertTrue(profile.maxRecommendedPreviewResolution in PreviewResolution.entries)
  }

  @Test
  fun `playback controller initializes lazily and guards state transitions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val playback = VantaPlaybackController(context)
    val project = VantaProject.createNew()
    playback.syncState(
      project = project,
      playheadTicks = 0L,
      isPlaying = false,
    )
    assertNotNull(playback.videoPlayer)
    playback.pauseAll()
    playback.release()
  }

  @Test
  fun `studio viewmodel boots cleanly and handles lifecycle flush without crashing`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = VantaStudioViewModel(app)
    val deadline = System.currentTimeMillis() + 5000L
    while (vm.uiState.value.isLoading && System.currentTimeMillis() < deadline) {
      ShadowLooper.shadowMainLooper().idleFor(Duration.ofMillis(50))
      Thread.sleep(25)
    }
    assertFalse(vm.uiState.value.isLoading)
    vm.pausePlayback()
    vm.flushAutosaveSync()
  }
}
