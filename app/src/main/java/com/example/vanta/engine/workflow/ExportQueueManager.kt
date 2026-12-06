package com.example.vanta.engine.workflow

import android.content.Context
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.ExportJobStatus
import com.example.vanta.core.model.ExportQueueJob
import com.example.vanta.core.model.VantaProject
import com.example.vanta.engine.export.VantaExportEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Part 6 Item 43: Multi-job Export Queue manager supporting presets,
 * sequential execution, pause/resume, cancel, and status updates.
 */
class ExportQueueManager(
  private val context: Context,
  private val exportEngine: VantaExportEngine,
) {
  private val _jobs = MutableStateFlow<List<ExportQueueJob>>(emptyList())
  val jobs: StateFlow<List<ExportQueueJob>> = _jobs.asStateFlow()

  private var activeJobId: String? = null
  private var lastProjectProvider: ((String) -> VantaProject?)? = null

  fun enqueueJob(
    project: VantaProject,
    presetName: String,
    config: ExportConfig,
    scope: CoroutineScope,
    projectLookup: (String) -> VantaProject? = { project },
  ): ExportQueueJob {
    lastProjectProvider = projectLookup
    val job = ExportQueueJob(
      id = UUID.randomUUID().toString(),
      projectId = project.id,
      projectName = project.name,
      presetName = presetName,
      config = config,
      status = ExportJobStatus.QUEUED,
    )
    _jobs.update { it + job }
    startNextIfIdle(scope)
    return job
  }

  fun pauseJob(jobId: String) {
    val wasRunning = activeJobId == jobId
    if (wasRunning) {
      exportEngine.cancelExport()
      activeJobId = null
    }
    _jobs.update { list ->
      list.map { if (it.id == jobId && it.status == ExportJobStatus.RUNNING) it.copy(status = ExportJobStatus.PAUSED) else it }
    }
  }

  fun resumeJob(jobId: String, scope: CoroutineScope) {
    _jobs.update { list ->
      list.map { if (it.id == jobId && it.status == ExportJobStatus.PAUSED) it.copy(status = ExportJobStatus.QUEUED, progressPercent = 0) else it }
    }
    startNextIfIdle(scope)
  }

  fun cancelJob(jobId: String, scope: CoroutineScope) {
    if (activeJobId == jobId) {
      exportEngine.cancelExport()
      activeJobId = null
    }
    _jobs.update { list ->
      list.map { if (it.id == jobId) it.copy(status = ExportJobStatus.CANCELLED) else it }
    }
    startNextIfIdle(scope)
  }

  fun removeCompletedOrCancelled() {
    _jobs.update { list ->
      list.filter { it.status == ExportJobStatus.QUEUED || it.status == ExportJobStatus.RUNNING || it.status == ExportJobStatus.PAUSED }
    }
  }

  private fun startNextIfIdle(scope: CoroutineScope) {
    if (activeJobId != null) return
    val next = _jobs.value.firstOrNull { it.status == ExportJobStatus.QUEUED } ?: return
    val proj = lastProjectProvider?.invoke(next.projectId) ?: return
    activeJobId = next.id
    _jobs.update { list ->
      list.map { if (it.id == next.id) it.copy(status = ExportJobStatus.RUNNING, progressPercent = 0) else it }
    }
    exportEngine.startExport(proj, next.config, scope) { progress ->
      _jobs.update { list ->
        list.map { j ->
          if (j.id != next.id || j.status == ExportJobStatus.PAUSED || j.status == ExportJobStatus.CANCELLED) {
            j
          } else when {
            progress.errorMessage != null -> j.copy(status = ExportJobStatus.FAILED, errorMessage = progress.errorMessage)
            !progress.isExporting && progress.lastOutputPath != null -> j.copy(
              status = ExportJobStatus.COMPLETED,
              progressPercent = 100,
              outputPath = progress.lastOutputPath,
            )
            else -> j.copy(progressPercent = progress.progressPercent)
          }
        }
      }
      if (!progress.isExporting) {
        activeJobId = null
        startNextIfIdle(scope)
      }
    }
  }
}
