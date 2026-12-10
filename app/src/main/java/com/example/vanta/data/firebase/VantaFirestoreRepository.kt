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

  // --- MUSIC LIBRARY, ARTIST PORTAL, LICENSING & ADMIN MODERATION ---

  private enum class OperationType {
    CREATE, UPDATE, DELETE, LIST, GET, WRITE
  }

  private fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String,
  ) {
    val auth = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance() }.getOrNull()
    val user = auth?.currentUser
    val json = org.json.JSONObject().apply {
      put("error", error.message ?: error.toString())
      put("operationType", operationType.name)
      put("path", path)
      put(
        "authInfo",
        org.json.JSONObject().apply {
          put("userId", user?.uid ?: org.json.JSONObject.NULL)
          put("email", user?.email ?: org.json.JSONObject.NULL)
          put("emailVerified", user?.isEmailVerified ?: false)
          put("isAnonymous", user?.isAnonymous ?: false)
        },
      )
    }
    android.util.Log.e("FirestoreError", json.toString())
  }

  private var lastSubmissionAtMs: Long = 0L
  private var lastComplaintAtMs: Long = 0L

  fun observeApprovedMusicTracks(): Flow<List<MusicTrackDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "music_tracks"
    val sub = runCatching {
      firestore.collection(path)
        .whereEqualTo("status", "APPROVED")
        .limit(120)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          val items = snap?.documents?.mapNotNull { it.toObject(MusicTrackDoc::class.java) } ?: emptyList()
          trySend(items)
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeMusicArtistProfiles(): Flow<List<MusicArtistProfileDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "music_artist_profiles"
    val sub = runCatching {
      firestore.collection(path)
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(MusicArtistProfileDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeMyMusicSubmissions(uid: String): Flow<List<MusicSubmissionDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null || uid.isBlank()) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "music_submissions"
    val sub = runCatching {
      firestore.collection(path)
        .whereEqualTo("submitterUid", uid)
        .limit(60)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list = snap?.documents?.mapNotNull { it.toObject(MusicSubmissionDoc::class.java) }
            ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
            ?: emptyList()
          trySend(list)
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeAllSubmissionsForAdmin(): Flow<List<MusicSubmissionDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "music_submissions"
    val sub = runCatching {
      firestore.collection(path)
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(MusicSubmissionDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeCopyrightComplaints(): Flow<List<CopyrightComplaintDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "copyright_complaints"
    val sub = runCatching {
      firestore.collection(path)
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(60)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(CopyrightComplaintDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeMusicAuditLogs(): Flow<List<MusicAuditLogDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "music_audit_logs"
    val sub = runCatching {
      firestore.collection(path)
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(60)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(MusicAuditLogDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  fun observeUserMusicNotifications(uid: String): Flow<List<MusicNotificationDoc>> = callbackFlow {
    val firestore = dbOrNull()
    if (firestore == null || uid.isBlank()) {
      trySend(emptyList())
      awaitClose {}
      return@callbackFlow
    }
    val path = "users/$uid/music_notifications"
    val sub = runCatching {
      firestore.collection("users").document(uid).collection("music_notifications")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(40)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, path)
            trySend(emptyList())
            return@addSnapshotListener
          }
          trySend(snap?.documents?.mapNotNull { it.toObject(MusicNotificationDoc::class.java) } ?: emptyList())
        }
    }.getOrNull()
    if (sub == null) trySend(emptyList())
    awaitClose { runCatching { sub?.remove() } }
  }

  suspend fun upsertMusicArtistProfile(
    uid: String,
    artistName: String,
    bio: String,
    avatarUrl: String?,
    socialLinks: List<String>,
    genres: List<String>,
  ): Result<Unit> = runCatching {
    val cleanName = artistName.trim().take(80)
    require(cleanName.isNotEmpty()) { "Artist name is required" }
    val path = "music_artist_profiles/$uid"
    try {
      val ref = db.collection("music_artist_profiles").document(uid)
      val existing = ref.get().await()
      val verified = existing.getBoolean("verified") ?: false
      val suspended = existing.getBoolean("suspended") ?: false
      val payload = hashMapOf<String, Any?>(
        "uid" to uid,
        "artistName" to cleanName,
        "bio" to bio.trim().take(600),
        "avatarUrl" to avatarUrl?.takeIf { it.isNotBlank() }?.take(512),
        "socialLinks" to socialLinks.map { it.trim() }.filter { it.isNotEmpty() }.take(8),
        "genres" to genres.take(10),
        "verified" to verified,
        "suspended" to suspended,
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      ref.set(payload, com.google.firebase.firestore.SetOptions.merge()).await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.WRITE, path)
      throw e
    }
  }

  suspend fun submitMusicTrack(
    submitterUid: String,
    artistName: String,
    producerName: String,
    title: String,
    audioSourceUri: String,
    audioFileName: String,
    audioFileSizeBytes: Long,
    coverArtUri: String?,
    genre: String,
    subgenre: String,
    tags: List<String>,
    mood: String,
    energy: String,
    bpm: Int?,
    durationMs: Long,
    description: String,
    contactInfo: String,
    personalNonCommercialAllowed: Boolean,
    commercialAllowed: Boolean,
    nerdMotionExportAllowed: Boolean,
    externalPlatformNotes: String,
    attributionRequired: Boolean,
    attributionText: String,
    ownsOrControlsRights: Boolean,
    existingSubmissionId: String? = null,
  ): Result<String> = runCatching {
    val now = System.currentTimeMillis()
    if (now - lastSubmissionAtMs < 10_000L) {
      throw IllegalStateException("Please wait a few seconds between submissions.")
    }
    require(ownsOrControlsRights) {
      "You must confirm that you own or control the necessary rights to submit this track."
    }
    require(title.trim().length in 1..120) { "Track title must be between 1 and 120 characters." }
    require(artistName.trim().length in 1..80) { "Artist/producer name must be between 1 and 80 characters." }
    require(audioSourceUri.trim().isNotEmpty()) { "An audio file or valid HTTPS audio link is required." }

    val ref = if (!existingSubmissionId.isNullOrBlank()) {
      db.collection("music_submissions").document(existingSubmissionId)
    } else {
      db.collection("music_submissions").document()
    }
    val path = "music_submissions/${ref.id}"
    try {
      val payload = hashMapOf<String, Any?>(
        "submitterUid" to submitterUid,
        "artistName" to artistName.trim().take(80),
        "producerName" to producerName.trim().take(80),
        "title" to title.trim().take(120),
        "audioSourceUri" to audioSourceUri.trim().take(512),
        "audioFileName" to audioFileName.trim().take(160),
        "audioFileSizeBytes" to audioFileSizeBytes.coerceAtLeast(0L),
        "coverArtUri" to coverArtUri?.takeIf { it.isNotBlank() }?.take(512),
        "genre" to genre,
        "subgenre" to subgenre.trim().take(60),
        "tags" to tags.map { it.trim() }.filter { it.isNotEmpty() }.take(15),
        "mood" to mood,
        "energy" to energy,
        "bpm" to bpm?.coerceIn(30, 320),
        "durationMs" to durationMs.coerceAtLeast(0L),
        "description" to description.trim().take(600),
        "contactInfo" to contactInfo.trim().take(160),
        "personalNonCommercialAllowed" to personalNonCommercialAllowed,
        "commercialAllowed" to commercialAllowed,
        "nerdMotionExportAllowed" to nerdMotionExportAllowed,
        "externalPlatformNotes" to externalPlatformNotes.trim().take(500),
        "attributionRequired" to attributionRequired,
        "attributionText" to attributionText.trim().take(240),
        "ownsOrControlsRights" to true,
        "status" to "RECEIVED",
        "reviewerNotes" to "",
        "updatedAt" to FieldValue.serverTimestamp(),
      ).toMutableMap()
      if (existingSubmissionId.isNullOrBlank()) {
        payload["createdAt"] = FieldValue.serverTimestamp()
      }
      ref.set(payload.filterValues { it != null }, com.google.firebase.firestore.SetOptions.merge()).await()
      lastSubmissionAtMs = now
      ref.id
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.WRITE, path)
      throw e
    }
  }

  suspend fun recordTrackUsage(trackId: String, type: String): Result<Unit> = runCatching {
    val ref = db.collection("music_tracks").document(trackId)
    val field = when (type) {
      "PLAY" -> "playCount"
      "FAVORITE" -> "favoriteCount"
      else -> "usageCount"
    }
    try {
      db.runTransaction { tx ->
        val snap = tx.get(ref)
        if (!snap.exists()) return@runTransaction
        val cur = (snap.getLong(field) ?: 0L).coerceAtLeast(0L)
        tx.update(ref, field, cur + 1L)
      }.await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.UPDATE, "music_tracks/$trackId")
      throw e
    }
  }

  suspend fun reviewMusicSubmission(
    adminUid: String,
    adminEmail: String,
    submission: MusicSubmissionDoc,
    newStatus: String,
    reviewerNotes: String,
    editorsPick: Boolean = false,
    discoveryCollections: List<String> = emptyList(),
  ): Result<Unit> = runCatching {
    val subRef = db.collection("music_submissions").document(submission.documentId)
    val trackId = submission.publishedTrackId?.takeIf { it.isNotBlank() } ?: submission.documentId
    val trackRef = db.collection("music_tracks").document(trackId)
    val auditRef = db.collection("music_audit_logs").document()
    val notifRef = db.collection("users").document(submission.submitterUid)
      .collection("music_notifications").document()

    try {
      db.runBatch { batch ->
        batch.update(
          subRef,
          mapOf(
            "status" to newStatus,
            "reviewerNotes" to reviewerNotes.trim(),
            "publishedTrackId" to if (newStatus == "APPROVED") trackId else submission.publishedTrackId,
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null },
        )

        if (newStatus == "APPROVED") {
          val trackMap = hashMapOf<String, Any?>(
            "title" to submission.title,
            "artistUid" to submission.submitterUid,
            "artistName" to submission.artistName,
            "producerName" to submission.producerName,
            "genre" to submission.genre,
            "subgenre" to submission.subgenre,
            "tags" to submission.tags,
            "mood" to submission.mood,
            "energy" to submission.energy,
            "bpm" to submission.bpm,
            "durationMs" to submission.durationMs,
            "audioUrl" to submission.audioSourceUri,
            "coverArtUrl" to submission.coverArtUri,
            "description" to submission.description,
            "status" to "APPROVED",
            "personalNonCommercialAllowed" to submission.personalNonCommercialAllowed,
            "commercialAllowed" to submission.commercialAllowed,
            "nerdMotionExportAllowed" to submission.nerdMotionExportAllowed,
            "externalPlatformNotes" to submission.externalPlatformNotes,
            "attributionRequired" to submission.attributionRequired,
            "attributionText" to submission.attributionText,
            "editorsPick" to editorsPick,
            "discoveryCollections" to discoveryCollections,
            "playCount" to 0L,
            "usageCount" to 0L,
            "favoriteCount" to 0L,
            "publishedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
          batch.set(trackRef, trackMap, com.google.firebase.firestore.SetOptions.merge())
        } else if (newStatus == "REMOVED" || newStatus == "REJECTED") {
          if (!submission.publishedTrackId.isNullOrBlank()) {
            batch.update(trackRef, "status", newStatus)
          }
        }

        batch.set(
          auditRef,
          mapOf(
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "action" to "REVIEW_SUBMISSION_$newStatus",
            "targetId" to submission.documentId,
            "details" to "${submission.title} -> $newStatus: ${reviewerNotes.take(160)}",
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )

        batch.set(
          notifRef,
          mapOf(
            "recipientUid" to submission.submitterUid,
            "senderUid" to adminUid,
            "type" to "SUBMISSION_STATUS",
            "title" to "Submission Update: ${submission.title}",
            "message" to "Status changed to $newStatus. ${reviewerNotes.trim()}".trim(),
            "trackId" to trackId,
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.WRITE, "music_submissions/${submission.documentId}")
      throw e
    }
  }

  suspend fun adminUpdateTrackAndAudit(
    adminUid: String,
    adminEmail: String,
    trackId: String,
    updates: Map<String, Any?>,
    auditAction: String,
    auditDetails: String,
  ): Result<Unit> = runCatching {
    val trackRef = db.collection("music_tracks").document(trackId)
    val auditRef = db.collection("music_audit_logs").document()
    try {
      db.runBatch { batch ->
        batch.update(trackRef, updates.filterValues { it != null })
        batch.set(
          auditRef,
          mapOf(
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "action" to auditAction,
            "targetId" to trackId,
            "details" to auditDetails.take(200),
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.UPDATE, "music_tracks/$trackId")
      throw e
    }
  }

  suspend fun adminSetArtistModeration(
    adminUid: String,
    adminEmail: String,
    artistUid: String,
    verified: Boolean,
    suspended: Boolean,
  ): Result<Unit> = runCatching {
    val ref = db.collection("music_artist_profiles").document(artistUid)
    val auditRef = db.collection("music_audit_logs").document()
    try {
      db.runBatch { batch ->
        batch.set(
          ref,
          mapOf(
            "uid" to artistUid,
            "verified" to verified,
            "suspended" to suspended,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
          com.google.firebase.firestore.SetOptions.merge(),
        )
        batch.set(
          auditRef,
          mapOf(
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "action" to "ARTIST_MODERATION",
            "targetId" to artistUid,
            "details" to "verified=$verified suspended=$suspended",
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.UPDATE, "music_artist_profiles/$artistUid")
      throw e
    }
  }

  suspend fun submitCopyrightComplaint(
    reporterUid: String,
    claimantName: String,
    claimantEmail: String,
    trackId: String,
    trackTitle: String,
    uploaderUid: String,
    reason: String,
    evidenceDetails: String,
  ): Result<String> = runCatching {
    val now = System.currentTimeMillis()
    if (now - lastComplaintAtMs < 15_000L) {
      throw IllegalStateException("Please wait a moment before sending another report.")
    }
    require(reason.trim().length in 5..1000) { "Please provide at least 5 characters explaining the claim." }
    val compRef = db.collection("copyright_complaints").document()
    try {
      db.runBatch { batch ->
        batch.set(
          compRef,
          mapOf(
            "reporterUid" to reporterUid,
            "claimantName" to claimantName.trim().take(100),
            "claimantEmail" to claimantEmail.trim().take(120),
            "trackId" to trackId,
            "trackTitle" to trackTitle.trim().take(120),
            "uploaderUid" to uploaderUid,
            "reason" to reason.trim().take(1000),
            "evidenceDetails" to evidenceDetails.trim().take(600),
            "supportEmail" to "nerds.team11@gmail.com",
            "status" to "OPEN",
            "resolutionNote" to "",
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        if (uploaderUid.isNotBlank()) {
          val notifRef = db.collection("users").document(uploaderUid)
            .collection("music_notifications").document()
          batch.set(
            notifRef,
            mapOf(
              "recipientUid" to uploaderUid,
              "senderUid" to reporterUid,
              "type" to "COPYRIGHT_COMPLAINT",
              "title" to "Copyright Notice Received: $trackTitle",
              "message" to "A copyright inquiry was filed for '$trackTitle'. Contact nerds.team11@gmail.com to resolve.",
              "trackId" to trackId,
              "read" to false,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }.await()
      lastComplaintAtMs = now
      compRef.id
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.WRITE, "copyright_complaints/${compRef.id}")
      throw e
    }
  }

  suspend fun adminResolveCopyrightComplaint(
    adminUid: String,
    adminEmail: String,
    complaint: CopyrightComplaintDoc,
    takedownTrack: Boolean,
    resolutionNote: String,
  ): Result<Unit> = runCatching {
    val compRef = db.collection("copyright_complaints").document(complaint.documentId)
    val trackRef = db.collection("music_tracks").document(complaint.trackId)
    val auditRef = db.collection("music_audit_logs").document()
    try {
      db.runBatch { batch ->
        batch.update(
          compRef,
          mapOf(
            "status" to if (takedownTrack) "REMOVED_BY_TAKEDOWN" else "RESOLVED",
            "resolutionNote" to resolutionNote.trim().take(400),
          ),
        )
        if (takedownTrack && complaint.trackId.isNotBlank()) {
          batch.update(
            trackRef,
            mapOf(
              "status" to "REMOVED",
              "nerdMotionExportAllowed" to false,
            ),
          )
        }
        if (complaint.uploaderUid.isNotBlank()) {
          val notifRef = db.collection("users").document(complaint.uploaderUid)
            .collection("music_notifications").document()
          batch.set(
            notifRef,
            mapOf(
              "recipientUid" to complaint.uploaderUid,
              "senderUid" to adminUid,
              "type" to "COPYRIGHT_COMPLAINT_RESOLVED",
              "title" to if (takedownTrack) "Track Removed: ${complaint.trackTitle}" else "Copyright Review Closed: ${complaint.trackTitle}",
              "message" to resolutionNote.ifBlank { "Reviewed by Nerd Motion moderation (nerds.team11@gmail.com)." },
              "trackId" to complaint.trackId,
              "read" to false,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.set(
          auditRef,
          mapOf(
            "adminUid" to adminUid,
            "adminEmail" to adminEmail,
            "action" to if (takedownTrack) "TAKEDOWN_TRACK" else "DISMISS_COMPLAINT",
            "targetId" to complaint.trackId,
            "details" to resolutionNote.take(200),
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
      }.await()
    } catch (e: Throwable) {
      handleFirestoreError(e, OperationType.UPDATE, "copyright_complaints/${complaint.documentId}")
      throw e
    }
  }

  suspend fun markMusicNotificationRead(uid: String, notifId: String): Result<Unit> = runCatching {
    db.collection("users").document(uid).collection("music_notifications").document(notifId)
      .update("read", true).await()
  }
}
