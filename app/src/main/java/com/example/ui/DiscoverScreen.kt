package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.DiscoverCandidate
import com.example.model.LinkRequest
import com.example.model.PRESET_INTERESTS
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.components.InterestPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.YesayaLinkedGreen
import com.example.ui.theme.YesayaTeal
import com.example.ui.theme.yesayaActionBrush
import com.example.util.fetchCoarseLocation
import com.example.util.formatDistanceKm
import com.example.viewmodel.YesayaViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiscoverScreen(
    viewModel: YesayaViewModel,
    onOpenDirectChatWithUser: (UserProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val candidates by viewModel.discoverCandidates.collectAsStateWithLifecycle()
    val linkRequestsState by viewModel.linkRequestsState.collectAsStateWithLifecycle()
    val linkedProfiles by viewModel.linkedProfiles.collectAsStateWithLifecycle()
    val query by viewModel.discoverQuery.collectAsStateWithLifecycle()
    val radiusKm by viewModel.selectedRadiusKm.collectAsStateWithLifecycle()
    val searchAnywhere by viewModel.searchAnywhere.collectAsStateWithLifecycle()

    val myProfile = (myProfileState as? UiState.Success)?.data
    val allRequests = (linkRequestsState as? UiState.Success)?.data.orEmpty()
    val incomingPending = allRequests.filter { it.toUserId == viewModel.currentUserId && it.status == "pending" }
    val outgoingPending = allRequests.filter { it.fromUserId == viewModel.currentUserId && it.status == "pending" }

    var selectedTab by remember { mutableIntStateOf(0) }
    var candidateToLink by remember { mutableStateOf<DiscoverCandidate?>(null) }
    var showRadiusPanel by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isLocating = true
            scope.launch {
                val res = fetchCoarseLocation(context)
                isLocating = false
                if (res != null) {
                    viewModel.updateMyLocation(res.latitude, res.longitude, res.locationName)
                } else {
                    viewModel.showMessage("Could not read GPS location. Make sure phone Location is turned on.")
                }
            }
        } else {
            viewModel.showMessage("Location permission is needed for km radius search.")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header & Search
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Discover",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                searchAnywhere -> "Searching worldwide · Radius off"
                                myProfile?.latitude != null && myProfile.longitude != null ->
                                    "Within $radiusKm km · ${myProfile.locationName.ifBlank { "GPS active" }}"
                                else -> "Radius $radiusKm km · Set GPS for distances"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                            enabled = !isLocating,
                            modifier = Modifier.testTag("refresh_location_button")
                        ) {
                            if (isLocating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.MyLocation, contentDescription = "Update location")
                            }
                        }
                        FilterChip(
                            selected = showRadiusPanel,
                            onClick = { showRadiusPanel = !showRadiusPanel },
                            label = { Text(if (searchAnywhere) "Any" else "${radiusKm}km") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { viewModel.setDiscoverQuery(it) },
                    placeholder = { Text("Search interests (football, chess) or @username") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setDiscoverQuery("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        focusedBorderColor = YesayaTeal.copy(alpha = 0.5f),
                        unfocusedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("discover_search_input")
                )

                if (showRadiusPanel) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (searchAnywhere) "Worldwide discovery" else "Radius: $radiusKm km",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Anywhere", style = MaterialTheme.typography.labelMedium)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = searchAnywhere,
                                        onCheckedChange = { viewModel.setSearchAnywhere(it) }
                                    )
                                }
                            }
                            if (!searchAnywhere) {
                                Slider(
                                    value = radiusKm.toFloat(),
                                    onValueChange = { viewModel.setSelectedRadiusKm(it.roundToInt()) },
                                    onValueChangeFinished = { viewModel.saveSearchRadius(radiusKm) },
                                    valueRange = 1f..100f
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    listOf(5, 10, 25, 50, 100).forEach { presetKm ->
                                        FilterChip(
                                            selected = radiusKm == presetKm,
                                            onClick = { viewModel.saveSearchRadius(presetKm) },
                                            label = { Text("${presetKm}km") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!searchAnywhere && (myProfile?.latitude == null || myProfile.longitude == null)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Enable GPS to filter & sort people within $radiusKm km.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                                enabled = !isLocating
                            ) {
                                Text("Enable GPS")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val chipTopics = remember(myProfile) {
                    ((myProfile?.interests.orEmpty()) + PRESET_INTERESTS).distinctBy { it.lowercase() }.take(12)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(chipTopics) { topic ->
                        val active = query.equals(topic, ignoreCase = true)
                        FilterChip(
                            selected = active,
                            onClick = {
                                viewModel.setDiscoverQuery(if (active) "" else topic)
                            },
                            label = { Text(topic) },
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Explore (${candidates.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Requests")
                        if (incomingPending.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge { Text("${incomingPending.size}") }
                        }
                    }
                }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Linked (${linkedProfiles.size})") }
            )
        }

        when (selectedTab) {
            0 -> {
                if (candidates.isEmpty()) {
                    EmptyDiscoverState(
                        title = "No matching minds nearby yet",
                        subtitle = "Try increasing your km radius, toggling Anywhere, or sharing Yesaya with friends so your circle grows.",
                        icon = Icons.Default.Explore
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(candidates, key = { it.profile.userId }) { candidate ->
                            DiscoverCandidateCard(
                                candidate = candidate,
                                onRequestLink = { candidateToLink = candidate },
                                onOpenChat = { onOpenDirectChatWithUser(candidate.profile) },
                                onRespondIncoming = { selectedTab = 1 }
                            )
                        }
                    }
                }
            }

            1 -> {
                if (incomingPending.isEmpty() && outgoingPending.isEmpty()) {
                    EmptyDiscoverState(
                        title = "No pending Link requests",
                        subtitle = "When someone wants to link with you—or you send a Link request—it appears here.",
                        icon = Icons.Default.PersonSearch
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (incomingPending.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Incoming Requests",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            items(incomingPending, key = { it.id }) { req ->
                                IncomingLinkRequestCard(
                                    request = req,
                                    onAccept = {
                                        viewModel.respondToLinkRequest(req, accept = true)
                                    },
                                    onDecline = {
                                        viewModel.respondToLinkRequest(req, accept = false)
                                    }
                                )
                            }
                        }

                        if (outgoingPending.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Sent Requests",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(outgoingPending, key = { it.id }) { req ->
                                OutgoingLinkRequestCard(req)
                            }
                        }
                    }
                }
            }

            2 -> {
                if (linkedProfiles.isEmpty()) {
                    EmptyDiscoverState(
                        title = "No linked contacts yet",
                        subtitle = "Send a Link request in Explore or invite friends to connect on Yesaya.",
                        icon = Icons.Default.Link
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(linkedProfiles, key = { it.userId }) { user ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    UserAvatar(
                                        photoData = user.photoData,
                                        displayName = user.displayName,
                                        size = 48.dp,
                                        showSpectrumRing = true
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = user.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "@${user.username} · Linked",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = YesayaLinkedGreen
                                        )
                                    }
                                    Button(
                                        onClick = { onOpenDirectChatWithUser(user) },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text("Message")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    candidateToLink?.let { candidate ->
        SendLinkDialog(
            candidate = candidate,
            onDismiss = { candidateToLink = null },
            onSend = { message ->
                viewModel.sendLinkRequest(
                    target = candidate.profile,
                    sharedInterests = candidate.sharedInterests,
                    introMessage = message
                )
                candidateToLink = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiscoverCandidateCard(
    candidate: DiscoverCandidate,
    onRequestLink: () -> Unit,
    onOpenChat: () -> Unit,
    onRespondIncoming: () -> Unit
) {
    val user = candidate.profile
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    photoData = user.photoData,
                    displayName = user.displayName,
                    size = 56.dp,
                    showSpectrumRing = candidate.linkStatus == "linked" || candidate.sharedInterests.isNotEmpty()
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = buildString {
                        append("@${user.username}")
                        if (candidate.distanceKm != null) {
                            append(" · ${formatDistanceKm(candidate.distanceKm)}")
                            if (user.locationName.isNotBlank()) append(" (${user.locationName})")
                        } else if (user.locationName.isNotBlank()) {
                            append(" · ${user.locationName}")
                        } else {
                            append(" · ${formatDistanceKm(null)}")
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (candidate.linkStatus) {
                    "linked" -> {
                        OutlinedButton(
                            onClick = onOpenChat,
                            shape = RoundedCornerShape(50)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = YesayaLinkedGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Linked", color = YesayaLinkedGreen, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    "pending_outgoing" -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Requested", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    "pending_incoming" -> {
                        Button(
                            onClick = onRespondIncoming,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Respond")
                        }
                    }
                    else -> {
                        Button(
                            onClick = onRequestLink,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.testTag("link_button_${user.username}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(yesayaActionBrush())
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Link, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Link", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (user.bio.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = user.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (user.interests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val sharedLower = candidate.sharedInterests.map { it.lowercase() }.toSet()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    user.interests.forEach { interest ->
                        InterestPill(
                            label = interest,
                            highlighted = interest.lowercase() in sharedLower
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomingLinkRequestCard(
    request: LinkRequest,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, YesayaTeal.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UserAvatar(
                    photoData = request.fromPhotoData,
                    displayName = request.fromDisplayName,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.fromDisplayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@${request.fromUsername} wants to link",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (request.sharedInterests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    request.sharedInterests.forEach { interest ->
                        InterestPill(label = interest, highlighted = true)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "\"${request.introMessage}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Decline")
                }
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("accept_link_button_${request.fromUsername}")
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Accept Link")
                }
            }
        }
    }
}

@Composable
private fun OutgoingLinkRequestCard(request: LinkRequest) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            UserAvatar(
                photoData = request.toPhotoData,
                displayName = request.toDisplayName,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${request.toDisplayName} (@${request.toUsername})",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = request.introMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Pending",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SendLinkDialog(
    candidate: DiscoverCandidate,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    val autoGreeting = remember(candidate) {
        val shared = candidate.sharedInterests
        if (shared.isNotEmpty()) {
            "Hey ${candidate.profile.displayName}! We're both into ${shared.joinToString(", ")} — let's link on Yesaya!"
        } else {
            "Hey ${candidate.profile.displayName}! Saw your profile nearby on Yesaya and would love to link."
        }
    }
    var message by remember(autoGreeting) { mutableStateOf(autoGreeting) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link with @${candidate.profile.username}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (candidate.sharedInterests.isNotEmpty()) {
                    Text(
                        text = "Shared interests detected:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        candidate.sharedInterests.forEach {
                            InterestPill(label = it, highlighted = true)
                        }
                    }
                }
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(500) },
                    label = { Text("Intro message (sent with your Link request)") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (message.isNotBlank()) onSend(message) },
                enabled = message.isNotBlank(),
                modifier = Modifier.testTag("confirm_send_link_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Send Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EmptyDiscoverState(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
