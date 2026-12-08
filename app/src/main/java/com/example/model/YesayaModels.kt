package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoData: String? = null,
    val interests: List<String> = emptyList(),
    val interestsLower: List<String> = emptyList(),
    val discoverable: Boolean = true,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String = "",
    val searchRadiusKm: Int = 10,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LinkRequest(
    @DocumentId val id: String = "",
    val fromUserId: String = "",
    val toUserId: String = "",
    val memberUids: List<String> = emptyList(),
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromPhotoData: String? = null,
    val toUsername: String = "",
    val toDisplayName: String = "",
    val toPhotoData: String? = null,
    val sharedInterests: List<String> = emptyList(),
    val introMessage: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Chat(
    @DocumentId val id: String = "",
    val type: String = "direct",
    val title: String = "",
    val description: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = "none",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val messageType: String = "text",
    val text: String = "",
    val mediaData: String? = null,
    val mediaDurationMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val authorPhotoData: String? = null,
    val viewerUids: List<String> = emptyList(),
    val viewedBy: List<String> = emptyList(),
    val statusType: String = "text",
    val text: String = "",
    val bgColorHex: String = "#FF5C28",
    val mediaData: String? = null,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DiscoverCandidate(
    val profile: UserProfile,
    val sharedInterests: List<String>,
    val distanceKm: Double?,
    val linkStatus: String // "none", "pending_outgoing", "pending_incoming", "linked"
)

data class SkumoAiMessage(
    val id: String,
    val role: String, // "user" or "model"
    val text: String,
    val streaming: Boolean = false
)

val PRESET_INTERESTS = listOf(
    "Football",
    "Chess",
    "Startups",
    "Music",
    "Photography",
    "Fitness",
    "Coding",
    "Hiking",
    "Gaming",
    "Reading",
    "Cooking",
    "Travel",
    "Design",
    "Cinema"
)

val STATUS_BG_COLORS = listOf(
    "#FF5C28",
    "#E67E00",
    "#141414",
    "#D9385A",
    "#3E2723",
    "#0D9488"
)
