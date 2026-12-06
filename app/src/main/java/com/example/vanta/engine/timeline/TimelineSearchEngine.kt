package com.example.vanta.engine.timeline

import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject

enum class SearchResultKind(val label: String) {
  VIDEO_CLIP("Clip"),
  AUDIO_CLIP("Audio"),
  EFFECT("Effect"),
  MARKER("Marker"),
  KEYFRAME("Keyframe"),
  TRACK("Track"),
  NODE("Node"),
  ASSET("Asset"),
}

data class TimelineSearchResult(
  val id: String,
  val kind: SearchResultKind,
  val title: String,
  val subtitle: String,
  val jumpTick: Long,
  val clipId: String? = null,
)

/**
 * Implements Part 6 Workflow Items:
 * - Item 38: Timeline Search across clips, audio, effects, markers, keyframes, tracks, nodes, assets.
 * - Item 39: Reference Video marker & sync offset utilities.
 */
object TimelineSearchEngine {

  fun search(
    project: VantaProject,
    query: String,
    filterKind: SearchResultKind? = null,
  ): List<TimelineSearchResult> {
    val q = query.trim().lowercase()
    val seq = project.activeSequence
    val results = mutableListOf<TimelineSearchResult>()

    seq.tracks.forEach { track ->
      if (q.isEmpty() || track.name.lowercase().contains(q)) {
        results += TimelineSearchResult(
          id = "trk_${track.id}",
          kind = SearchResultKind.TRACK,
          title = "Track ${track.name}",
          subtitle = "${track.clips.size} clips · ${track.type.name}",
          jumpTick = track.clips.firstOrNull()?.timelineStartTicks ?: 0L,
        )
      }
      track.clips.forEach { clip ->
        val clipKind = if (track.type == TrackType.AUDIO) SearchResultKind.AUDIO_CLIP else SearchResultKind.VIDEO_CLIP
        if (q.isEmpty() || clip.label.lowercase().contains(q) || clip.clipRole.label.lowercase().contains(q)) {
          results += TimelineSearchResult(
            id = "clip_${clip.id}",
            kind = clipKind,
            title = clip.label,
            subtitle = "${track.name} · ${clip.clipRole.label}",
            jumpTick = clip.timelineStartTicks,
            clipId = clip.id,
          )
        }
        clip.effects.forEach { fx ->
          if (q.isEmpty() || fx.name.lowercase().contains(q) || fx.fxId.lowercase().contains(q)) {
            results += TimelineSearchResult(
              id = "fx_${clip.id}_${fx.id}",
              kind = SearchResultKind.EFFECT,
              title = fx.name,
              subtitle = "on ${clip.label} (${track.name})",
              jumpTick = clip.timelineStartTicks,
              clipId = clip.id,
            )
          }
        }
        clip.keyframes.forEach { kf ->
          if (q.isEmpty() || kf.property.label.lowercase().contains(q)) {
            results += TimelineSearchResult(
              id = "kf_${clip.id}_${kf.id}",
              kind = SearchResultKind.KEYFRAME,
              title = "${kf.property.label} Keyframe",
              subtitle = "${clip.label} = ${"%.2f".format(kf.value)}",
              jumpTick = clip.timelineStartTicks + kf.relativeTick,
              clipId = clip.id,
            )
          }
        }
        clip.nodeGraph.nodes.forEach { node ->
          if (q.isEmpty() || node.label.lowercase().contains(q) || node.type.label.lowercase().contains(q)) {
            results += TimelineSearchResult(
              id = "node_${clip.id}_${node.id}",
              kind = SearchResultKind.NODE,
              title = node.label,
              subtitle = "Node on ${clip.label}",
              jumpTick = clip.timelineStartTicks,
              clipId = clip.id,
            )
          }
        }
      }
    }

    seq.markers.forEach { marker ->
      if (q.isEmpty() || marker.label.lowercase().contains(q) || marker.note.lowercase().contains(q)) {
        results += TimelineSearchResult(
          id = "m_${marker.id}",
          kind = SearchResultKind.MARKER,
          title = marker.label,
          subtitle = marker.note.ifBlank { "Timeline Marker" },
          jumpTick = marker.tick,
        )
      }
    }

    project.mediaPool.forEach { asset ->
      if (q.isEmpty() || asset.displayName.lowercase().contains(q) || asset.type.name.lowercase().contains(q)) {
        results += TimelineSearchResult(
          id = "ast_${asset.id}",
          kind = SearchResultKind.ASSET,
          title = asset.displayName,
          subtitle = "${asset.type.name} · ${asset.width}x${asset.height}",
          jumpTick = project.playheadTicks,
        )
      }
    }

    return if (filterKind != null) {
      results.filter { it.kind == filterKind }
    } else {
      results
    }.take(60)
  }

  fun addReferenceMarker(project: VantaProject, tick: Long, label: String): VantaProject {
    val ref = project.referenceMedia
    val marker = TimelineMarker(
      tick = tick.coerceAtLeast(0L),
      label = label.ifBlank { "Ref ${ref.markers.size + 1}" },
      note = "Reference Marker",
    )
    return project.copy(
      referenceMedia = ref.copy(markers = (ref.markers + marker).sortedBy { it.tick }),
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }
}
