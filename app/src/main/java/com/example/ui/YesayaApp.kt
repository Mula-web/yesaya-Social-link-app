package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.SkumoAiRepository
import com.example.data.YesayaRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.authStateFlow
import com.example.model.UiState
import com.example.ui.components.YesayaPrismBadge
import com.example.ui.components.YesayaWordmark
import com.example.viewmodel.YesayaViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class YesayaTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val YESAYA_TABS = listOf(
    YesayaTab("Chats", Icons.AutoMirrored.Filled.Chat, Icons.AutoMirrored.Outlined.Chat, "tab_chats"),
    YesayaTab("Discover", Icons.Default.Explore, Icons.Outlined.Explore, "tab_discover"),
    YesayaTab("Status", Icons.Default.AutoAwesomeMotion, Icons.Outlined.AutoAwesomeMotion, "tab_status"),
    YesayaTab("Skumo AI", Icons.Default.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_skumo_ai"),
    YesayaTab("Profile", Icons.Default.Person, Icons.Outlined.Person, "tab_profile")
)

@Composable
fun YesayaRoot(
    darkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
    var startupCheckDone by remember { mutableStateOf(false) }
    var firebaseMissingConfig by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (FirebaseApp.getApps(context).isEmpty()) {
            try {
                FirebaseApp.initializeApp(context)
            } catch (_: Exception) {
            }
        }
        if (FirebaseApp.getApps(context).isEmpty()) {
            firebaseMissingConfig = true
            startupCheckDone = true
            return@LaunchedEffect
        }
        val auth = Firebase.auth
        currentUser = auth.currentUser
        if (auth.currentUser != null) {
            startupCheckDone = true
        } else {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = auth.currentUser
                    startupCheckDone = true
                },
                onUnauthenticated = {
                    currentUser = auth.currentUser
                    startupCheckDone = true
                },
                scope = scope
            )
        }
        auth.authStateFlow().collect { user ->
            currentUser = user
        }
    }

    val user: FirebaseUser? = currentUser
    if (!startupCheckDone) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            YesayaPrismBadge(size = 84.dp, cornerRadius = 24.dp)
        }
    } else if (firebaseMissingConfig) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                YesayaPrismBadge(size = 76.dp, cornerRadius = 22.dp)
                Text(
                    text = "Firebase setup needed for this APK",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "This APK was compiled without app/google-services.json. Add your GOOGLE_SERVICES_JSON secret in GitHub Actions to enable sign-in and live sync.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else if (user == null) {
        AuthScreen(onAuthSuccess = {
            currentUser = Firebase.auth.currentUser
        })
    } else {
        key(user.uid) {
            AuthenticatedYesayaShell(
                currentUserId = user.uid,
                currentUserEmail = user.email.orEmpty(),
                currentUserName = user.displayName.orEmpty(),
                darkTheme = darkTheme,
                onToggleDarkTheme = onToggleDarkTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedYesayaShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserName: String,
    darkTheme: Boolean,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val viewModel: YesayaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                YesayaViewModel(
                    repository = YesayaRepository(db),
                    aiRepository = SkumoAiRepository(),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserDefaultName = currentUserName
                )
            }
        }
    )

    val myProfileState by viewModel.myProfileState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val linkRequestsState by viewModel.linkRequestsState.collectAsStateWithLifecycle()
    val activeChatId by viewModel.activeChatId.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProfile by remember { mutableStateOf(false) }

    when (val profileState = myProfileState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = profileState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        is UiState.Success -> {
            val profile = profileState.data
            if (profile == null) {
                OnboardingScreen(viewModel = viewModel)
            } else if (editingProfile) {
                BackHandler { editingProfile = false }
                OnboardingScreen(
                    viewModel = viewModel,
                    existingProfile = profile,
                    isEditing = true,
                    onDone = { editingProfile = false }
                )
            } else {
                val chats = (chatsState as? UiState.Success)?.data.orEmpty()
                val activeChat = activeChatId?.let { id -> chats.firstOrNull { it.id == id } }

                if (activeChat != null) {
                    ChatDetailScreen(
                        chat = activeChat,
                        viewModel = viewModel,
                        onBack = { viewModel.openChat(null) }
                    )
                } else {
                    val pendingIncomingCount = (linkRequestsState as? UiState.Success)?.data.orEmpty()
                        .count { it.toUserId == currentUserId && it.status == "pending" }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 700.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            contentWindowInsets = WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                if (!useRail) {
                                    androidx.compose.foundation.layout.Column(
                                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                    ) {
                                        androidx.compose.material3.HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                            thickness = 0.5.dp
                                        )
                                        NavigationBar(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 0.dp
                                        ) {
                                            YESAYA_TABS.forEachIndexed { index, tab ->
                                                val selected = selectedTab == index
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { selectedTab = index },
                                                    colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                    ),
                                                    icon = {
                                                        if (index == 1 && pendingIncomingCount > 0) {
                                                            BadgedBox(badge = { Badge { Text("$pendingIncomingCount") } }) {
                                                                Icon(
                                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                    contentDescription = tab.label
                                                                )
                                                            }
                                                        } else {
                                                            Icon(
                                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        }
                                                    },
                                                    label = {
                                                        Text(
                                                            text = tab.label,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 10.5.sp,
                                                                lineHeight = 12.sp,
                                                                letterSpacing = (-0.2).sp
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.testTag(tab.testTag)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(
                                        header = {
                                            Box(modifier = Modifier.padding(vertical = 12.dp)) {
                                                YesayaWordmark()
                                            }
                                        }
                                    ) {
                                        YESAYA_TABS.forEachIndexed { index, tab ->
                                            val selected = selectedTab == index
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { selectedTab = index },
                                                icon = {
                                                    if (index == 1 && pendingIncomingCount > 0) {
                                                        BadgedBox(badge = { Badge { Text("$pendingIncomingCount") } }) {
                                                            Icon(
                                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                                contentDescription = tab.label
                                                            )
                                                        }
                                                    } else {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.label
                                                        )
                                                    }
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (selectedTab) {
                                        0 -> ChatsScreen(
                                            viewModel = viewModel,
                                            onOpenChat = { chat -> viewModel.openChat(chat.id) },
                                            onOpenSkumoAi = { selectedTab = 3 },
                                            onGoToDiscover = { selectedTab = 1 }
                                        )
                                        1 -> DiscoverScreen(
                                            viewModel = viewModel,
                                            onOpenDirectChatWithUser = { target ->
                                                val sorted = listOf(currentUserId, target.userId).sorted()
                                                val dmId = "dm_${sorted[0]}_${sorted[1]}"
                                                if (chats.any { it.id == dmId }) {
                                                    viewModel.openChat(dmId)
                                                } else {
                                                    selectedTab = 0
                                                }
                                            }
                                        )
                                        2 -> StatusScreen(viewModel = viewModel)
                                        3 -> SkumoAiScreen(viewModel = viewModel)
                                        4 -> ProfileAndInviteScreen(
                                            viewModel = viewModel,
                                            darkTheme = darkTheme,
                                            onToggleDarkTheme = onToggleDarkTheme,
                                            onEditProfile = { editingProfile = true },
                                            onShowMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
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
