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

@Keep
@IgnoreExtraProperties
data class MusicArtistProfileDoc(
  @DocumentId val documentId: String = "",
  val uid: String = "",
  val artistName: String = "",
  val bio: String = "",
  val avatarUrl: String? = null,
  val socialLinks: List<String> = emptyList(),
  val genres: List<String> = emptyList(),
  val verified: Boolean = false,
  val suspended: Boolean = false,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MusicTrackDoc(
  @DocumentId val documentId: String = "",
  val title: String = "",
  val artistUid: String = "",
  val artistName: String = "",
  val producerName: String = "",
  val genre: String = "Other",
  val subgenre: String = "",
  val tags: List<String> = emptyList(),
  val mood: String = "All Moods",
  val energy: String = "Medium",
  val bpm: Int? = null,
  val durationMs: Long = 0L,
  val audioUrl: String = "",
  val coverArtUrl: String? = null,
  val description: String = "",
  val status: String = "APPROVED",
  val personalNonCommercialAllowed: Boolean = true,
  val commercialAllowed: Boolean = false,
  val nerdMotionExportAllowed: Boolean = true,
  val externalPlatformNotes: String = "",
  val attributionRequired: Boolean = true,
  val attributionText: String = "",
  val licenceSummary: String = "",
  val editorsPick: Boolean = false,
  val discoveryCollections: List<String> = emptyList(),
  val playCount: Long = 0L,
  val usageCount: Long = 0L,
  val favoriteCount: Long = 0L,
  val expiresAtEpochMs: Long? = null,
  val publishedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MusicSubmissionDoc(
  @DocumentId val documentId: String = "",
  val submitterUid: String = "",
  val artistName: String = "",
  val producerName: String = "",
  val title: String = "",
  val audioSourceUri: String = "",
  val audioFileName: String = "",
  val audioFileSizeBytes: Long = 0L,
  val coverArtUri: String? = null,
  val genre: String = "Other",
  val subgenre: String = "",
  val tags: List<String> = emptyList(),
  val mood: String = "All Moods",
  val energy: String = "Medium",
  val bpm: Int? = null,
  val durationMs: Long = 0L,
  val description: String = "",
  val contactInfo: String = "",
  val personalNonCommercialAllowed: Boolean = true,
  val commercialAllowed: Boolean = false,
  val nerdMotionExportAllowed: Boolean = true,
  val externalPlatformNotes: String = "",
  val attributionRequired: Boolean = true,
  val attributionText: String = "",
  val ownsOrControlsRights: Boolean = false,
  val status: String = "RECEIVED",
  val reviewerNotes: String = "",
  val publishedTrackId: String? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CopyrightComplaintDoc(
  @DocumentId val documentId: String = "",
  val reporterUid: String = "",
  val claimantName: String = "",
  val claimantEmail: String = "",
  val trackId: String = "",
  val trackTitle: String = "",
  val uploaderUid: String = "",
  val reason: String = "",
  val evidenceDetails: String = "",
  val supportEmail: String = "nerds.team11@gmail.com",
  val status: String = "OPEN",
  val resolutionNote: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MusicAuditLogDoc(
  @DocumentId val documentId: String = "",
  val adminUid: String = "",
  val adminEmail: String = "",
  val action: String = "",
  val targetId: String = "",
  val details: String = "",
  val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MusicNotificationDoc(
  @DocumentId val documentId: String = "",
  val recipientUid: String = "",
  val senderUid: String = "",
  val type: String = "",
  val title: String = "",
  val message: String = "",
  val trackId: String? = null,
  val read: Boolean = false,
  val createdAt: Timestamp? = null,
)

