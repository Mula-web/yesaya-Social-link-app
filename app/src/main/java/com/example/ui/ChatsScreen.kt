package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Chat
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.SkumoAiAvatar
import com.example.ui.components.UserAvatar
import com.example.ui.components.YesayaGradientButton
import com.example.ui.components.YesayaWordmark
import com.example.ui.theme.YesayaTeal
import com.example.ui.theme.yesayaActionBrush
import com.example.util.formatTimestamp
import com.example.viewmodel.YesayaViewModel

@Composable
fun ChatsScreen(
    viewModel: YesayaViewModel,
    onOpenChat: (Chat) -> Unit,
    onOpenSkumoAi: () -> Unit,
    onGoToDiscover: () -> Unit,
    modifier: Modifier = Modifier
) {
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val linkedProfiles by viewModel.linkedProfiles.collectAsStateWithLifecycle()
    val discoverableUsersState by viewModel.discoverableUsersState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showCreateGroup by remember { mutableStateOf(false) }

    val usersById = remember(discoverableUsersState) {
        (discoverableUsersState as? UiState.Success)?.data.orEmpty().associateBy { it.userId }
    }
    val activeStatusAuthorIds = remember(statusesState) {
        (statusesState as? UiState.Success)?.data.orEmpty().map { it.userId }.toSet()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateGroup = true },
                containerColor = Color.Transparent,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("create_group_fab")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(yesayaActionBrush())
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = "Create group chat", tint = Color.White)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        YesayaWordmark(subtitle = "Link")
                        Row {
                            IconButton(
                                onClick = {
                                    searchOpen = !searchOpen
                                    if (!searchOpen) searchQuery = ""
                                },
                                modifier = Modifier.testTag("toggle_chat_search_button")
                            ) {
                                Icon(
                                    imageVector = if (searchOpen) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = "Search chats"
                                )
                            }
                            IconButton(
                                onClick = { showCreateGroup = true },
                                modifier = Modifier.testTag("header_new_group_button")
                            ) {
                                Icon(Icons.Default.GroupAdd, contentDescription = "New group")
                            }
                        }
                    }

                    if (searchOpen) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search chats or groups...") },
                            singleLine = true,
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                focusedBorderColor = YesayaTeal.copy(alpha = 0.5f),
                                unfocusedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), thickness = 0.5.dp)

            when (val state = chatsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    val filteredChats = state.data.filter { chat ->
                        if (searchQuery.isBlank()) true
                        else {
                            val title = resolveChatDisplayTitle(chat, viewModel.currentUserId)
                            title.contains(searchQuery, ignoreCase = true) ||
                                chat.lastMessageText.contains(searchQuery, ignoreCase = true)
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Instagram-style Horizontal Links & Notes Tray
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                item {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(66.dp)
                                            .clickable(onClick = onOpenSkumoAi)
                                            .testTag("pinned_skumo_ai_row")
                                    ) {
                                        SkumoAiAvatar(size = 60.dp)
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = "Skumo AI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                items(linkedProfiles, key = { "tray_${it.userId}" }) { contact ->
                                    val matchingChat = state.data.firstOrNull { c ->
                                        c.type == "direct" && contact.userId in c.memberUids
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(66.dp)
                                            .clickable {
                                                if (matchingChat != null) onOpenChat(matchingChat)
                                                else onGoToDiscover()
                                            }
                                    ) {
                                        UserAvatar(
                                            photoData = contact.photoData,
                                            displayName = contact.displayName,
                                            size = 60.dp,
                                            showSpectrumRing = contact.userId in activeStatusAuthorIds || true
                                        )
                                        Spacer(modifier = Modifier.height(5.dp))
                                        Text(
                                            text = contact.displayName.substringBefore(" "),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Skumo AI Banner Card
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .border(1.dp, YesayaTeal.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                                    .clickable(onClick = onOpenSkumoAi)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    SkumoAiAvatar(size = 44.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "Skumo AI",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = YesayaTeal,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = "Ask anything, craft icebreakers or meetup plans",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = "Messages",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }

                        if (filteredChats.isEmpty()) {
                            item {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 32.dp, vertical = 38.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AddComment,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "No private chats yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Discover people who share your interests and link up to start chatting privately.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(18.dp))
                                    YesayaGradientButton(
                                        onClick = onGoToDiscover,
                                        modifier = Modifier.width(210.dp)
                                    ) {
                                        Text("Find Minds Nearby", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            items(filteredChats, key = { it.id }) { chat ->
                                val title = resolveChatDisplayTitle(chat, viewModel.currentUserId)
                                val otherUid = if (chat.type == "direct") {
                                    chat.memberUids.firstOrNull { it != viewModel.currentUserId }
                                } else null
                                val otherPhoto = otherUid?.let { usersById[it]?.photoData }
                                val hasActiveStory = otherUid != null && otherUid in activeStatusAuthorIds

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenChat(chat) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("chat_row_${chat.id}")
                                ) {
                                    UserAvatar(
                                        photoData = otherPhoto,
                                        displayName = title,
                                        size = 56.dp,
                                        isGroup = chat.type == "group",
                                        showSpectrumRing = hasActiveStory
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = formatTimestamp(chat.lastMessageAt?.toDate()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = chat.lastMessageText.ifBlank { "Linked on Yesaya · Say hello!" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            linkedContacts = linkedProfiles,
            onDismiss = { showCreateGroup = false },
            onCreate = { title, desc, members ->
                viewModel.createGroupChat(title, desc, members) { newChatId ->
                    showCreateGroup = false
                    viewModel.openChat(newChatId)
                }
            }
        )
    }
}

fun resolveChatDisplayTitle(chat: Chat, myUid: String): String {
    if (chat.type == "group") return chat.title.ifBlank { "Group Chat" }
    val otherUid = chat.memberUids.firstOrNull { it != myUid }
    return otherUid?.let { chat.memberNames[it] }?.takeIf { it.isNotBlank() } ?: "Linked Chat"
}

@Composable
private fun CreateGroupDialog(
    linkedContacts: List<UserProfile>,
    onDismiss: () -> Unit,
    onCreate: (String, String, List<UserProfile>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Group Chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Group name (e.g. Weekend Chess)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(200) },
                    label = { Text("Topic or description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Add Linked Contacts (${selectedIds.size} selected)",
                    style = MaterialTheme.typography.labelLarge
                )
                if (linkedContacts.isEmpty()) {
                    Text(
                        text = "You don't have any linked contacts yet. Link with people in Discover first!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(modifier = Modifier.height(180.dp)) {
                        items(linkedContacts, key = { it.userId }) { contact ->
                            val checked = contact.userId in selectedIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(contact.userId)
                                        else selectedIds.add(contact.userId)
                                    }
                                    .padding(vertical = 6.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedIds.add(contact.userId)
                                        else selectedIds.remove(contact.userId)
                                    }
                                )
                                UserAvatar(
                                    photoData = contact.photoData,
                                    displayName = contact.displayName,
                                    size = 34.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(contact.displayName, style = MaterialTheme.typography.bodyMedium)
                                    Text("@${contact.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosen = linkedContacts.filter { it.userId in selectedIds }
                    onCreate(title, description, chosen)
                },
                enabled = title.isNotBlank() && selectedIds.isNotEmpty()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
