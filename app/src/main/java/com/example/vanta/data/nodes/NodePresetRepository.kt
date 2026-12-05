package com.example.vanta.data.nodes

import android.content.Context
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeConnection
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.data.project.VantaProjectSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Provides the 12 built-in VANTA Node Motion Studio presets plus atomic local JSON
 * save/load/rename/delete/import/export for custom reusable node graphs.
 */
class NodePresetRepository(context: Context) {

  private val presetsDir = File(context.filesDir, "vanta_node_presets").apply { mkdirs() }
  private val customFile = File(presetsDir, "custom_node_presets.json")

  suspend fun loadCustomPresets(): List<NodeGraphPreset> = withContext(Dispatchers.IO) {
    if (!customFile.exists()) return@withContext emptyList()
    runCatching {
      val arr = JSONArray(customFile.readText())
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          add(
            NodeGraphPreset(
              id = obj.getString("id"),
              name = obj.getString("name"),
              description = obj.optString("description", "Custom Node Graph"),
              category = obj.optString("category", "Custom"),
              isBuiltIn = false,
              graph = VantaProjectSerializer.nodeGraphFromJson(obj.getJSONObject("graph")),
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  suspend fun saveCustomPresets(presets: List<NodeGraphPreset>) = withContext(Dispatchers.IO) {
    val arr = JSONArray().apply {
      presets.filter { !it.isBuiltIn }.forEach { preset ->
        put(JSONObject().apply {
          put("id", preset.id)
          put("name", preset.name)
          put("description", preset.description)
          put("category", preset.category)
          put("graph", VantaProjectSerializer.nodeGraphToJson(preset.graph))
        })
      }
    }
    val tmp = File(presetsDir, "custom_node_presets.json.tmp")
    tmp.writeText(arr.toString(2))
    tmp.renameTo(customFile)
  }

  fun exportPresetJson(presetName: String, graph: NodeCompositorGraph): String {
    return JSONObject().apply {
      put("vantaNodePreset", 2)
      put("name", presetName)
      put("graph", VantaProjectSerializer.nodeGraphToJson(graph))
    }.toString(2)
  }

  fun importPresetJson(raw: String): NodeGraphPreset? = presetFromJson(raw)

  companion object {
    fun presetFromJson(raw: String): NodeGraphPreset? {
      return runCatching {
        val obj = JSONObject(raw)
        val graphObj = obj.optJSONObject("graph") ?: obj
        val graph = VantaProjectSerializer.nodeGraphFromJson(graphObj)
        NodeGraphPreset(
          id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
          name = obj.optString("name", "Imported Rig").ifBlank { "Imported Rig" },
          description = obj.optString("description", "Imported JSON node graph"),
          category = obj.optString("category", "Synced Pack").ifBlank { "Synced Pack" },
          isBuiltIn = false,
          graph = graph,
        )
      }.getOrNull()
    }
    val builtInPresets: List<NodeGraphPreset> by lazy {
      listOf(
        preset(
          id = "preset_smooth_anime_zoom",
          name = "Smooth Anime Zoom",
          desc = "Smooth Step curve into Dolly Movement + subtle Glow",
          cat = "Anime Motion",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("anim", CompositorNodeType.SMOOTH_STEP, 180f, 20f, intensity = 0.85f, targetParam = "intensity"),
            n("dolly", CompositorNodeType.DOLLY_MOVEMENT, 180f, 120f, intensity = 0.72f, secondary = 0.65f),
            n("glow", CompositorNodeType.GLOW, 340f, 120f, intensity = 0.35f),
            n("out", CompositorNodeType.OUTPUT, 500f, 120f),
          ),
          conns = listOf(
            mc("in", "dolly"),
            sc("anim", "dolly"),
            mc("dolly", "glow"),
            mc("glow", "out"),
          ),
        ),
        preset(
          id = "preset_impact_camera",
          name = "Impact Camera",
          desc = "Elastic punch + Camera Shake + White Flash burst",
          cat = "Impact",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("anim", CompositorNodeType.ELASTIC_MOTION, 180f, 20f, intensity = 0.9f),
            n("shake", CompositorNodeType.CAMERA_SHAKE, 180f, 120f, intensity = 0.78f, secondary = 0.7f),
            n("flash", CompositorNodeType.WHITE_FLASH, 340f, 120f, intensity = 0.7f, secondary = 0.6f),
            n("out", CompositorNodeType.OUTPUT, 500f, 120f),
          ),
          conns = listOf(
            mc("in", "shake"),
            sc("anim", "shake"),
            mc("shake", "flash"),
            mc("flash", "out"),
          ),
        ),
        preset(
          id = "preset_velocity_shake",
          name = "Velocity Shake",
          desc = "Spring Motion + Motion Blur + Directional Blur + Shake",
          cat = "Velocity",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("spring", CompositorNodeType.SPRING_MOTION, 175f, 20f, intensity = 0.85f),
            n("shake", CompositorNodeType.CAMERA_SHAKE, 175f, 120f, intensity = 0.62f, secondary = 0.8f),
            n("mblur", CompositorNodeType.MOTION_BLUR, 335f, 120f, intensity = 0.7f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "shake"),
            sc("spring", "shake"),
            mc("shake", "mblur"),
            mc("mblur", "out"),
          ),
        ),
        preset(
          id = "preset_rgb_impact",
          name = "RGB Impact",
          desc = "Beat Detection -> RGB Split + Chromatic Aberration + RGB Flash",
          cat = "Glitch",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("beat", CompositorNodeType.BEAT_DETECTION, 180f, 20f, intensity = 0.9f),
            n("rgb", CompositorNodeType.RGB_SPLIT, 180f, 120f, intensity = 0.8f),
            n("flash", CompositorNodeType.RGB_FLASH, 340f, 120f, intensity = 0.68f),
            n("out", CompositorNodeType.OUTPUT, 500f, 120f),
          ),
          conns = listOf(
            mc("in", "rgb"),
            sc("beat", "rgb"),
            mc("rgb", "flash"),
            sc("beat", "flash"),
            mc("flash", "out"),
          ),
        ),
        preset(
          id = "preset_cinematic_orbit",
          name = "Cinematic Orbit",
          desc = "3D Camera Orbit + Depth of Field + Film Grain",
          cat = "Cinematic",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("orbit", CompositorNodeType.CAMERA_ORBIT, 175f, 120f, intensity = 0.65f, secondary = 0.6f),
            n("dof", CompositorNodeType.DEPTH_OF_FIELD, 335f, 120f, intensity = 0.45f),
            n("grain", CompositorNodeType.FILM_GRAIN, 495f, 120f, intensity = 0.3f),
            n("out", CompositorNodeType.OUTPUT, 655f, 120f),
          ),
          conns = listOf(
            mc("in", "orbit"),
            mc("orbit", "dof"),
            mc("dof", "grain"),
            mc("grain", "out"),
          ),
        ),
        preset(
          id = "preset_anime_aura",
          name = "Anime Aura",
          desc = "Oscillator + Deep Glow + Light Rays + Diffusion",
          cat = "Energy",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("osc", CompositorNodeType.OSCILLATOR, 175f, 20f, intensity = 0.85f, secondary = 0.35f),
            n("dglow", CompositorNodeType.DEEP_GLOW, 175f, 120f, intensity = 0.82f),
            n("rays", CompositorNodeType.LIGHT_RAYS, 335f, 120f, intensity = 0.58f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "dglow"),
            sc("osc", "dglow"),
            mc("dglow", "rays"),
            mc("rays", "out"),
          ),
        ),
        preset(
          id = "preset_energy_burst",
          name = "Energy Burst",
          desc = "Audio Reactive + Particle Generator + Deep Glow + White Flash",
          cat = "Energy",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("aud", CompositorNodeType.AUDIO_REACTIVE, 175f, 20f, intensity = 0.95f),
            n("part", CompositorNodeType.PARTICLE_GENERATOR, 175f, 120f, intensity = 0.85f, secondary = 0.7f),
            n("glow", CompositorNodeType.DEEP_GLOW, 335f, 120f, intensity = 0.75f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "part"),
            sc("aud", "part"),
            mc("part", "glow"),
            sc("aud", "glow"),
            mc("glow", "out"),
          ),
        ),
        preset(
          id = "preset_shockwave_impact",
          name = "Shockwave Impact",
          desc = "Ease Out -> Shockwave + Chromatic Aberration + Vignette",
          cat = "Impact",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("ease", CompositorNodeType.EASE_OUT, 175f, 20f, intensity = 0.9f),
            n("shock", CompositorNodeType.SHOCKWAVE, 175f, 120f, intensity = 0.82f),
            n("ca", CompositorNodeType.CHROMATIC_ABERRATION, 335f, 120f, intensity = 0.65f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "shock"),
            sc("ease", "shock"),
            mc("shock", "ca"),
            mc("ca", "out"),
          ),
        ),
        preset(
          id = "preset_afterimage",
          name = "Afterimage",
          desc = "Echo Trails + Directional Blur + Halftone",
          cat = "AMV",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("echo", CompositorNodeType.ECHO_TRAILS, 175f, 120f, intensity = 0.78f),
            n("dblur", CompositorNodeType.DIRECTIONAL_BLUR, 335f, 120f, intensity = 0.48f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "echo"),
            mc("echo", "dblur"),
            mc("dblur", "out"),
          ),
        ),
        preset(
          id = "preset_phonk_camera",
          name = "Phonk Camera",
          desc = "Bass Response -> Auto Camera + Distortion + Vignette",
          cat = "Phonk",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("bass", CompositorNodeType.BASS_RESPONSE, 175f, 20f, intensity = 0.95f),
            n("acam", CompositorNodeType.AUTO_CAMERA, 175f, 120f, intensity = 0.85f),
            n("vig", CompositorNodeType.VIGNETTE, 335f, 120f, intensity = 0.72f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "acam"),
            sc("bass", "acam"),
            mc("acam", "vig"),
            mc("vig", "out"),
          ),
        ),
        preset(
          id = "preset_smooth_parallax",
          name = "Smooth Parallax",
          desc = "Smooth Step -> Parallax + Perspective + 3D Transform",
          cat = "3D Motion",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("step", CompositorNodeType.SMOOTH_STEP, 175f, 20f, intensity = 0.85f),
            n("par", CompositorNodeType.PARALLAX_NODE, 175f, 120f, intensity = 0.76f),
            n("persp", CompositorNodeType.PERSPECTIVE_NODE, 335f, 120f, intensity = 0.55f),
            n("out", CompositorNodeType.OUTPUT, 495f, 120f),
          ),
          conns = listOf(
            mc("in", "par"),
            sc("step", "par"),
            mc("par", "persp"),
            mc("persp", "out"),
          ),
        ),
        preset(
          id = "preset_reality_distortion",
          name = "Reality Distortion",
          desc = "Noise Gen -> Wave Warp + Displacement + RGB Split",
          cat = "Distortion",
          nodes = listOf(
            n("in", CompositorNodeType.FOOTAGE_INPUT, 20f, 120f),
            n("noise", CompositorNodeType.NOISE_GEN, 175f, 20f, intensity = 0.85f, secondary = 0.75f),
            n("warp", CompositorNodeType.WAVE_WARP, 175f, 120f, intensity = 0.78f),
            n("disp", CompositorNodeType.DISPLACEMENT, 335f, 120f, intensity = 0.65f),
            n("rgb", CompositorNodeType.RGB_SPLIT, 495f, 120f, intensity = 0.55f),
            n("out", CompositorNodeType.OUTPUT, 655f, 120f),
          ),
          conns = listOf(
            mc("in", "warp"),
            sc("noise", "warp"),
            mc("warp", "disp"),
            mc("disp", "rgb"),
            mc("rgb", "out"),
          ),
        ),
      )
    }

    private fun n(
      id: String,
      type: CompositorNodeType,
      x: Float,
      y: Float,
      intensity: Float = 0.65f,
      secondary: Float = 0.5f,
      targetParam: String = "intensity",
    ) = CompositorNode(
      id = id,
      type = type,
      x = x,
      y = y,
      intensity = intensity,
      secondaryValue = secondary,
      targetParam = targetParam,
    )

    private fun mc(from: String, to: String) = NodeConnection(
      fromNodeId = from,
      toNodeId = to,
      fromSocketId = "media_out",
      toSocketId = "media_in",
    )

    private fun sc(from: String, to: String) = NodeConnection(
      fromNodeId = from,
      toNodeId = to,
      fromSocketId = "sig_out",
      toSocketId = "mod_in",
    )

    private fun preset(
      id: String,
      name: String,
      desc: String,
      cat: String,
      nodes: List<CompositorNode>,
      conns: List<NodeConnection>,
    ) = NodeGraphPreset(
      id = id,
      name = name,
      description = desc,
      category = cat,
      isBuiltIn = true,
      graph = NodeCompositorGraph(
        schemaVersion = 2,
        mode = NodeStudioMode.ADVANCED,
        activePresetName = name,
        nodes = nodes,
        connections = conns,
      ),
    )
  }
}
