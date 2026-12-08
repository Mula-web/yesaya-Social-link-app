package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firebase.GoogleSignInButton
import com.example.model.PRESET_INTERESTS
import com.example.model.UserProfile
import com.example.ui.components.FromSkumoFooter
import com.example.ui.components.InterestPill
import com.example.ui.components.UserAvatar
import com.example.ui.components.YesayaGradientButton
import com.example.ui.components.YesayaPrismBadge
import com.example.ui.theme.YesayaCharcoal
import com.example.ui.theme.YesayaGoldenAmber
import com.example.ui.theme.YesayaLinkedGreen
import com.example.ui.theme.YesayaSolarOrange
import com.example.ui.theme.yesayaActionBrush
import com.example.ui.theme.yesayaSpectrumBrush
import com.example.util.compressImageUriToBase64
import com.example.util.fetchCoarseLocation
import com.example.viewmodel.YesayaViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        YesayaSolarOrange.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .widthIn(max = 460.dp)
                .align(Alignment.Center)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Hero Brand Lockup: Solar Smile Badge + "yesaya" + "Link" tagline
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(108.dp)
                            .border(2.dp, yesayaSpectrumBrush(), RoundedCornerShape(31.dp))
                    )
                    YesayaPrismBadge(
                        size = 92.dp,
                        cornerRadius = 26.dp
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "yesaya",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.2).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        width = 1.dp,
                        brush = yesayaSpectrumBrush(),
                        shape = RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = "Link",
                        style = MaterialTheme.typography.labelLarge.copy(
                            brush = yesayaActionBrush(),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.8.sp
                        ),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Meet like-minded people nearby, chat privately, and share 24h moments.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )

                Spacer(modifier = Modifier.height(18.dp))

                // Vibrant Solar story-ring preview strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoryPreviewBubble(
                        icon = Icons.Default.SportsSoccer,
                        label = "Football",
                        colors = listOf(YesayaSolarOrange, YesayaGoldenAmber)
                    )
                    StoryPreviewBubble(
                        icon = Icons.Default.Explore,
                        label = "10 km",
                        colors = listOf(YesayaSolarOrange, Color(0xFFFF8811))
                    )
                    StoryPreviewBubble(
                        icon = Icons.Default.Timer,
                        label = "24h Status",
                        colors = listOf(Color(0xFFFF7A18), YesayaGoldenAmber)
                    )
                    StoryPreviewBubble(
                        icon = Icons.Default.AutoAwesome,
                        label = "Skumo AI",
                        colors = listOf(YesayaCharcoal, YesayaSolarOrange)
                    )
                }
            }

            // Crisp White Cards on Warm Ivory canvas
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 22.dp)
            ) {
                FeatureRow(
                    icon = Icons.Default.Explore,
                    accentColors = listOf(YesayaSolarOrange, YesayaGoldenAmber),
                    title = "Interest & Radius Matching",
                    subtitle = "Search hobbies or @usernames within 1–100 km."
                )
                FeatureRow(
                    icon = Icons.Default.Lock,
                    accentColors = listOf(Color(0xFFFF7A18), YesayaGoldenAmber),
                    title = "Private Links, Voice & Media",
                    subtitle = "Chats, groups, and 24h status stay strictly between links."
                )
                FeatureRow(
                    icon = Icons.Default.VerifiedUser,
                    accentColors = listOf(YesayaCharcoal, YesayaSolarOrange),
                    title = "Powered by Skumo AI",
                    subtitle = "Instant answers, conversation starters & meetup ideas."
                )
            }

            // Primary CTA + Footer
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!authError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        Text(
                            text = authError!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = {
                        authError = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg -> authError = msg }
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Sign in with Google to claim your @username",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                FromSkumoFooter()
            }
        }
    }
}

