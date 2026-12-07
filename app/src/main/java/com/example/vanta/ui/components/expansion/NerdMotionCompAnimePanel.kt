package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.vanta.core.model.TrackMatteMode
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Nerd Motion Visual Composition (11..20) & Anime Studio Extended (21..30) Panel.
 */
@Composable
fun NerdMotionCompAnimePanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val suite = proCtrl.suite
  val clip = state.primarySelectedClip

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (clip == null) {
      ProSectionCard(
        title = "Select a Timeline Clip",
        subtitle = "Visual Composition (11-20) and Anime Studio Extended (21-30) apply non-destructively per clip.",
      ) {
        Text("Tap a video clip on the timeline to edit lighting, mattes, and anime passes.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
      }
      return@Column
    }

    val vc = clip.visualComp
    val ax = clip.animeExt

    // Features 11..15: Optical Lighting & Reflections
    ProSectionCard(
      title = "11-15. Optical Lighting, SSR & Flares",
      subtitle = "Screen-Space Reflections, Volumetric Fog, God Rays, Anamorphic & Lens Flares",
    ) {
      ProToggleRow("11. Screen Space Reflections (SSR)", vc.ssrEnabled, tag = "nm_ssr_toggle") { on ->
        suite.updateVisualComp { it.copy(ssrEnabled = on) }
      }
      if (vc.ssrEnabled) {
        ProSliderRow("SSR Sweep Intensity", vc.ssrIntensity, 0.1f..1f, "${(vc.ssrIntensity * 100).toInt()}%") { v ->
          suite.updateVisualComp { it.copy(ssrIntensity = v) }
        }
      }
      ProToggleRow("12. Volumetric Depth Fog", vc.volumetricFogEnabled) { on ->
        suite.updateVisualComp { it.copy(volumetricFogEnabled = on) }
      }
      if (vc.volumetricFogEnabled) {
        ProSliderRow("Fog Density", vc.fogDensity, 0.05f..0.95f, "${(vc.fogDensity * 100).toInt()}%") { v ->
          suite.updateVisualComp { it.copy(fogDensity = v) }
        }
      }
      ProToggleRow("13. Light Rays / God Rays", vc.godRaysEnabled, tag = "nm_godrays_toggle") { on ->
        suite.updateVisualComp { it.copy(godRaysEnabled = on) }
      }
      if (vc.godRaysEnabled) {
        ProSliderRow("God Ray Intensity", vc.godRayIntensity, 0.1f..1f, "${(vc.godRayIntensity * 100).toInt()}%") { v ->
          suite.updateVisualComp { it.copy(godRayIntensity = v) }
        }
      }
      ProToggleRow("14. Anamorphic Horizontal Flares", vc.anamorphicFlareEnabled) { on ->
        suite.updateVisualComp { it.copy(anamorphicFlareEnabled = on) }
      }
      ProToggleRow("15. Polygonal Lens Flares", vc.lensFlareEnabled) { on ->
        suite.updateVisualComp { it.copy(lensFlareEnabled = on) }
      }
    }

    // Features 16..20: Gate Weave, Chromatic, Shadow, Reflection Map, Track Matte
    ProSectionCard(
      title = "16-20. Gate Weave, Shadows & Track Matte",
      subtitle = "24fps organic film weave, chromatic rim light, shadow plane & alpha/luma mattes",
    ) {
      ProToggleRow("16. 24fps Film Gate Weave", vc.filmGateWeaveEnabled) { on ->
        suite.updateVisualComp { it.copy(filmGateWeaveEnabled = on) }
      }
      if (vc.filmGateWeaveEnabled) {
        ProSliderRow("Weave Amplitude", vc.gateWeaveAmplitudePx, 0.5f..8f, "${"%.1f".format(vc.gateWeaveAmplitudePx)} px") { v ->
          suite.updateVisualComp { it.copy(gateWeaveAmplitudePx = v) }
        }
      }
      ProToggleRow("17. Chromatic Rim Lighting", vc.chromaticLightingEnabled) { on ->
        suite.updateVisualComp { it.copy(chromaticLightingEnabled = on) }
      }
      ProToggleRow("18. Dynamic Shadow Casting", vc.shadowCastingEnabled) { on ->
        suite.updateVisualComp { it.copy(shadowCastingEnabled = on) }
      }
      ProToggleRow("19. Metallic Reflection Map", vc.reflectionMapEnabled) { on ->
        suite.updateVisualComp { it.copy(reflectionMapEnabled = on) }
      }
      Text("20. Track / Alpha Matte Mode", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      ProChoiceStrip(TrackMatteMode.entries, vc.trackMatteMode, { it.label }) { mode ->
        suite.updateVisualComp { it.copy(trackMatteMode = mode) }
      }
    }

    // Features 21..30: Anime Studio Extended
    ProSectionCard(
      title = "21-30. Anime & Manga Studio Pro",
      subtitle = "Character outlines, cel-shading, spotlight, eye/hair highlights & manga panels",
      trailing = {
        ProActionChip(
          label = if (ax.realtimeStyliserEnabled) "Styliser: ON" else "30. Master Styliser",
          active = ax.realtimeStyliserEnabled,
          onClick = { suite.toggleMasterAnimeStyliser(!ax.realtimeStyliserEnabled) },
          tag = "nm_anime_master_btn",
        )
      },
    ) {
      ProToggleRow("21. Character Outline Contour", ax.characterOutlineEnabled) { on ->
        suite.updateAnimeExt { it.copy(characterOutlineEnabled = on) }
      }
      ProToggleRow("22. Cel-Shading Tone Bands", ax.celShadingEnabled) { on ->
        suite.updateAnimeExt { it.copy(celShadingEnabled = on) }
      }
      if (ax.celShadingEnabled) {
        ProSliderRow("Cel Posterize Bands", ax.celBands.toFloat(), 2f..8f, "${ax.celBands} bands") { v ->
          suite.updateAnimeExt { it.copy(celBands = v.toInt()) }
        }
      }
      ProToggleRow("23. Character Spotlight Vignette", ax.spotlightEnabled) { on ->
        suite.updateAnimeExt { it.copy(spotlightEnabled = on) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "24. Eye Sparkle",
          active = ax.eyeHighlightEnabled,
          onClick = { suite.updateAnimeExt { it.copy(eyeHighlightEnabled = !it.eyeHighlightEnabled) } },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "25. Hair Sheen",
          active = ax.hairHighlightEnabled,
          onClick = { suite.updateAnimeExt { it.copy(hairHighlightEnabled = !it.hairHighlightEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "26. Silhouette",
          active = ax.silhouetteModeEnabled,
          onClick = { suite.updateAnimeExt { it.copy(silhouetteModeEnabled = !it.silhouetteModeEnabled) } },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "27. Manga Panels",
          active = ax.mangaPanelModeEnabled,
          onClick = { suite.updateAnimeExt { it.copy(mangaPanelModeEnabled = !it.mangaPanelModeEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      ProToggleRow("28. Anime Sakuga Speed Blur", ax.animeSpeedBlurEnabled) { on ->
        suite.updateAnimeExt { it.copy(animeSpeedBlurEnabled = on) }
      }
      ProToggleRow("29. Pulsing Neon Edge Glow", ax.edgeGlowEnabled) { on ->
        suite.updateAnimeExt { it.copy(edgeGlowEnabled = on) }
      }
    }
  }
}
