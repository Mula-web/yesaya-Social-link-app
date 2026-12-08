package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.YesayaTeal
import com.example.util.VoicePlayerHelper
import com.example.util.VoiceRecorderHelper
import com.example.util.compressImageUriToBase64
import com.example.util.decodeBase64ImageBitmap
import com.example.util.extractVideoPreviewAndDuration
import com.example.util.formatDuration
import com.example.util.formatTimestamp
import com.example.viewmodel.YesayaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatDetailScreen(
    chat: Chat,
    viewModel: YesayaViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val messagesState by viewModel.activeChatMessagesState.collectAsStateWithLifecycle()

    var draftText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var expandedImageData by remember { mutableStateOf<String?>(null) }

    val recorder = remember(context) { VoiceRecorderHelper(context) }
    val player = remember(context) { VoicePlayerHelper(context) }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            player.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingElapsedMs = 0L
            while (isRecording) {
                delay(250L)
                recordingElapsedMs += 250L
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("video/")) {
                    val (preview, duration) = extractVideoPreviewAndDuration(context, uri)
                    viewModel.sendChatMessage(
                        chat = chat,
                        messageType = "video",
                        text = draftText.ifBlank { "Shared a video (${formatDuration(duration)})" },
                        mediaData = preview,
                        mediaDurationMs = duration
                    )
                    draftText = ""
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
                    }
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && recorder.startRecording()) {
            isRecording = true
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
        androidx.compose.material3.HorizontalDivider(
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
                                    val audioData = msg.mediaData ?: return@MessageBubble
                                    if (playingMessageId == msg.id) {
                                        player.stop()
                                        playingMessageId = null
                                    } else {
                                        playingMessageId = msg.id
                                        player.playBase64Audio(
                                            base64 = audioData,
                                            onCompletion = { playingMessageId = null },
                                            onError = { playingMessageId = null }
                                        )
                                    }
                                },
                                onExpandImage = { img -> expandedImageData = img }
                            )
                        }
                    }
                }
            }
        }

        // Composer Bar
        androidx.compose.material3.HorizontalDivider(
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
                        text = "Recording voice note · ${formatDuration(recordingElapsedMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            isRecording = false
                            val recorded = recorder.stopAndEncode()
                            if (recorded != null) {
                                viewModel.sendChatMessage(
                                    chat = chat,
                                    messageType = "voice",
                                    text = "Voice note",
                                    mediaData = recorded.first,
                                    mediaDurationMs = recorded.second
                                )
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(com.example.ui.theme.yesayaActionBrush())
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
                    IconButton(
                        onClick = {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.testTag("attach_media_button")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach photo or video")
                    }

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it.take(2000) },
                        placeholder = { Text("Message...") },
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
                                .background(com.example.ui.theme.yesayaActionBrush())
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
                                    }
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(com.example.ui.theme.yesayaActionBrush())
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
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    isPlayingVoice: Boolean,
    onToggleVoice: () -> Unit,
    onExpandImage: (String) -> Unit
) {
    val dark = isSystemInDarkTheme()
    val incomingBubbleColor = if (dark) IncomingBubbleDark else IncomingBubbleLight
    val textColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
    val bubbleShape = RoundedCornerShape(
        topStart = 20.dp,
        topEnd = 20.dp,
        bottomStart = if (isMine) 20.dp else 6.dp,
        bottomEnd = if (isMine) 6.dp else 20.dp
    )

    Column(
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape)
                .then(
                    if (isMine) Modifier.background(com.example.ui.theme.yesayaChatBubbleBrush(), bubbleShape)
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
                            Text(text = message.text, color = textColor, style = MaterialTheme.typography.bodyMedium)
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
                            Text(text = message.text, color = textColor, style = MaterialTheme.typography.bodyMedium)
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
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlayingVoice) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlayingVoice) "Stop voice note" else "Play voice note",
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
                                        text = if (isPlayingVoice) "Playing..." else "Voice note",
                                        color = textColor,
                                        style = MaterialTheme.typography.labelLarge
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
                        Text(
                            text = message.text,
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium
                        )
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