@Composable
private fun StoryPreviewBubble(
    icon: ImageVector,
    label: String,
    colors: List<Color>
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .border(2.dp, Brush.linearGradient(colors), CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = colors.first(),
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    accentColors: List<Color>,
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(accentColors))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: YesayaViewModel,
    existingProfile: UserProfile? = null,
    isEditing: Boolean = false,
    onDone: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val usernameAvailable by viewModel.usernameAvailable.collectAsStateWithLifecycle()

    var username by remember(existingProfile) {
        mutableStateOf(
            existingProfile?.username ?: viewModel.currentUserDefaultName
                .lowercase()
                .replace(Regex("[^a-z0-9_]"), "")
                .take(16)
        )
    }
    var displayName by remember(existingProfile) {
        mutableStateOf(existingProfile?.displayName ?: viewModel.currentUserDefaultName.ifBlank { "Yesaya Member" })
    }
    var bio by remember(existingProfile) {
        mutableStateOf(existingProfile?.bio ?: "")
    }
    var photoData by remember(existingProfile) {
        mutableStateOf(existingProfile?.photoData)
    }
    val selectedInterests = remember(existingProfile) {
        mutableStateListOf<String>().apply {
            addAll(existingProfile?.interests.orEmpty())
        }
    }
    var customInterest by remember { mutableStateOf("") }
    var latitude by remember(existingProfile) { mutableStateOf(existingProfile?.latitude) }
    var longitude by remember(existingProfile) { mutableStateOf(existingProfile?.longitude) }
    var locationName by remember(existingProfile) { mutableStateOf(existingProfile?.locationName ?: "") }
    var radiusSlider by remember(existingProfile) {
        mutableFloatStateOf((existingProfile?.searchRadiusKm ?: 10).toFloat())
    }
    var locLoading by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = compressImageUriToBase64(context, uri, maxDimension = 360, maxChars = 220_000)
                if (encoded != null) {
                    photoData = encoded
                } else {
                    viewModel.showMessage("Could not process that photo. Try another image.")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            locLoading = true
            scope.launch {
                val res = fetchCoarseLocation(context)
                if (res != null) {
                    latitude = res.latitude
                    longitude = res.longitude
                    if (locationName.isBlank() || locationName == "Near you") {
                        locationName = res.locationName
                    }
                } else {
                    viewModel.showMessage("Could not read GPS location. Make sure phone Location is on.")
                }
                locLoading = false
            }
        } else {
            viewModel.showMessage("Location permission denied. You can still type your city below.")
        }
    }

    LaunchedEffect(username) {
        val clean = username.trim().lowercase()
        if (clean.length >= 3) {
            viewModel.checkUsername(clean)
        }
    }

    val cleanUsername = username.trim().lowercase()
    val usernameFormatValid = cleanUsername.matches(Regex("^[a-z0-9_]{3,24}$"))
    val canSubmit = usernameFormatValid &&
        (usernameAvailable != false || existingProfile?.username == cleanUsername) &&
        displayName.isNotBlank() &&
        !isSaving

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Text(
                text = if (isEditing) "Edit Yesaya Profile" else "Create your Yesaya profile",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Signed in as ${viewModel.currentUserEmail}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Profile Picture Picker with Instagram spectrum ring
            Box(
                contentAlignment = Alignment.BottomEnd,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clickable {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    .testTag("pick_profile_photo_button")
            ) {
                UserAvatar(
                    photoData = photoData,
                    displayName = displayName,
                    size = 104.dp,
                    showSpectrumRing = true
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset(x = (-2).dp, y = (-2).dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(yesayaActionBrush())
                        .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Choose profile photo",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { input ->
                    username = input.lowercase().replace(Regex("[^a-z0-9_]"), "").take(24)
                },
                label = { Text("Unique username") },
                prefix = { Text("@") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                supportingText = {
                    when {
                        username.isEmpty() -> Text("3-24 lowercase letters, numbers, or _")
                        !usernameFormatValid -> Text("Must be at least 3 valid characters")
                        usernameAvailable == true -> Text("@$cleanUsername is available", color = YesayaLinkedGreen)
                        usernameAvailable == false && existingProfile?.username != cleanUsername ->
                            Text("@$cleanUsername is taken", color = MaterialTheme.colorScheme.error)
                        else -> Text("Checking availability...")
                    }
                },
                trailingIcon = {
                    if (usernameFormatValid) {
                        when {
                            usernameAvailable == true || existingProfile?.username == cleanUsername ->
                                Icon(Icons.Default.CheckCircle, contentDescription = "Available", tint = YesayaLinkedGreen)
                            usernameAvailable == false ->
                                Icon(Icons.Default.ErrorOutline, contentDescription = "Taken", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("username_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(50) },
                label = { Text("Display name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(180) },
                label = { Text("Bio / what you're into") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bio_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Your interests (${selectedInterests.size}/15)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Pick presets or type your own so nearby people can find and link with you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = customInterest,
                    onValueChange = { customInterest = it.take(32) },
                    label = { Text("Type an interest (e.g. Trail Running)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_interest_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = customInterest.trim()
                        if (trimmed.isNotBlank() && selectedInterests.size < 15 &&
                            selectedInterests.none { it.equals(trimmed, ignoreCase = true) }
                        ) {
                            selectedInterests.add(trimmed)
                            customInterest = ""
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(yesayaActionBrush())
                        .testTag("add_custom_interest_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add interest", tint = Color.White)
                }
            }

            if (selectedInterests.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedInterests.forEach { item ->
                        InterestPill(
                            label = item,
                            highlighted = true,
                            onRemove = { selectedInterests.remove(item) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PRESET_INTERESTS.forEach { preset ->
                    val selected = selectedInterests.any { it.equals(preset, ignoreCase = true) }
                    FilterChip(
                        selected = selected,
                        onClick = {
                            if (selected) {
                                selectedInterests.removeAll { it.equals(preset, ignoreCase = true) }
                            } else if (selectedInterests.size < 15) {
                                selectedInterests.add(preset)
                            }
                        },
                        label = { Text(preset) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Location & Discovery Radius Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Location & Radius",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (latitude != null) {
                                    "Coarse GPS active (${locationName.ifBlank { "Near you" }})"
                                } else {
                                    "Optional: enable location for ${radiusSlider.roundToInt()} km matching"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("use_location_button")
                        ) {
                            if (locLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Use GPS")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = locationName,
                        onValueChange = { locationName = it.take(80) },
                        label = { Text("City or neighborhood") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Default match radius: ${radiusSlider.roundToInt()} km",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = radiusSlider,
                        onValueChange = { radiusSlider = it },
                        valueRange = 1f..100f
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            YesayaGradientButton(
                onClick = {
                    viewModel.saveProfile(
                        username = cleanUsername,
                        displayName = displayName,
                        bio = bio,
                        photoData = photoData,
                        interests = selectedInterests.toList(),
                        discoverable = true,
                        latitude = latitude,
                        longitude = longitude,
                        locationName = locationName,
                        searchRadiusKm = radiusSlider.roundToInt(),
                        onSaved = onDone
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_profile_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (isEditing) "Save Changes" else "Join Yesaya",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            if (!isEditing) {
                Spacer(modifier = Modifier.height(16.dp))
                FromSkumoFooter(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}
