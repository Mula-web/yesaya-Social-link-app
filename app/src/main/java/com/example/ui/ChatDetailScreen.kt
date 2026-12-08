package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Chat
import com.example.model.ChatMessage
import com.example.model.UiState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.IncomingBubbleDark
import com.example.ui.theme.IncomingBubbleLight
import com.example.ui.theme.YesayaSolarOrange
import com.example.ui.theme.YesayaTeal
import com.example.ui.theme.yesayaActionBrush
import com.example.ui.theme.yesayaChatBubbleBrush
import com.example.util.AudioImportResult
import com.example.util.VoicePlayerHelper
import com.example.util.VoiceRecordResult
import com.example.util.VoiceRecorderHelper
import com.example.util.compressBitmapToBase64
import com.example.util.compressImageUriToBase64
import com.example.util.decodeBase64ImageBitmap
import com.example.util.extractVideoPreviewAndDuration
import com.example.util.extractWebLinks
import com.example.util.formatDuration
import com.example.util.formatTimestamp
import com.example.util.normalizeWebUrl
import com.example.util.readAudioUriToBase64
import com.example.viewmodel.YesayaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MAX_VOICE_MS = 45_000L

@Composable
fun ChatDetailScreen(
    chat: Chat,
    viewModel: YesayaViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val messagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()

    var draftText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var isProcessingMedia by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var expandedImageData by remember { mutableStateOf<String?>(null) }
    var expandedVideoMessage by remember { mutableStateOf<ChatMessage?>(null) }

    val recorder = remember(context) { VoiceRecorderHelper(context) }
    val player = remember(context) { VoicePlayerHelper(context) }
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            player.stop()
        }
    }

    fun finishAndSendRecording() {
        isRecording = false
        when (val result = recorder.stopAndEncode()) {
            is VoiceRecordResult.Success -> {
                viewModel.sendChatMessage(
                    chat = chat,
                    messageType = "voice",
                    text = "Voice note",
                    mediaData = result.base64,
                    mediaDurationMs = result.durationMs
                )
            }
            VoiceRecordResult.TooShort -> {
                viewModel.showMessage("Voice note too short — record for at least 1 second.")
            }
            VoiceRecordResult.TooLarge -> {
                viewModel.showMessage("Voice note exceeded max limit (45s).")
            }
            is VoiceRecordResult.Failed -> {
                viewModel.showMessage(result.reason)
            }
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingElapsedMs = 0L
            while (isRecording) {
                delay(250L)
                recordingElapsedMs += 250L
                if (recordingElapsedMs >= MAX_VOICE_MS - 500L) {
                    finishAndSendRecording()
                    break
                }
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                val mime = context.contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("video/")) {
                    val (preview, duration) = extractVideoPreviewAndDuration(context, uri)
                    if (preview != null || duration > 0L) {
                        viewModel.sendChatMessage(
                            chat = chat,
                            messageType = "video",
                            text = draftText.ifBlank { "Shared a video (${formatDuration(duration)})" },
                            mediaData = preview,
                            mediaDurationMs = duration
                        )
                        draftText = ""
                    } else {
                        viewModel.showMessage("Could not read that video. Try another clip.")
                    }
                } else {
                    val encoded = compressImageUriToBase64(context, uri, maxDimension = 640, maxChars = 420_000)
                    if (encoded != null) {
                        viewModel.sendChatMessage(
                            chat = chat,
                            messageType = "image",
                            text = draftText,
                            mediaData = encoded
                        )
                        draftText = ""
                    } else {
                        viewModel.showMessage("Could not process that photo. Try another image.")
                    }
                }
                isProcessingMedia = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                isProcessingMedia = true
                val encoded = compressBitmapToBase64(bitmap, maxDimension = 640, maxChars = 420_000)
                if (encoded != null) {
                    viewModel.sendChatMessage(
                        chat = chat,
                        messageType = "image",
                        text = draftText,
                        mediaData = encoded
                    )
                    draftText = ""
                } else {
                    viewModel.showMessage("Could not prepare camera photo.")
                }
                isProcessingMedia = false
            }
        }
    }

    val audioFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessingMedia = true
                when (val imported = readAudioUriToBase64(context, uri)) {
                    is AudioImportResult.Success -> {
                        viewModel.sendChatMessage(
                            chat = chat,
                            messageType = "voice",
                            text = imported.displayName,
                            mediaData = imported.base64,
                            mediaDurationMs = imported.durationMs
                        )
                    }
                    AudioImportResult.TooLarge -> {
                        viewModel.showMessage("Audio file too large — choose a clip under 500 KB.")
                    }
                    is AudioImportResult.Failed -> {
                        viewModel.showMessage(imported.reason)
                    }
                }
                isProcessingMedia = false
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (recorder.startRecording()) {
                isRecording = true
            } else {
                viewModel.showMessage("Microphone unavailable right now. Try again.")
            }
        } else {
            viewModel.showMessage("Microphone permission is needed to record voice notes.")
        }
    }

    val chatTitle = remember(chat, viewModel.currentUserId) {
        resolveChatDisplayTitle(chat, viewModel.currentUserId)
    }

    val messageList = (messagesState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(messageList.size) {
        if (messageList.isNotEmpty()) {
            listState.animateScrollToItem(messageList.size - 1)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Chat Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats")
                    }
                    UserAvatar(
                        photoData = null,
                        displayName = chatTitle,
                        size = 42.dp,
                        isGroup = chat.type == "group",
                        showSpectrumRing = true
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chatTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = YesayaTeal,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (chat.type == "group") {
                                    "${chat.memberUids.size} members · Private group"
                                } else {
                                    "Linked · Visible only to you two"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                thickness = 0.5.dp
            )

            // Messages List
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val state = messagesState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    is UiState.Error -> {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.align(Alignment.Center).padding(24.dp)
                        )
                    }
                    is UiState.Success -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.data, key = { it.id }) { msg ->
                                val isMine = msg.senderId == viewModel.currentUserId
                                MessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    showSenderName = chat.type == "group" && !isMine,
                                    isPlayingVoice = playingMessageId == msg.id,
                                    onToggleVoice = {
                                        val audioData = msg.mediaData
                                        if (audioData.isNullOrBlank()) {
                                            viewModel.showMessage("Audio data unavailable for this message.")
                                            return@MessageBubble
                                        }
                                        if (playingMessageId == msg.id) {
                                            player.stop()
                                            playingMessageId = null
                                        } else {
                                            playingMessageId = msg.id
                                            player.playBase64Audio(
                                                base64 = audioData,
                                                onCompletion = { playingMessageId = null },
                                                onError = { err ->
                                                    playingMessageId = null
                                                    viewModel.showMessage(err)
                                                }
                                            )
                                        }
                                    },
                                    onExpandImage = { img -> expandedImageData = img },
                                    onExpandVideo = { videoMsg -> expandedVideoMessage = videoMsg },
                                    onOpenLink = { url ->
                                        try {
                                            uriHandler.openUri(url)
                                        } catch (_: Exception) {
                                            viewModel.showMessage("Could not open link: $url")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (isProcessingMedia) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(vertical = 6.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Preparing media...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Composer Bar
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                thickness = 0.5.dp
            )
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isRecording) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        IconButton(onClick = {
                            recorder.stopAndDiscard()
                            isRecording = false
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel voice note", tint = MaterialTheme.colorScheme.error)
                        }
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Recording · ${formatDuration(recordingElapsedMs)} / 0:45",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { finishAndSendRecording() },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(yesayaActionBrush())
                                .testTag("send_voice_note_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice note", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { showAttachMenu = true },
                                enabled = !isProcessingMedia,
                                modifier = Modifier.testTag("attach_media_button")
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = "Attach media or link")
                            }
                            DropdownMenu(
                                expanded = showAttachMenu,
                                onDismissRequest = { showAttachMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Photo or Video") },
                                    leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Take Photo") },
                                    leadingIcon = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        try {
                                            cameraLauncher.launch(null)
                                        } catch (_: Exception) {
                                            viewModel.showMessage("No camera app available on this device.")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Audio File (under 500 KB)") },
                                    leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        audioFilePicker.launch(arrayOf("audio/*"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share a Link") },
                                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                                    onClick = {
                                        showAttachMenu = false
                                        showLinkDialog = true
                                    }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it.take(2000) },
                            placeholder = { Text("Message, link, or caption...") },
                            maxLines = 4,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        if (draftText.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val textToSend = draftText
                                    draftText = ""
                                    viewModel.sendChatMessage(chat, "text", textToSend)
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(yesayaActionBrush())
                                    .testTag("send_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = Color.White
                                )
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        if (recorder.startRecording()) {
                                            isRecording = true
                                        } else {
                                            viewModel.showMessage("Microphone unavailable right now. Try again.")
                                        }
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(yesayaActionBrush())
                                    .testTag("record_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Record voice note",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLinkDialog) {
        ShareLinkDialog(
            initialText = draftText,
            onDismiss = { showLinkDialog = false },
            onSendLink = { fullText ->
                draftText = ""
                showLinkDialog = false
                viewModel.sendChatMessage(chat, "text", fullText)
            }
        )
    }

    expandedImageData?.let { imgData ->
        val bmp = remember(imgData) { decodeBase64ImageBitmap(imgData) }
        if (bmp != null) {
            Dialog(onDismissRequest = { expandedImageData = null }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .clickable { expandedImageData = null }
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Full photo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().padding(8.dp)
                    )
                }
            }
        }
    }

    expandedVideoMessage?.let { videoMsg ->
        val bmp = remember(videoMsg.mediaData) { decodeBase64ImageBitmap(videoMsg.mediaData) }
        AlertDialog(
            onDismissRequest = { expandedVideoMessage = null },
            title = { Text("Video Clip (${formatDuration(videoMsg.mediaDurationMs)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black)
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Video frame",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Videocam,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                    if (videoMsg.text.isNotBlank()) {
                        LinkifiedChatText(
                            text = videoMsg.text,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            linkColor = YesayaSolarOrange,
                            onOpenLink = { url ->
                                try {
                                    uriHandler.openUri(url)
                                } catch (_: Exception) {
                                    viewModel.showMessage("Could not open link: $url")
                                }
                            }
                        )
                    }
                    Text(
                        text = "Preview snapshot shared privately in chat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { expandedVideoMessage = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ShareLinkDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onSendLink: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf(if (extractWebLinks(initialText).isNotEmpty()) initialText.trim() else "") }
    var noteInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share a Link") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it.take(500) },
                    label = { Text("Website or link (e.g. yesaya.app)") },
                    leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("share_link_url_input")
                )
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it.take(300) },
                    label = { Text("Optional note") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalized = normalizeWebUrl(urlInput)
                    val combined = if (noteInput.isBlank()) normalized else "${noteInput.trim()}\n$normalized"
                    onSendLink(combined)
                },
                enabled = urlInput.trim().contains(".") && !urlInput.trim().contains(" "),
                modifier = Modifier.testTag("confirm_share_link_button")
            ) {
                Text("Send Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    isPlayingVoice: Boolean,
    onToggleVoice: () -> Unit,
    onExpandImage: (String) -> Unit,
    onExpandVideo: (ChatMessage) -> Unit,
    onOpenLink: (String) -> Unit
) {
    val dark = isSystemInDarkTheme()
    val incomingBubbleColor = if (dark) IncomingBubbleDark else IncomingBubbleLight
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val linkColor = if (isMine) Color(0xFFFFF59D) else YesayaSolarOrange
    val metaColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )

    val detectedLinks = remember(message.text) { extractWebLinks(message.text) }

    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape)
                .then(
                    if (isMine) Modifier.background(yesayaChatBubbleBrush(), bubbleShape)
                    else Modifier.background(incomingBubbleColor, bubbleShape)
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (showSenderName) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = YesayaTeal
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }

                when (message.messageType) {
                    "image" -> {
                        val bmp = remember(message.mediaData) { decodeBase64ImageBitmap(message.mediaData) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { message.mediaData?.let(onExpandImage) }
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (message.text.isNotBlank()) {
                            LinkifiedChatText(
                                text = message.text,
                                textColor = textColor,
                                linkColor = linkColor,
                                onOpenLink = onOpenLink
                            )
                        }
                    }

                    "video" -> {
                        val thumb = remember(message.mediaData) { decodeBase64ImageBitmap(message.mediaData) }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.75f))
                                .clickable { onExpandVideo(message) }
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = "Video preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.matchParentSize()
                                )
                            }
                            Surface(
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = formatDuration(message.mediaDurationMs),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            LinkifiedChatText(
                                text = message.text,
                                textColor = textColor,
                                linkColor = linkColor,
                                onOpenLink = onOpenLink
                            )
                        }
                    }

                    "voice" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable(onClick = onToggleVoice)
                                .padding(vertical = 4.dp)
                        ) {
                            Surface(
                                color = if (isMine) Color.White.copy(alpha = 0.2f) else YesayaTeal.copy(alpha = 0.15f),
                                shape = CircleShape,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlayingVoice) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlayingVoice) "Stop audio" else "Play audio",
                                        tint = if (isMine) Color.White else YesayaTeal
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = textColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isPlayingVoice) "Playing..." else message.text.ifBlank { "Voice note" },
                                        color = textColor,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatDuration(message.mediaDurationMs),
                                    color = metaColor,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }

                    else -> {
                        LinkifiedChatText(
                            text = message.text,
                            textColor = textColor,
                            linkColor = linkColor,
                            onOpenLink = onOpenLink
                        )
                    }
                }

                if (detectedLinks.isNotEmpty() && message.messageType != "voice") {
                    val primaryLink = detectedLinks.first()
                    val hostLabel = remember(primaryLink.normalizedUrl) {
                        try {
                            Uri.parse(primaryLink.normalizedUrl).host?.removePrefix("www.")
                                ?: primaryLink.displayText
                        } catch (_: Exception) {
                            primaryLink.displayText
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = if (isMine) Color.White.copy(alpha = 0.18f) else YesayaSolarOrange.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenLink(primaryLink.normalizedUrl) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = null,
                                tint = linkColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = hostLabel,
                                color = textColor,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open link",
                                tint = linkColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatTimestamp(message.createdAt?.toDate()),
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun LinkifiedChatText(
    text: String,
    textColor: Color,
    linkColor: Color,
    onOpenLink: (String) -> Unit
) {
    val links = remember(text) { extractWebLinks(text) }
    if (links.isEmpty()) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    val annotated = remember(text, links, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            for (link in links) {
                if (link.start > cursor && link.start <= text.length) {
                    append(text.substring(cursor, link.start))
                }
                val endIdx = link.end.coerceAtMost(text.length)
                if (link.start < endIdx) {
                    withLink(
                        LinkAnnotation.Url(
                            url = link.normalizedUrl,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    fontWeight = FontWeight.SemiBold,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = {
                                onOpenLink(link.normalizedUrl)
                            }
                        )
                    ) {
                        append(text.substring(link.start, endIdx))
                    }
                }
                cursor = endIdx
            }
            if (cursor < text.length) {
                append(text.substring(cursor))
            }
        }
    }

    Text(
        text = annotated,
        color = textColor,
        style = MaterialTheme.typography.bodyMedium
    )
}
