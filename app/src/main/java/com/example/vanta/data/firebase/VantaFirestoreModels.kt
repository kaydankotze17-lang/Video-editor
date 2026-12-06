package com.example.vanta.data.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CreatorProfileDoc(
  @DocumentId val documentId: String = "",
  val uid: String = "",
  val handle: String = "",
  val displayName: String = "",
  val bio: String = "",
  val avatarUrl: String? = null,
  val specialties: List<String> = emptyList(),
  val totalExportsCount: Int = 0,
  val totalRemixesReceived: Int = 0,
  val totalPresetsPublished: Int = 0,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityPresetDoc(
  @DocumentId val documentId: String = "",
  val authorUid: String = "",
  val authorHandle: String = "",
  val title: String = "",
  val description: String = "",
  val category: String = "Effect Chain",
  val presetJson: String = "",
  val remixedFromId: String? = null,
  val remixedFromAuthor: String? = null,
  val remixCount: Int = 0,
  val ratingAvg: Double = 0.0,
  val ratingCount: Int = 0,
  val versionNumber: Int = 1,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PresetVersionDoc(
  @DocumentId val documentId: String = "",
  val versionNumber: Int = 1,
  val changelog: String = "",
  val presetJson: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PresetReviewDoc(
  @DocumentId val documentId: String = "",
  val reviewerUid: String = "",
  val reviewerHandle: String = "",
  val rating: Int = 5,
  val comment: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreatorCollectionDoc(
  @DocumentId val documentId: String = "",
  val ownerUid: String = "",
  val ownerHandle: String = "",
  val name: String = "",
  val description: String = "",
  val presetIds: List<String> = emptyList(),
  val isPublic: Boolean = true,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CollaborationProjectDoc(
  @DocumentId val documentId: String = "",
  val ownerUid: String = "",
  val memberUids: List<String> = emptyList(),
  val roleMap: Map<String, String> = emptyMap(),
  val title: String = "",
  val projectJson: String = "",
  val lastEditorUid: String = "",
  val lastEditorHandle: String = "",
  val version: Long = 1L,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CollaborationCommentDoc(
  @DocumentId val documentId: String = "",
  val authorUid: String = "",
  val authorHandle: String = "",
  val timelineTick: Long = 0L,
  val body: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CommunityChallengeDoc(
  @DocumentId val documentId: String = "",
  val creatorUid: String = "",
  val title: String = "",
  val theme: String = "",
  val bpmTarget: Int = 128,
  val entriesCount: Int = 0,
  val status: String = "OPEN",
  val createdAt: Timestamp? = null,
)
