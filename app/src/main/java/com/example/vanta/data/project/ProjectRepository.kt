package com.example.vanta.data.project

import android.content.Context
import com.example.vanta.core.model.VantaProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SavedProjectSummary(
  val id: String,
  val name: String,
  val updatedAtEpochMs: Long,
  val clipCount: Int,
  val mediaCount: Int,
  val width: Int,
  val height: Int,
  val fpsLabel: String,
  val durationTicks: Long,
  val filePath: String,
  val thumbnailPath: String? = null,
)

data class InitialLoadResult(
  val project: VantaProject,
  val recoveredFromAutosave: Boolean,
)

/**
 * Local-first project persistence with atomic JSON writes, autosave snapshots,
 * and crash recovery.
 */
class ProjectRepository(context: Context) {

  private val projectsDir = File(context.filesDir, "vanta_projects").apply { mkdirs() }
  private val autosaveDir = File(context.filesDir, "vanta_autosave").apply { mkdirs() }
  private val lastActiveFile = File(context.filesDir, "vanta_last_project_id.txt")
  private val autosaveFile = File(autosaveDir, "autosave_latest.vanta.json")

  suspend fun loadInitialProject(): InitialLoadResult = withContext(Dispatchers.IO) {
    if (autosaveFile.exists()) {
      val recovered = runCatching {
        VantaProjectSerializer.fromJsonString(autosaveFile.readText())
      }.getOrNull()
      if (recovered != null) {
        val savedFile = projectFile(recovered.id)
        val savedProject = if (savedFile.exists()) {
          runCatching { VantaProjectSerializer.fromJsonString(savedFile.readText()) }.getOrNull()
        } else {
          null
        }
        if (savedProject == null || recovered.updatedAtEpochMs > savedProject.updatedAtEpochMs) {
          return@withContext InitialLoadResult(recovered, recoveredFromAutosave = true)
        }
      }
    }

    val lastId = if (lastActiveFile.exists()) lastActiveFile.readText().trim() else ""
    if (lastId.isNotEmpty()) {
      val file = projectFile(lastId)
      if (file.exists()) {
        val loaded = runCatching { VantaProjectSerializer.fromJsonString(file.readText()) }.getOrNull()
        if (loaded != null) {
          return@withContext InitialLoadResult(loaded, recoveredFromAutosave = false)
        }
      }
    }

    val fresh = VantaProject.createNew()
    saveProject(fresh)
    InitialLoadResult(fresh, recoveredFromAutosave = false)
  }

  suspend fun saveProject(project: VantaProject): File = withContext(Dispatchers.IO) {
    val target = projectFile(project.id)
    val json = VantaProjectSerializer.toJsonString(project, pretty = true)
    writeAtomic(target, json)
    writeAtomic(lastActiveFile, project.id)
    if (autosaveFile.exists()) {
      autosaveFile.delete()
    }
    target
  }

  suspend fun writeAutosave(project: VantaProject) = withContext(Dispatchers.IO) {
    writeAutosaveSync(project)
  }

  @Synchronized
  fun writeAutosaveSync(project: VantaProject) {
    runCatching {
      val json = VantaProjectSerializer.toJsonString(project, pretty = false)
      writeAtomic(autosaveFile, json)
    }
  }

  suspend fun loadProjectById(projectId: String): VantaProject? = withContext(Dispatchers.IO) {
    val file = projectFile(projectId)
    if (!file.exists()) return@withContext null
    val loaded = runCatching { VantaProjectSerializer.fromJsonString(file.readText()) }.getOrNull()
    if (loaded != null) {
      writeAtomic(lastActiveFile, loaded.id)
    }
    loaded
  }

  suspend fun deleteProjectById(projectId: String): Boolean = withContext(Dispatchers.IO) {
    val file = projectFile(projectId)
    val deleted = if (file.exists()) file.delete() else false
    if (lastActiveFile.exists() && lastActiveFile.readText().trim() == projectId) {
      lastActiveFile.delete()
    }
    deleted
  }

  suspend fun duplicateProjectById(projectId: String): VantaProject? = withContext(Dispatchers.IO) {
    val source = loadProjectById(projectId) ?: return@withContext null
    val now = System.currentTimeMillis()
    val copy = source.copy(
      id = java.util.UUID.randomUUID().toString(),
      name = "${source.name} Copy",
      createdAtEpochMs = now,
      updatedAtEpochMs = now,
    )
    saveProject(copy)
    copy
  }

  suspend fun listSavedProjects(): List<SavedProjectSummary> = withContext(Dispatchers.IO) {
    projectsDir.listFiles { file -> file.name.endsWith(".vanta.json") }
      ?.mapNotNull { file ->
        runCatching {
          val proj = VantaProjectSerializer.fromJsonString(file.readText())
          val activeSeq = proj.activeSequence
          val firstVisual = proj.mediaPool.firstOrNull {
            it.type != com.example.vanta.core.model.MediaType.AUDIO
          }
          SavedProjectSummary(
            id = proj.id,
            name = proj.name,
            updatedAtEpochMs = proj.updatedAtEpochMs,
            clipCount = proj.sequences.sumOf { seq -> seq.tracks.sumOf { it.clips.size } },
            mediaCount = proj.mediaPool.size,
            width = activeSeq.width,
            height = activeSeq.height,
            fpsLabel = activeSeq.frameRate.label,
            durationTicks = activeSeq.durationTicks,
            filePath = file.absolutePath,
            thumbnailPath = firstVisual?.thumbnailPath ?: firstVisual?.uriString,
          )
        }.getOrNull()
      }
      ?.sortedByDescending { it.updatedAtEpochMs }
      ?: emptyList()
  }

  suspend fun exportProjectJson(project: VantaProject): String = withContext(Dispatchers.IO) {
    VantaProjectSerializer.toJsonString(project, pretty = true)
  }

  private fun projectFile(id: String): File {
    val safeId = id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return File(projectsDir, "$safeId.vanta.json")
  }

  private fun writeAtomic(target: File, content: String) {
    val tmp = File(target.parentFile, "${target.name}.tmp")
    tmp.writeText(content)
    if (target.exists()) {
      target.delete()
    }
    tmp.renameTo(target)
  }
}
