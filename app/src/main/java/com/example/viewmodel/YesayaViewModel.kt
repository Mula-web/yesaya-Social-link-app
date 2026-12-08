package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SkumoAiRepository
import com.example.data.YesayaRepository
import com.example.model.Chat
import com.example.model.ChatMessage
import com.example.model.DiscoverCandidate
import com.example.model.LinkRequest
import com.example.model.SkumoAiMessage
import com.example.model.StatusUpdate
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.util.haversineKm
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "YesayaVM"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class YesayaViewModel(
    private val repository: YesayaRepository,
    private val aiRepository: SkumoAiRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserDefaultName: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val myProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeMyProfile(currentUserId).toUiState("profile")

    val discoverableUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeDiscoverableUsers(currentUserId).toUiState("discoverable users")

    val linkRequestsState: StateFlow<UiState<List<LinkRequest>>> =
        repository.observeMyLinkRequests(currentUserId).toUiState("link requests")

    val chatsState: StateFlow<UiState<List<Chat>>> =
        repository.observeMyChats(currentUserId).toUiState("chats")

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeVisibleStatuses(currentUserId).toUiState("statuses")

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val activeChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeChatId.flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeChatMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _discoverQuery = MutableStateFlow("")
    val discoverQuery: StateFlow<String> = _discoverQuery.asStateFlow()

    private val _selectedRadiusKm = MutableStateFlow(10)
    val selectedRadiusKm: StateFlow<Int> = _selectedRadiusKm.asStateFlow()

    private var radiusSyncedFromProfile = false

    private val _searchAnywhere = MutableStateFlow(false)
    val searchAnywhere: StateFlow<Boolean> = _searchAnywhere.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _usernameAvailable = MutableStateFlow<Boolean?>(null)
    val usernameAvailable: StateFlow<Boolean?> = _usernameAvailable.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            myProfileState.collect { state ->
                val profile = (state as? UiState.Success)?.data
                if (profile != null && !radiusSyncedFromProfile) {
                    radiusSyncedFromProfile = true
                    _selectedRadiusKm.value = profile.searchRadiusKm.coerceIn(1, 100)
                }
            }
        }
    }

    // Skumo AI State
    private val _aiMessages = MutableStateFlow(
        listOf(
            SkumoAiMessage(
                id = "welcome",
                role = "model",
                text = "Hi! I'm Skumo AI inside Yesaya. Ask me any general question, brainstorm shared-interest icebreakers, or plan meetups with your links."
            )
        )
    )
    val aiMessages: StateFlow<List<SkumoAiMessage>> = _aiMessages.asStateFlow()

    private val _aiLoading = MutableStateFlow(false)
    val aiLoading: StateFlow<Boolean> = _aiLoading.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    val discoverCandidates: StateFlow<List<DiscoverCandidate>> = combine(
        myProfileState,
        discoverableUsersState,
        linkRequestsState,
        _discoverQuery,
        combine(_selectedRadiusKm, _searchAnywhere) { r, any -> r to any }
    ) { myState, usersState, reqState, query, (radiusKm, anywhere) ->
        val me = (myState as? UiState.Success)?.data
        val allUsers = (usersState as? UiState.Success)?.data.orEmpty()
        val requests = (reqState as? UiState.Success)?.data.orEmpty()
        val trimmedQuery = query.trim().lowercase().removePrefix("@")
        val isUsernameLookup = query.trim().startsWith("@")

        val myInterestsLower = me?.interestsLower.orEmpty().toSet()

        allUsers.mapNotNull { candidate ->
            val distanceKm = if (me?.latitude != null && me.longitude != null &&
                candidate.latitude != null && candidate.longitude != null
            ) {
                haversineKm(me.latitude, me.longitude, candidate.latitude, candidate.longitude)
            } else {
                null
            }

            // Radius filter (bypassed when searching exact @username or Anywhere is toggled on)
            if (!anywhere && !isUsernameLookup && distanceKm != null && distanceKm > radiusKm) {
                return@mapNotNull null
            }

            val shared = candidate.interests.filter { interest ->
                interest.lowercase() in myInterestsLower
            }

            // Query filter: match username, displayName, interests, or location
            if (trimmedQuery.isNotBlank()) {
                val matchesQuery = candidate.username.lowercase().contains(trimmedQuery) ||
                    candidate.displayName.lowercase().contains(trimmedQuery) ||
                    candidate.locationName.lowercase().contains(trimmedQuery) ||
                    candidate.interestsLower.any { it.contains(trimmedQuery) }
                if (!matchesQuery) return@mapNotNull null
            }

            val relevantReq = requests.firstOrNull { req ->
                (req.fromUserId == currentUserId && req.toUserId == candidate.userId) ||
                    (req.toUserId == currentUserId && req.fromUserId == candidate.userId)
            }
            val linkStatus = when {
                relevantReq?.status == "accepted" -> "linked"
                relevantReq?.status == "pending" && relevantReq.fromUserId == currentUserId -> "pending_outgoing"
                relevantReq?.status == "pending" && relevantReq.toUserId == currentUserId -> "pending_incoming"
                else -> "none"
            }

            DiscoverCandidate(
                profile = candidate,
                sharedInterests = shared,
                distanceKm = distanceKm,
                linkStatus = linkStatus
            )
        }.sortedWith(
            compareByDescending<DiscoverCandidate> { it.sharedInterests.size }
                .thenBy { it.distanceKm ?: Double.MAX_VALUE }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    val linkedProfiles: StateFlow<List<UserProfile>> = combine(
        discoverableUsersState,
        linkRequestsState
    ) { usersState, reqState ->
        val allUsers = (usersState as? UiState.Success)?.data.orEmpty().associateBy { it.userId }
        val accepted = (reqState as? UiState.Success)?.data.orEmpty().filter { it.status == "accepted" }
        accepted.mapNotNull { req ->
            val otherUid = if (req.fromUserId == currentUserId) req.toUserId else req.fromUserId
            allUsers[otherUid] ?: UserProfile(
                userId = otherUid,
                username = if (req.fromUserId == currentUserId) req.toUsername else req.fromUsername,
                displayName = if (req.fromUserId == currentUserId) req.toDisplayName else req.fromDisplayName,
                photoData = if (req.fromUserId == currentUserId) req.toPhotoData else req.fromPhotoData
            )
        }.distinctBy { it.userId }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = emptyList()
    )

    fun setDiscoverQuery(query: String) {
        _discoverQuery.value = query
    }

    fun setSelectedRadiusKm(km: Int) {
        _selectedRadiusKm.value = km.coerceIn(1, 100)
    }

    fun saveSearchRadius(km: Int) {
        val bounded = km.coerceIn(1, 100)
        _selectedRadiusKm.value = bounded
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        if (me.searchRadiusKm == bounded) return
        viewModelScope.launch {
            repository.updateSearchRadius(bounded)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save search radius.")
                }
        }
    }

    fun setSearchAnywhere(anywhere: Boolean) {
        _searchAnywhere.value = anywhere
    }

    fun showMessage(message: String) {
        if (message.isNotBlank()) {
            _snackbarEvents.tryEmit(message)
        }
    }

    fun openChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun checkUsername(username: String) {
        val clean = username.trim().lowercase()
        if (!clean.matches(Regex("^[a-z0-9_]{3,24}$"))) {
            _usernameAvailable.value = false
            return
        }
        viewModelScope.launch {
            repository.checkUsernameAvailable(clean, currentUserId)
                .onSuccess { _usernameAvailable.value = it }
                .onFailure { _usernameAvailable.value = null }
        }
    }

    fun saveProfile(
        username: String,
        displayName: String,
        bio: String,
        photoData: String?,
        interests: List<String>,
        discoverable: Boolean,
        latitude: Double?,
        longitude: Double?,
        locationName: String,
        searchRadiusKm: Int,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val existing = (myProfileState.value as? UiState.Success)?.data
            val result = repository.saveProfileAndAccount(
                existingProfile = existing,
                email = currentUserEmail,
                rawUsername = username,
                displayName = displayName,
                bio = bio,
                photoData = photoData ?: existing?.photoData,
                interests = interests,
                discoverable = discoverable,
                latitude = latitude ?: existing?.latitude,
                longitude = longitude ?: existing?.longitude,
                locationName = locationName,
                searchRadiusKm = searchRadiusKm
            )
            _isSaving.value = false
            result.onSuccess {
                _selectedRadiusKm.value = searchRadiusKm
                _snackbarEvents.tryEmit("Profile saved!")
                onSaved()
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to save profile.")
            }
        }
    }

    fun updateMyLocation(latitude: Double?, longitude: Double?, locationName: String) {
        viewModelScope.launch {
            repository.updateLocationAndRadius(
                latitude = latitude,
                longitude = longitude,
                locationName = locationName,
                searchRadiusKm = _selectedRadiusKm.value
            ).onSuccess {
                _snackbarEvents.tryEmit("Location updated to $locationName")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to update location.")
            }
        }
    }

    fun sendLinkRequest(target: UserProfile, sharedInterests: List<String>, introMessage: String) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repository.sendLinkRequest(me, target, sharedInterests, introMessage)
                .onSuccess {
                    _snackbarEvents.tryEmit("Link request sent to @${target.username}!")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not send link request.")
                }
            _isSaving.value = false
        }
    }

    fun respondToLinkRequest(request: LinkRequest, accept: Boolean, onLinkedChatReady: (String) -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            repository.respondToLinkRequest(request, accept)
                .onSuccess { chatId ->
                    if (accept && chatId != null) {
                        _snackbarEvents.tryEmit("Linked with @${request.fromUsername}!")
                        onLinkedChatReady(chatId)
                    } else {
                        _snackbarEvents.tryEmit("Request declined.")
                    }
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Action failed.")
                }
            _isSaving.value = false
        }
    }

    fun createGroupChat(
        title: String,
        description: String,
        selectedMembers: List<UserProfile>,
        onCreated: (String) -> Unit
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repository.createGroupChat(me, title, description, selectedMembers)
                .onSuccess { chatId ->
                    _snackbarEvents.tryEmit("Group \"$title\" created!")
                    onCreated(chatId)
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not create group.")
                }
            _isSaving.value = false
        }
    }

    fun sendChatMessage(
        chat: Chat,
        messageType: String,
        text: String,
        mediaData: String? = null,
        mediaDurationMs: Long? = null
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data
        val senderName = me?.displayName?.ifBlank { me.username } ?: currentUserDefaultName.ifBlank { "Member" }
        viewModelScope.launch {
            repository.sendMessage(chat, senderName, messageType, text, mediaData, mediaDurationMs)
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to send message.")
                }
        }
    }

    fun postStatus(
        statusType: String,
        text: String,
        bgColorHex: String,
        mediaData: String? = null
    ) {
        val me = (myProfileState.value as? UiState.Success)?.data ?: return
        val linkedUids = linkedProfiles.value.map { it.userId }
        viewModelScope.launch {
            _isSaving.value = true
            repository.postStatus(me, linkedUids, statusType, text, bgColorHex, mediaData)
                .onSuccess {
                    _snackbarEvents.tryEmit("Status posted (visible to links for 24h)")
                }
                .onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Failed to post status.")
                }
            _isSaving.value = false
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (currentUserId in status.viewedBy) return
        viewModelScope.launch {
            repository.markStatusViewed(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess { _snackbarEvents.tryEmit("Status deleted.") }
                .onFailure { err -> _snackbarEvents.tryEmit(err.localizedMessage ?: "Delete failed.") }
        }
    }

    fun askSkumoAi(promptText: String) {
        val cleanPrompt = promptText.trim()
        if (cleanPrompt.isBlank() || _aiLoading.value) return

        val historySnapshot = _aiMessages.value
            .filter { it.id != "welcome" && !it.streaming && it.text.isNotBlank() }
            .map { msg -> content(msg.role) { text(msg.text) } }

        val userMsg = SkumoAiMessage(
            id = "u_${System.currentTimeMillis()}",
            role = "user",
            text = cleanPrompt
        )
        val botMsgId = "m_${System.currentTimeMillis()}"
        val botPlaceholder = SkumoAiMessage(
            id = botMsgId,
            role = "model",
            text = "",
            streaming = true
        )

        _aiError.value = null
        _aiLoading.value = true
        _aiMessages.value = _aiMessages.value + userMsg + botPlaceholder

        viewModelScope.launch {
            try {
                aiRepository.streamReply(historySnapshot, cleanPrompt).collect { partial ->
                    _aiMessages.value = _aiMessages.value.map { msg ->
                        if (msg.id == botMsgId) msg.copy(text = partial, streaming = true) else msg
                    }
                }
                _aiMessages.value = _aiMessages.value.map { msg ->
                    if (msg.id == botMsgId) msg.copy(streaming = false) else msg
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Skumo AI timed out", e)
                _aiMessages.value = _aiMessages.value.filterNot { it.id == botMsgId && it.text.isBlank() }
                _aiError.value = "Skumo AI timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Skumo AI failed", e)
                _aiMessages.value = _aiMessages.value.filterNot { it.id == botMsgId && it.text.isBlank() }
                _aiError.value = e.localizedMessage ?: "Skumo AI could not respond right now."
            } finally {
                _aiLoading.value = false
            }
        }
    }

    fun clearSkumoAiChat() {
        _aiError.value = null
        _aiMessages.value = listOf(
            SkumoAiMessage(
                id = "welcome",
                role = "model",
                text = "Fresh conversation started. Ask Skumo AI anything!"
            )
        )
    }
}
