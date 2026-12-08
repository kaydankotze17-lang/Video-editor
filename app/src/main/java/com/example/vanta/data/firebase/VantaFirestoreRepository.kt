package com.example.vanta.data.firebase

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

sealed interface CollabSaveResult {
  data class Saved(val newVersion: Long) : CollabSaveResult
  data class VersionConflict(val serverVersion: Long, val serverEditor: String, val serverProjectJson: String) : CollabSaveResult
  data class Failed(val message: String) : CollabSaveResult
}

/**
 * Cloud Firestore Enterprise repository for VANTA Creator Ecosystem (Items 29..36, 55).
 * Always uses the named database from R.string.firestore_database_id, omits nulls on writes,
 * enforces serverTimestamp(), and prevents silent overwrites via transactional version checks.
 */
class VantaFirestoreRepository(context: Context) {

  private val appContext = context.applicationContext

  private val db: FirebaseFirestore
    get() = dbOrNull() ?: throw IllegalStateException("Cloud Firestore unavailable")

  private fun dbOrNull(): FirebaseFirestore? = runCatching {
    if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
      com.google.firebase.FirebaseApp.initializeApp(appContext)
    }
    FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
  }.getOrNull()

  // --- 29, 34, 55: CREATOR PROFILES & ANALYTICS ---

  suspend fun upsertCreatorProfile(
    uid: String,
    handle: String,
    displayName: String,
    bio: String,
    specialties: List<String>,
  ): Result<Unit> = runCatching {
    val cleanHandle = handle.trim().ifBlank { "creator_${uid.take(6)}" }
    val payload = hashMapOf<String, Any>(
      "uid" to uid,
      "handle" to cleanHandle,
      "displayName" to displayName.trim().ifBlank { "Nerd Motion Creator" },
      "bio" to bio.trim(),
      "specialties" to specialties,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    db.collection("creator_profiles").document(uid).set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
  }

  suspend fun fetchCreatorProfile(uid: String): CreatorProfileDoc? = runCatching {
    db.collection("creator_profiles").document(uid).get().await().toObject(CreatorProfileDoc::class.java)
  }.getOrNull()

  // --- 30, 33: COMMUNITY PRESETS, REMIXING & VERSION HISTORY ---

  fun observeCommunityPresets(): Flow<List<CommunityPresetDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val sub = runCatching {
      firestore.collection("presets")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(40)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list = snap?.documents?.mapNotNull { it.toObject(CommunityPresetDoc::class.java) } ?: emptyList()
          trySend(list)
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  suspend fun publishPreset(
    authorUid: String,
    authorHandle: String,
    title: String,
    description: String,
    category: String,
    presetJson: String,
    remixedFromId: String? = null,
    remixedFromAuthor: String? = null,
  ): Result<String> = runCatching {
    val docRef = db.collection("presets").document()
    db.runTransaction { tx ->
      val parentRef = if (!remixedFromId.isNullOrBlank()) db.collection("presets").document(remixedFromId) else null
      val parentSnap = parentRef?.let { tx.get(it) }

      val docMap = hashMapOf<String, Any?>(
        "authorUid" to authorUid,
        "authorHandle" to authorHandle,
        "title" to title.trim(),
        "description" to description.trim(),
        "category" to category,
        "presetJson" to presetJson,
        "remixedFromId" to remixedFromId,
        "remixedFromAuthor" to remixedFromAuthor,
        "remixCount" to 0,
        "ratingAvg" to 0.0,
        "ratingCount" to 0,
        "versionNumber" to 1,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      tx.set(docRef, docMap)

      val verRef = docRef.collection("versions").document("v1")
      tx.set(
        verRef,
        mapOf(
          "versionNumber" to 1,
          "changelog" to "Initial release",
          "presetJson" to presetJson,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )

      if (parentRef != null && parentSnap?.exists() == true) {
        val nextRemix = (parentSnap.getLong("remixCount") ?: 0L) + 1L
        tx.update(parentRef, "remixCount", nextRemix)
      }
    }.await()
    docRef.id
  }

  suspend fun publishPresetNewVersion(
    presetId: String,
    newPresetJson: String,
    changelog: String,
  ): Result<Int> = runCatching {
    val ref = db.collection("presets").document(presetId)
    db.runTransaction { tx ->
      val snap = tx.get(ref)
      val nextVer = ((snap.getLong("versionNumber") ?: 1L) + 1L).toInt()
      tx.update(
        ref,
        mapOf(
          "presetJson" to newPresetJson,
          "versionNumber" to nextVer,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      tx.set(
        ref.collection("versions").document("v$nextVer"),
        mapOf(
          "versionNumber" to nextVer,
          "changelog" to changelog.ifBlank { "Updated stack v$nextVer" },
          "presetJson" to newPresetJson,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      nextVer
    }.await()
  }

  suspend fun fetchPresetVersions(presetId: String): List<PresetVersionDoc> = runCatching {
    db.collection("presets").document(presetId).collection("versions")
      .orderBy("versionNumber", Query.Direction.DESCENDING)
      .get().await()
      .documents.mapNotNull { it.toObject(PresetVersionDoc::class.java) }
  }.getOrDefault(emptyList())

  // --- 36: REVIEWS & RATINGS + MODERATION ---

  suspend fun submitPresetReview(
    presetId: String,
    reviewerUid: String,
    reviewerHandle: String,
    rating: Int,
    comment: String,
  ): Result<Unit> = runCatching {
    val clamped = rating.coerceIn(1, 5)
    val presetRef = db.collection("presets").document(presetId)
    val reviewRef = presetRef.collection("reviews").document(reviewerUid)
    db.runTransaction { tx ->
      val pSnap = tx.get(presetRef)
      val oldCount = (pSnap.getLong("ratingCount") ?: 0L).toInt()
      val oldAvg = pSnap.getDouble("ratingAvg") ?: 0.0
      val existingReview = tx.get(reviewRef)
      val (newCount, newAvg) = if (existingReview.exists()) {
        val prevRating = (existingReview.getLong("rating") ?: clamped.toLong()).toDouble()
        val total = (oldAvg * oldCount) - prevRating + clamped
        oldCount.coerceAtLeast(1) to (total / oldCount.coerceAtLeast(1).toDouble())
      } else {
        val nextCount = oldCount + 1
        val total = (oldAvg * oldCount) + clamped
        nextCount to (total / nextCount.toDouble())
      }
      tx.set(
        reviewRef,
        mapOf(
          "reviewerUid" to reviewerUid,
          "reviewerHandle" to reviewerHandle,
          "rating" to clamped,
          "comment" to comment.trim(),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      tx.update(presetRef, mapOf("ratingAvg" to newAvg, "ratingCount" to newCount))
    }.await()
  }

  suspend fun fetchPresetReviews(presetId: String): List<PresetReviewDoc> = runCatching {
    db.collection("presets").document(presetId).collection("reviews")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(20).get().await()
      .documents.mapNotNull { it.toObject(PresetReviewDoc::class.java) }
  }.getOrDefault(emptyList())

  // --- 31: COLLECTIONS ---

  suspend fun createCollection(
    ownerUid: String,
    ownerHandle: String,
    name: String,
    description: String,
    presetIds: List<String>,
  ): Result<String> = runCatching {
    val ref = db.collection("collections").document()
    ref.set(
      mapOf(
        "ownerUid" to ownerUid,
        "ownerHandle" to ownerHandle,
        "name" to name.trim(),
        "description" to description.trim(),
        "presetIds" to presetIds,
        "isPublic" to true,
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    ref.id
  }

  suspend fun addPresetToCollection(collectionId: String, presetId: String): Result<Unit> = runCatching {
    val ref = db.collection("collections").document(collectionId)
    ref.update(
      mapOf(
        "presetIds" to FieldValue.arrayUnion(presetId),
        "updatedAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
  }

  fun observePublicCollections(): Flow<List<CreatorCollectionDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val sub = runCatching {
      firestore.collection("collections")
        .whereEqualTo("isPublic", true)
        .limit(25)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(CreatorCollectionDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  // --- 32: COLLABORATION WITH OPTIMISTIC CONCURRENCY CONFLICT RESOLUTION ---

  fun observeUserCollaborations(uid: String): Flow<List<CollaborationProjectDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val sub = runCatching {
      firestore.collection("collaborations")
        .whereArrayContains("memberUids", uid)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(CollaborationProjectDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  suspend fun createCollaborationSession(
    ownerUid: String,
    ownerHandle: String,
    title: String,
    projectJson: String,
  ): Result<CollaborationProjectDoc> = runCatching {
    val ref = db.collection("collaborations").document()
    val payload = mapOf(
      "ownerUid" to ownerUid,
      "memberUids" to listOf(ownerUid),
      "roleMap" to mapOf(ownerUid to "OWNER"),
      "title" to title.trim(),
      "projectJson" to projectJson,
      "lastEditorUid" to ownerUid,
      "lastEditorHandle" to ownerHandle,
      "version" to 1L,
      "updatedAt" to FieldValue.serverTimestamp(),
    )
    ref.set(payload).await()
    CollaborationProjectDoc(
      documentId = ref.id,
      ownerUid = ownerUid,
      memberUids = listOf(ownerUid),
      roleMap = mapOf(ownerUid to "OWNER"),
      title = title.trim(),
      projectJson = projectJson,
      lastEditorUid = ownerUid,
      lastEditorHandle = ownerHandle,
      version = 1L,
    )
  }

  suspend fun inviteCollaborator(collabId: String, targetUid: String, role: String = "EDITOR"): Result<Unit> = runCatching {
    val ref = db.collection("collaborations").document(collabId)
    db.runTransaction { tx ->
      val snap = tx.get(ref)
      val curVer = snap.getLong("version") ?: 1L
      val members = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
      val updatedMembers = (members + targetUid).distinct()
      @Suppress("UNCHECKED_CAST")
      val curRoles = (snap.get("roleMap") as? Map<String, String>)?.toMutableMap() ?: mutableMapOf()
      curRoles[targetUid] = if (role in listOf("EDITOR", "VIEWER")) role else "EDITOR"
      tx.update(
        ref,
        mapOf(
          "memberUids" to updatedMembers,
          "roleMap" to curRoles,
          "version" to curVer + 1L,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
    }.await()
  }

  /**
   * Optimistic concurrency commit: rejects stale saves when server version != expectedVersion
   * so edits are NEVER silently overwritten.
   */
  suspend fun saveCollaborationWithConflictCheck(
    collabId: String,
    expectedVersion: Long,
    editorUid: String,
    editorHandle: String,
    updatedProjectJson: String,
  ): CollabSaveResult {
    return try {
      val ref = db.collection("collaborations").document(collabId)
      db.runTransaction { tx ->
        val snap = tx.get(ref)
        val serverVer = snap.getLong("version") ?: 1L
        if (serverVer != expectedVersion) {
          val serverEditor = snap.getString("lastEditorHandle") ?: "Collaborator"
          val serverJson = snap.getString("projectJson") ?: ""
          return@runTransaction CollabSaveResult.VersionConflict(serverVer, serverEditor, serverJson)
        }
        val nextVer = serverVer + 1L
        tx.update(
          ref,
          mapOf(
            "projectJson" to updatedProjectJson,
            "lastEditorUid" to editorUid,
            "lastEditorHandle" to editorHandle,
            "version" to nextVer,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        CollabSaveResult.Saved(nextVer)
      }.await()
    } catch (fe: FirebaseFirestoreException) {
      CollabSaveResult.Failed(fe.localizedMessage ?: "Firestore save error")
    } catch (t: Throwable) {
      CollabSaveResult.Failed(t.localizedMessage ?: "Unexpected error")
    }
  }

  fun observeCollaborationComments(collabId: String): Flow<List<CollaborationCommentDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val sub = runCatching {
      firestore.collection("collaborations").document(collabId).collection("comments")
        .orderBy("timelineTick", Query.Direction.ASCENDING)
        .limit(50)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(CollaborationCommentDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  suspend fun addCollaborationComment(
    collabId: String,
    authorUid: String,
    authorHandle: String,
    timelineTick: Long,
    body: String,
  ): Result<Unit> = runCatching {
    db.collection("collaborations").document(collabId).collection("comments").document()
      .set(
        mapOf(
          "authorUid" to authorUid,
          "authorHandle" to authorHandle,
          "timelineTick" to timelineTick,
          "body" to body.trim(),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
  }

  // --- 35: COMMUNITY CHALLENGES & MODERATION REPORTS ---

  suspend fun createChallenge(
    creatorUid: String,
    title: String,
    theme: String,
    bpmTarget: Int,
  ): Result<String> = runCatching {
    val ref = db.collection("challenges").document()
    ref.set(
      mapOf(
        "creatorUid" to creatorUid,
        "title" to title.trim(),
        "theme" to theme.trim(),
        "bpmTarget" to bpmTarget.coerceIn(60, 210),
        "entriesCount" to 0,
        "status" to "OPEN",
        "createdAt" to FieldValue.serverTimestamp(),
      ),
    ).await()
    ref.id
  }

  fun observeChallenges(): Flow<List<CommunityChallengeDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val sub = runCatching {
      firestore.collection("challenges")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(20)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(CommunityChallengeDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  suspend fun submitChallengeEntry(
    challengeId: String,
    authorUid: String,
    authorHandle: String,
    presetJson: String,
  ): Result<Unit> = runCatching {
    val chRef = db.collection("challenges").document(challengeId)
    db.runTransaction { tx ->
      val snap = tx.get(chRef)
      val count = (snap.getLong("entriesCount") ?: 0L).toInt() + 1
      tx.set(
        chRef.collection("entries").document(),
        mapOf(
          "authorUid" to authorUid,
          "authorHandle" to authorHandle,
          "presetJson" to presetJson,
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      tx.update(chRef, "entriesCount", count)
    }.await()
  }

  suspend fun submitModerationReport(
    reporterUid: String,
    targetType: String,
    targetId: String,
    reason: String,
  ): Result<Unit> = runCatching {
    db.collection("moderation_reports").document()
      .set(
        mapOf(
          "reporterUid" to reporterUid,
          "targetType" to targetType,
          "targetId" to targetId,
          "reason" to reason.trim(),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
  }
}
