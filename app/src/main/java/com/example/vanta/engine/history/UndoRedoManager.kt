package com.example.vanta.engine.history

import com.example.vanta.core.model.VantaProject

data class HistoryEntry(
  val snapshot: VantaProject,
  val actionLabel: String,
)

/**
 * Bounded immutable snapshot stack for deterministic Undo/Redo across
 * timeline, inspector, marker, and project edits.
 */
class UndoRedoManager(private val maxEntries: Int = 80) {
  private val undoStack = ArrayDeque<HistoryEntry>()
  private val redoStack = ArrayDeque<HistoryEntry>()

  val canUndo: Boolean
    get() = undoStack.isNotEmpty()

  val canRedo: Boolean
    get() = redoStack.isNotEmpty()

  val undoLabel: String?
    get() = undoStack.lastOrNull()?.actionLabel

  val redoLabel: String?
    get() = redoStack.lastOrNull()?.actionLabel

  fun record(previousState: VantaProject, actionLabel: String) {
    undoStack.addLast(HistoryEntry(previousState, actionLabel))
    if (undoStack.size > maxEntries) {
      undoStack.removeFirst()
    }
    redoStack.clear()
  }

  fun undo(currentState: VantaProject): VantaProject? {
    val entry = undoStack.removeLastOrNull() ?: return null
    redoStack.addLast(HistoryEntry(currentState, entry.actionLabel))
    return entry.snapshot
  }

  fun redo(currentState: VantaProject): VantaProject? {
    val entry = redoStack.removeLastOrNull() ?: return null
    undoStack.addLast(HistoryEntry(currentState, entry.actionLabel))
    return entry.snapshot
  }

  fun clear() {
    undoStack.clear()
    redoStack.clear()
  }
}
