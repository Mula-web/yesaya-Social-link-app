package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.Chat
import com.example.model.ChatMessage
import com.example.model.LinkRequest
import com.example.model.StatusUpdate
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class YesayaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Yesaya.")
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    fun observeMyProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user profile observation" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeDiscoverableUsers(userId: String): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "users"
        emitAll(
            db.collection("users")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyLinkRequests(userId: String): Flow<List<LinkRequest>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "linkRequests"
        emitAll(
            db.collection("linkRequests")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LinkRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyChats(userId: String): Flow<List<Chat>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "chats"
        emitAll(
            db.collection("chats")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeChatMessages(chatId: String, userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeVisibleStatuses(userId: String): Flow<List<StatusUpdate>> = flow {
        val uid = requireUserId()
        require(uid == userId)
        val path = "statuses"
        emitAll(
            db.collection("statuses")
                .whereArrayContains("viewerUids", uid)
                .snapshots()
                .map { snapshot ->
                    val now = System.currentTimeMillis()
                    snapshot.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMs > now }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun checkUsernameAvailable(rawUsername: String, currentUid: String): Result<Boolean> {
        val clean = rawUsername.trim().lowercase()
        if (!clean.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            return Result.success(false)
        }
        val path = "usernames/$clean"
        return try {
            requireUserId()
            val doc = db.collection("usernames").document(clean).get().await()
            val available = !doc.exists() || doc.getString("userId") == currentUid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveProfileAndAccount(
        existingProfile: UserProfile?,
        email: String,
        rawUsername: String,
        displayName: String,
        bio: String,
        photoData: String?,
        interests: List<String>,
        discoverable: Boolean,
        latitude: Double?,
        longitude: Double?,
        locationName: String,
        searchRadiusKm: Int
    ): Result<Unit> {
        val cleanUsername = rawUsername.trim().lowercase()
        val cleanDisplayName = displayName.trim().take(50)
        val cleanBio = bio.trim().take(180)
        val cleanInterests = interests.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(15)
        val cleanInterestsLower = cleanInterests.map { it.lowercase() }
        val cleanLocationName = locationName.trim().take(80)
        val boundedRadius = searchRadiusKm.coerceIn(1, 100)

        return try {
            val uid = requireUserId()
            require(cleanUsername.matches(Regex("^[a-z0-9_]{3,24}$"))) {
                "Username must be 3–24 lowercase letters, numbers, or underscores."
            }
            require(cleanDisplayName.isNotBlank()) { "Display name is required." }

            // Check & reserve username if new or changed
            val oldUsername = existingProfile?.username?.lowercase()
            if (oldUsername != cleanUsername) {
                val usernameRef = db.collection("usernames").document(cleanUsername)
                val existingDoc = usernameRef.get().await()
                if (existingDoc.exists() && existingDoc.getString("userId") != uid) {
                    return Result.failure(IllegalArgumentException("That @username is already taken."))
                }
                if (!existingDoc.exists()) {
                    usernameRef.set(
                        mapOf(
                            "userId" to uid,
                            "username" to cleanUsername,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (!oldUsername.isNullOrBlank()) {
                    try {
                        db.collection("usernames").document(oldUsername).delete().await()
                    } catch (_: Exception) {
                    }
                }
            }

            val profileDocRef = db.collection("users").document(uid)
            if (existingProfile == null) {
                val payload = buildMap<String, Any?> {
                    put("userId", uid)
                    put("username", cleanUsername)
                    put("displayName", cleanDisplayName)
                    put("bio", cleanBio)
                    put("photoData", photoData?.takeIf { it.length <= 300_000 })
                    put("interests", cleanInterests)
                    put("interestsLower", cleanInterestsLower)
                    put("discoverable", discoverable)
                    put("latitude", latitude)
                    put("longitude", longitude)
                    put("locationName", cleanLocationName)
                    put("searchRadiusKm", boundedRadius)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                profileDocRef.set(payload).await()
            } else {
                val updatePayload = buildMap<String, Any?> {
                    put("username", cleanUsername)
                    put("displayName", cleanDisplayName)
                    put("bio", cleanBio)
                    if (!photoData.isNullOrBlank() && photoData.length <= 300_000) {
                        put("photoData", photoData)
                    }
                    put("interests", cleanInterests)
                    put("interestsLower", cleanInterestsLower)
                    put("discoverable", discoverable)
                    if (latitude != null && longitude != null) {
                        put("latitude", latitude)
                        put("longitude", longitude)
                    }
                    put("locationName", cleanLocationName)
                    put("searchRadiusKm", boundedRadius)
                    put("updatedAt", FieldValue.serverTimestamp())
                }.filterValues { it != null }
                profileDocRef.update(updatePayload).await()
            }

            // Store PII email strictly in private subcollection
            val privateRef = db.collection("users").document(uid).collection("private").document("account")
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                privateRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                privateRef.update(
                    mapOf(
                        "email" to email.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateLocationAndRadius(
        latitude: Double?,
        longitude: Double?,
        locationName: String,
        searchRadiusKm: Int
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val payload = buildMap<String, Any?> {
                if (latitude != null && longitude != null) {
                    put("latitude", latitude)
                    put("longitude", longitude)
                }
                put("locationName", locationName.trim().take(80))
                put("searchRadiusKm", searchRadiusKm.coerceIn(1, 100))
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateSearchRadius(searchRadiusKm: Int): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "searchRadiusKm" to searchRadiusKm.coerceIn(1, 100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun sendLinkRequest(
        me: UserProfile,
        target: UserProfile,
        sharedInterests: List<String>,
        introMessage: String
    ): Result<Unit> {
        val cleanIntro = introMessage.trim().take(500)
        val reqId = "${me.userId}_${target.userId}"
        val path = "linkRequests/$reqId"
        return try {
            val uid = requireUserId()
            require(uid == me.userId && uid != target.userId)
            require(cleanIntro.isNotBlank()) { "Intro message cannot be empty." }

            val payload = buildMap<String, Any?> {
                put("fromUserId", me.userId)
                put("toUserId", target.userId)
                put("memberUids", listOf(me.userId, target.userId))
                put("fromUsername", me.username)
                put("fromDisplayName", me.displayName.ifBlank { me.username }.take(50))
                put("fromPhotoData", me.photoData?.takeIf { it.length <= 300_000 })
                put("toUsername", target.username)
                put("toDisplayName", target.displayName.ifBlank { target.username }.take(50))
                put("toPhotoData", target.photoData?.takeIf { it.length <= 300_000 })
                put("sharedInterests", sharedInterests.take(15))
                put("introMessage", cleanIntro)
                put("status", "pending")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            db.collection("linkRequests").document(reqId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToLinkRequest(
        request: LinkRequest,
        accept: Boolean
    ): Result<String?> {
        val path = "linkRequests/${request.id}"
        return try {
            val uid = requireUserId()
            require(uid == request.toUserId) { "Only the recipient can respond to a link request." }

            val newStatus = if (accept) "accepted" else "declined"
            db.collection("linkRequests").document(request.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            var createdChatId: String? = null
            if (accept) {
                val sorted = listOf(request.fromUserId, request.toUserId).sorted()
                val chatId = "dm_${sorted[0]}_${sorted[1]}"
                createdChatId = chatId
                val chatRef = db.collection("chats").document(chatId)
                val existingChat = chatRef.get().await()
                if (!existingChat.exists()) {
                    val memberNames = mapOf(
                        request.fromUserId to request.fromDisplayName,
                        request.toUserId to request.toDisplayName
                    )
                    chatRef.set(
                        mapOf(
                            "type" to "direct",
                            "title" to "",
                            "description" to "",
                            "memberUids" to sorted,
                            "adminUids" to sorted,
                            "memberNames" to memberNames,
                            "lastMessageText" to request.introMessage.take(500),
                            "lastMessageType" to "text",
                            "lastMessageSenderId" to request.fromUserId,
                            "lastMessageAt" to FieldValue.serverTimestamp(),
                            "createdBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()

                    // Seed the intro message into the private chat
                    val msgRef = chatRef.collection("messages").document()
                    msgRef.set(
                        mapOf(
                            "chatId" to chatId,
                            "senderId" to uid,
                            "senderName" to request.toDisplayName,
                            "memberUids" to sorted,
                            "messageType" to "text",
                            "text" to "You are now linked! Shared interests: ${request.sharedInterests.joinToString(", ").ifBlank { "New connection" }}.",
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(createdChatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        me: UserProfile,
        title: String,
        description: String,
        members: List<UserProfile>
    ): Result<String> {
        val cleanTitle = title.trim().take(80)
        val cleanDesc = description.trim().take(200)
        val path = "chats"
        return try {
            val uid = requireUserId()
            require(uid == me.userId)
            require(cleanTitle.isNotBlank()) { "Group name is required." }
            val allMembers = (listOf(me) + members).distinctBy { it.userId }.take(50)
            require(allMembers.size >= 2) { "Select at least one linked person to create a group." }

            val memberUids = allMembers.map { it.userId }
            val memberNames = allMembers.associate { it.userId to it.displayName.ifBlank { it.username } }
            val chatRef = db.collection("chats").document()
            chatRef.set(
                mapOf(
                    "type" to "group",
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "memberUids" to memberUids,
                    "adminUids" to listOf(uid),
                    "memberNames" to memberNames,
                    "lastMessageText" to "${me.displayName} created group \"$cleanTitle\"",
                    "lastMessageType" to "text",
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(chatRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        messageType: String,
        text: String,
        mediaData: String? = null,
        mediaDurationMs: Long? = null
    ): Result<Unit> {
        val cleanText = text.trim().take(2000)
        val path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            require(uid in chat.memberUids) { "Not a member of this chat." }
            require(messageType in listOf("text", "image", "video", "voice"))
            if (messageType == "text") {
                require(cleanText.isNotBlank()) { "Message cannot be empty." }
            }

            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            val payload = buildMap<String, Any?> {
                put("chatId", chat.id)
                put("senderId", uid)
                put("senderName", senderName.ifBlank { "Member" }.take(50))
                put("memberUids", chat.memberUids)
                put("messageType", messageType)
                put("text", cleanText)
                put("mediaData", mediaData?.takeIf { it.length <= 750_000 })
                put("mediaDurationMs", mediaDurationMs?.coerceIn(0L, 600_000L))
                put("createdAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            msgRef.set(payload).await()

            val previewText = when (messageType) {
                "voice" -> "Voice note"
                "image" -> cleanText.ifBlank { "Photo" }
                "video" -> cleanText.ifBlank { "Video" }
                else -> cleanText
            }.take(500)

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageType" to messageType,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun postStatus(
        me: UserProfile,
        linkedUids: List<String>,
        statusType: String,
        text: String,
        bgColorHex: String,
        mediaData: String? = null
    ): Result<Unit> {
        val cleanText = text.trim().take(500)
        val path = "statuses"
        return try {
            val uid = requireUserId()
            require(uid == me.userId)
            val viewers = (listOf(uid) + linkedUids).distinct().take(200)
            val expiresAtMs = System.currentTimeMillis() + 24 * 60 * 60 * 1000L
            val statusRef = db.collection("statuses").document()

            val payload = buildMap<String, Any?> {
                put("userId", uid)
                put("username", me.username)
                put("displayName", me.displayName.ifBlank { me.username }.take(50))
                put("authorPhotoData", me.photoData?.takeIf { it.length <= 300_000 })
                put("viewerUids", viewers)
                put("viewedBy", listOf(uid))
                put("statusType", statusType)
                put("text", cleanText)
                put("bgColorHex", bgColorHex.take(10))
                put("mediaData", mediaData?.takeIf { it.length <= 450_000 })
                put("expiresAtMs", expiresAtMs)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }

            statusRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        val path = "statuses/${status.id}"
        return try {
            val uid = requireUserId()
            if (uid in status.viewedBy) return Result.success(Unit)
            val updated = (status.viewedBy + uid).distinct().take(200)
            db.collection("statuses").document(status.id).update(
                mapOf(
                    "viewedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
