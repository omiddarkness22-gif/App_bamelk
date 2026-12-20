package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ActiveAuthSession
import com.example.data.AuthHelper
import com.example.data.BackendMode
import com.example.data.BamelkRepository
import com.example.data.BiometricHelper
import com.example.data.CloudflareBamelkRepository
import com.example.data.CloudflareSession
import com.example.data.FirestoreBamelkRepository
import com.example.data.SessionPreferences
import com.example.data.User
import com.example.data.UserRole
import com.example.notifications.BamelkNotificationHelper
import kotlinx.coroutines.flow.flowOf
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.ProductTourDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BuyersScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConsultantsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DivarAutomationScreen
import com.example.ui.screens.MapViewScreen
import com.example.ui.screens.MatchesScreen
import com.example.ui.screens.PropertiesScreen
import com.example.ui.screens.SettingsScreen
import com.example.util.AppUpdateCheckResult
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.util.MatchingEngine
import com.example.util.PersianFormatters
import com.example.viewmodel.BamelkUiState
import com.example.viewmodel.BamelkViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object DashboardRoute
@Serializable object PropertiesRoute
@Serializable object BuyersRoute
@Serializable object MatchesRoute
@Serializable object DivarRoute
@Serializable object MapRoute
@Serializable object ConsultantsRoute
@Serializable object ChatRoute
@Serializable object SettingsRoute

private data class NavDestinationItem(
    val route: Any,
    val label: String,
    val icon: ImageVector,
    val tag: String,
    val badgeCount: Int = 0
)

@Composable
fun BamelkRootApp(
    preferences: SessionPreferences,
    cloudflareRepository: CloudflareBamelkRepository,
    firestoreRepository: FirestoreBamelkRepository?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val backendModeKey by preferences.backendMode.collectAsStateWithLifecycle(initialValue = "cloudflare")
    val cloudflareSession by preferences.cloudflareSession.collectAsStateWithLifecycle(
        initialValue = CloudflareSession()
    )
    val firebaseAuthFlow = remember(firestoreRepository) {
        firestoreRepository?.authStateFlow() ?: flowOf(null)
    }
    val firebaseUser by firebaseAuthFlow.collectAsStateWithLifecycle(
        initialValue = if (firestoreRepository != null) runCatching { Firebase.auth.currentUser }.getOrNull() else null
    )
    val biometricLockEnabled by preferences.biometricLockEnabled
        .collectAsStateWithLifecycle(initialValue = null)

    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var lastAutoUpdateCheckMs by remember { mutableLongStateOf(0L) }

    val runAutoUpdateCheck: () -> Unit = {
        val now = System.currentTimeMillis()
        if (!isCheckingUpdate && (now - lastAutoUpdateCheckMs) >= 3 * 60 * 1000L) {
            lastAutoUpdateCheckMs = now
            scope.launch {
                val baseUrl = cloudflareSession.baseUrl.ifBlank { SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL }
                val result = AppUpdateChecker.checkForUpdate(baseUrl, bypassCache = false)
                if (result is AppUpdateCheckResult.UpdateAvailable) {
                    val dismissedTag = preferences.getDismissedUpdateVersion()
                    if (result.info.mandatory || dismissedTag != result.info.tag) {
                        pendingUpdate = result.info
                    }
                }
            }
        }
    }

    LaunchedEffect(cloudflareSession.baseUrl) {
        lastAutoUpdateCheckMs = 0L
        runAutoUpdateCheck()
    }

    DisposableEffect(lifecycleOwner, cloudflareSession.baseUrl) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runAutoUpdateCheck()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val runManualUpdateCheck: (onResultMessage: (String) -> Unit) -> Unit = { onResultMessage ->
        if (!isCheckingUpdate) {
            isCheckingUpdate = true
            scope.launch {
                val baseUrl = cloudflareSession.baseUrl.ifBlank { SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL }
                when (val result = AppUpdateChecker.checkForUpdate(baseUrl, bypassCache = true)) {
                    is AppUpdateCheckResult.UpdateAvailable -> {
                        pendingUpdate = result.info
                    }
                    AppUpdateCheckResult.UpToDate -> {
                        onResultMessage("شما از آخرین نسخه باملک استفاده می‌کنید.")
                    }
                    is AppUpdateCheckResult.Error -> {
                        onResultMessage(result.message)
                    }
                }
                isCheckingUpdate = false
            }
        }
    }

    pendingUpdate?.let { updateInfo ->
        AppUpdateDialog(
            updateInfo = updateInfo,
            onDownload = {
                val opened = AppUpdateChecker.openDownloadInBrowser(context, updateInfo.downloadUrl)
                if (opened && !updateInfo.mandatory) {
                    pendingUpdate = null
                }
            },
            onDismiss = {
                if (!updateInfo.mandatory) {
                    scope.launch {
                        preferences.setDismissedUpdateVersion(updateInfo.tag)
                    }
                    pendingUpdate = null
                }
            }
        )
    }

    val activeSession: ActiveAuthSession? = when {
        backendModeKey == BackendMode.CLOUDFLARE.key && cloudflareSession.isAuthenticated -> ActiveAuthSession(
            mode = BackendMode.CLOUDFLARE,
            userId = cloudflareSession.userId,
            accountLabel = cloudflareSession.username,
            cloudflareBaseUrl = cloudflareSession.baseUrl
        )
        firebaseUser != null && firestoreRepository != null -> ActiveAuthSession(
            mode = BackendMode.FIREBASE,
            userId = firebaseUser!!.uid,
            accountLabel = firebaseUser!!.email.orEmpty()
        )
        cloudflareSession.isAuthenticated -> ActiveAuthSession(
            mode = BackendMode.CLOUDFLARE,
            userId = cloudflareSession.userId,
            accountLabel = cloudflareSession.username,
            cloudflareBaseUrl = cloudflareSession.baseUrl
        )
        else -> null
    }

    if (activeSession == null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
            AuthScreen(
                preferences = preferences,
                firebaseAvailable = firestoreRepository != null,
                onAuthSuccess = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    val activeRepository: BamelkRepository = when (activeSession.mode) {
        BackendMode.CLOUDFLARE -> cloudflareRepository
        BackendMode.FIREBASE -> firestoreRepository ?: cloudflareRepository
    }
    val sessionKey = "${activeSession.mode.key}:${activeSession.userId}"

    key(sessionKey) {
        val viewModel: BamelkViewModel = viewModel(
            key = sessionKey,
            factory = BamelkViewModel.Factory(activeRepository, activeSession.userId)
        )
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }
        var requiresBiometricUnlockOnLaunch by rememberSaveable(sessionKey) { mutableStateOf<Boolean?>(null) }
        var isBiometricUnlocked by rememberSaveable(sessionKey) { mutableStateOf(false) }

        LaunchedEffect(biometricLockEnabled) {
            if (requiresBiometricUnlockOnLaunch == null && biometricLockEnabled != null) {
                requiresBiometricUnlockOnLaunch = biometricLockEnabled
            }
        }

        LaunchedEffect(viewModel) {
            viewModel.toastMessages.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }

        val handleSignOut: () -> Unit = {
            BamelkNotificationHelper.cancelPeriodicSync(context)
            scope.launch {
                preferences.clearShownNotificationIds()
                preferences.setBiometricLockEnabled(false)
                preferences.setHasPromptedBiometric(false)
                if (activeSession.mode == BackendMode.CLOUDFLARE) {
                    preferences.clearCloudflareAuth()
                }
            }
            if (activeSession.mode == BackendMode.FIREBASE) {
                AuthHelper.signOut(credentialManager = credentialManager, scope = scope)
            }
        }

        when {
            biometricLockEnabled == null || requiresBiometricUnlockOnLaunch == null -> {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "در حال بررسی امنیت حساب...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            requiresBiometricUnlockOnLaunch == true && !isBiometricUnlocked -> {
                BiometricUnlockScreen(
                    userEmail = activeSession.accountLabel,
                    onUnlocked = { isBiometricUnlocked = true },
                    onSignOut = handleSignOut
                )
            }

            !uiState.isInitialized -> {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "در حال همگام‌سازی اطلاعات...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }

            uiState.streamError != null || uiState.currentUser == null -> {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "خطا در اتصال به سرور ابری",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = uiState.streamError ?: "اطلاعات حساب کاربری دریافت نشد.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = handleSignOut,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("خروج")
                                    }
                                    Button(
                                        onClick = { viewModel.bootstrapCurrentUser() },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("تلاش مجدد")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                AuthenticatedShell(
                    currentUser = uiState.currentUser!!,
                    backendMode = activeSession.mode,
                    cloudflareBaseUrl = activeSession.cloudflareBaseUrl,
                    uiState = uiState,
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    isCheckingUpdate = isCheckingUpdate,
                    onCheckForUpdates = { runManualUpdateCheck(viewModel::showToast) },
                    onSignOut = handleSignOut
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUser: User,
    backendMode: BackendMode,
    cloudflareBaseUrl: String,
    uiState: BamelkUiState,
    viewModel: BamelkViewModel,
    snackbarHostState: SnackbarHostState,
    isCheckingUpdate: Boolean,
    onCheckForUpdates: () -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            BamelkNotificationHelper.ensureChannel(context)
        }
    }

    LaunchedEffect(currentUser.id) {
        BamelkNotificationHelper.schedulePeriodicSync(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !BamelkNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showTourDialog by remember { mutableStateOf(!uiState.hasCompletedTour) }

    val visibleProperties = remember(uiState.properties, currentUser, uiState.users) {
        viewModel.getVisibleProperties(uiState)
    }
    val visibleBuyers = remember(uiState.buyers, currentUser, uiState.users) {
        viewModel.getVisibleBuyers(uiState)
    }
    val availablePartners = remember(uiState.users, currentUser) {
        viewModel.getAvailableChatPartners(uiState)
    }
    val matchCount = remember(visibleBuyers, visibleProperties, currentUser.dismissedMatches, uiState.matchTolerancePercent) {
        MatchingEngine.computeMatches(
            buyers = visibleBuyers,
            properties = visibleProperties,
            dismissedMatchIds = currentUser.dismissedMatches,
            tolerancePercent = uiState.matchTolerancePercent
        ).size
    }
    val userNotifications = remember(uiState.notifications, currentUser.id) {
        uiState.notifications.filter { it.userId == currentUser.id }
    }
    val unreadNotifCount = userNotifications.count { !it.read }
    val unreadChatCount = remember(uiState.messages, currentUser.id) {
        uiState.messages.count { it.receiverId == currentUser.id && !it.read }
    }

    val allDestinations = remember(currentUser.role, unreadChatCount, matchCount) {
        buildList {
            add(NavDestinationItem(DashboardRoute, "داشبورد", Icons.Default.Dashboard, "nav_dashboard"))
            add(NavDestinationItem(PropertiesRoute, "املاک", Icons.Default.Apartment, "nav_properties"))
            add(NavDestinationItem(BuyersRoute, "متقاضیان", Icons.Default.Groups, "nav_buyers"))
            add(NavDestinationItem(MatchesRoute, "تطبیق‌ها", Icons.Default.Handshake, "nav_matches", matchCount))
            add(NavDestinationItem(MapRoute, "نقشه", Icons.Default.Map, "nav_map"))
            add(NavDestinationItem(DivarRoute, "دیوار", Icons.Default.Radar, "nav_divar"))
            add(NavDestinationItem(ChatRoute, "چت تیمی", Icons.AutoMirrored.Filled.Chat, "nav_chat", unreadChatCount))
            if (currentUser.role == UserRole.ADMIN) {
                add(NavDestinationItem(ConsultantsRoute, "مشاوران", Icons.Default.People, "nav_consultants"))
            }
            add(NavDestinationItem(SettingsRoute, "تنظیمات", Icons.Default.Settings, "nav_settings"))
        }
    }

    val bottomDestinations = remember(allDestinations) {
        allDestinations.take(5)
    }

    val currentTitle = when {
        currentDestination?.hasRoute<DashboardRoute>() == true -> "داشبورد باملک"
        currentDestination?.hasRoute<PropertiesRoute>() == true -> "فایل‌های املاک"
        currentDestination?.hasRoute<BuyersRoute>() == true -> "متقاضیان و خریداران"
        currentDestination?.hasRoute<MatchesRoute>() == true -> "تطبیق هوشمند"
        currentDestination?.hasRoute<MapRoute>() == true -> "نقشه املاک دزفول"
        currentDestination?.hasRoute<DivarRoute>() == true -> "پایش دیوار"
        currentDestination?.hasRoute<ChatRoute>() == true -> "چت داخلی تیم"
        currentDestination?.hasRoute<ConsultantsRoute>() == true -> "مدیریت مشاوران"
        currentDestination?.hasRoute<SettingsRoute>() == true -> "تنظیمات"
        else -> "باملک"
    }

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isWide && drawerState.isOpen,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    drawerContentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.secondaryContainer
                                    )
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 22.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = currentUser.displayName.ifBlank { currentUser.name }.take(1),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = currentUser.displayName.ifBlank { currentUser.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                ) {
                                    Text(
                                        text = currentUser.role.labelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    allDestinations.forEach { dest ->
                        val selected = currentDestination?.hasRoute(dest.route::class) == true
                        NavigationDrawerItem(
                            selected = selected,
                            onClick = {
                                scope.launch { drawerState.close() }
                                navigateTo(dest.route)
                            },
                            icon = { Icon(dest.icon, contentDescription = null) },
                            label = { Text(dest.label) },
                            badge = if (dest.badgeCount > 0) {
                                { Text(PersianFormatters.formatInt(dest.badgeCount)) }
                            } else null,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("drawer_${dest.tag}")
                        )
                    }

                    Spacer(Modifier.weight(1f))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            onSignOut()
                        },
                        icon = {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        label = { Text("خروج از حساب", color = MaterialTheme.colorScheme.error) },
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                        CenterAlignedTopAppBar(
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                titleContentColor = MaterialTheme.colorScheme.onSurface,
                                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                                actionIconContentColor = MaterialTheme.colorScheme.onSurface
                            ),
                            title = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = currentTitle,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "باملک • ${currentUser.displayName.ifBlank { currentUser.name }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                if (!isWide) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("open_drawer_button")
                                    ) {
                                        Icon(Icons.Default.Menu, contentDescription = "باز کردن منو")
                                    }
                                }
                            },
                            actions = {
                                if (backendMode == BackendMode.CLOUDFLARE) {
                                    IconButton(
                                        onClick = { viewModel.syncNow() },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("sync_now_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Sync,
                                            contentDescription = "همگام‌سازی فوری با وب"
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showTourDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("open_tour_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = "راهنمای برنامه"
                                    )
                                }
                                IconButton(
                                    onClick = { showNotificationsSheet = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("open_notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadNotifCount > 0) {
                                                Badge {
                                                    Text(PersianFormatters.formatInt(unreadNotifCount))
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Notifications,
                                            contentDescription = "اعلان‌ها"
                                        )
                                    }
                                }
                            }
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                },
                bottomBar = {
                    if (!isWide) {
                        Column {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                tonalElevation = 2.dp
                            ) {
                                bottomDestinations.forEach { dest ->
                                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest.route) },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        icon = {
                                            BadgedBox(
                                                badge = {
                                                    if (dest.badgeCount > 0) {
                                                        Badge {
                                                            Text(PersianFormatters.formatInt(dest.badgeCount))
                                                        }
                                                    }
                                                }
                                            ) {
                                                Icon(dest.icon, contentDescription = dest.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(dest.tag)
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
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            allDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (dest.badgeCount > 0) {
                                                    Badge {
                                                        Text(PersianFormatters.formatInt(dest.badgeCount))
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("rail_${dest.tag}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = DashboardRoute,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        composable<DashboardRoute> {
                            DashboardScreen(
                                currentUser = currentUser,
                                allUsers = uiState.users,
                                visibleProperties = visibleProperties,
                                visibleBuyers = visibleBuyers,
                                allProperties = uiState.properties,
                                allBuyers = uiState.buyers,
                                appointments = uiState.appointments,
                                matchCount = matchCount,
                                buyerNotes = uiState.buyerNotes,
                                onNavigateToProperties = { filterId ->
                                    viewModel.setConsultantFilter(filterId)
                                    navigateTo(PropertiesRoute)
                                },
                                onNavigateToBuyers = { navigateTo(BuyersRoute) },
                                onNavigateToMatches = { navigateTo(MatchesRoute) },
                                onCancelAppointment = viewModel::cancelAppointment,
                                onAddNote = viewModel::addBuyerNote,
                                onDeleteNote = viewModel::deleteBuyerNote
                            )
                        }

                        composable<PropertiesRoute> {
                            PropertiesScreen(
                                currentUser = currentUser,
                                allUsers = uiState.users,
                                visibleProperties = visibleProperties,
                                consultantFilterId = uiState.selectedConsultantFilterId,
                                onClearConsultantFilter = { viewModel.setConsultantFilter(null) },
                                onImportImages = viewModel::importImagesFromPicker,
                                onSaveProperty = viewModel::saveProperty,
                                onDeleteProperty = viewModel::deleteProperty,
                                onRenewProperty = viewModel::renewProperty,
                                onStatusChange = viewModel::updatePropertyStatus
                            )
                        }

                        composable<BuyersRoute> {
                            BuyersScreen(
                                currentUser = currentUser,
                                allUsers = uiState.users,
                                visibleBuyers = visibleBuyers,
                                buyerNotes = uiState.buyerNotes,
                                onSaveBuyer = viewModel::saveBuyer,
                                onDeleteBuyer = viewModel::deleteBuyer,
                                onAddNote = viewModel::addBuyerNote,
                                onDeleteNote = viewModel::deleteBuyerNote
                            )
                        }

                        composable<MatchesRoute> {
                            MatchesScreen(
                                currentUser = currentUser,
                                visibleBuyers = visibleBuyers,
                                visibleProperties = visibleProperties,
                                tolerancePercent = uiState.matchTolerancePercent,
                                onToleranceChange = viewModel::setMatchTolerancePercent,
                                onDismissMatch = viewModel::dismissMatch,
                                onScheduleAppointment = viewModel::scheduleAppointment
                            )
                        }

                        composable<MapRoute> {
                            MapViewScreen(
                                currentUser = currentUser,
                                allUsers = uiState.users,
                                visibleProperties = visibleProperties,
                                onDeleteProperty = viewModel::deleteProperty,
                                onStatusChange = viewModel::updatePropertyStatus
                            )
                        }

                        composable<DivarRoute> {
                            DivarAutomationScreen(
                                currentUser = currentUser,
                                buyers = uiState.buyers,
                                divarActive = uiState.divarBotActive,
                                onToggleDivarActive = viewModel::setDivarBotActive,
                                onToggleBuyerMonitored = viewModel::toggleBuyerDivarMonitored,
                                onSelectAllMyBuyers = viewModel::setAllMyBuyersDivarMonitored
                            )
                        }

                        composable<ChatRoute> {
                            ChatScreen(
                                currentUser = currentUser,
                                partners = availablePartners,
                                messages = uiState.messages,
                                onSendMessage = viewModel::sendChatMessage,
                                onMarkRead = viewModel::markChatRead
                            )
                        }

                        composable<ConsultantsRoute> {
                            ConsultantsScreen(
                                currentUser = currentUser,
                                allUsers = uiState.users,
                                onUpdatePermissions = viewModel::updateUserPermissions,
                                onUpdateRole = viewModel::updateUserRole,
                                onDeleteConsultant = viewModel::deleteConsultant
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                currentUser = currentUser,
                                backendMode = backendMode,
                                cloudflareBaseUrl = cloudflareBaseUrl,
                                biometricLockEnabled = uiState.biometricLockEnabled,
                                themeMode = uiState.themeMode,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleBiometricLock = viewModel::setBiometricLockEnabled,
                                onShowMessage = viewModel::showToast,
                                onUpdateProfile = viewModel::updateProfile,
                                onOpenTour = { showTourDialog = true },
                                isCheckingUpdate = isCheckingUpdate,
                                onCheckForUpdates = onCheckForUpdates,
                                onLogout = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            notifications = userNotifications,
            onMarkRead = viewModel::markNotificationRead,
            onMarkAllRead = viewModel::markAllNotificationsRead,
            onClearAll = viewModel::clearAllNotifications,
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showTourDialog) {
        ProductTourDialog(
            onFinish = {
                viewModel.setTourCompleted(true)
                showTourDialog = false
            },
            onDismiss = {
                viewModel.setTourCompleted(true)
                showTourDialog = false
            }
        )
    }

    val biometricsAvailable = remember(context) { BiometricHelper.canUseBiometrics(context) }
    if (!uiState.hasPromptedBiometric && !showTourDialog && !uiState.biometricLockEnabled && biometricsAvailable) {
        AlertDialog(
            onDismissRequest = { viewModel.setHasPromptedBiometric(true) },
            icon = {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("ورود سریع با اثر انگشت") },
            text = {
                Text(
                    "آیا مایل هستید پس از ورود فعلی، در مراجعه‌های بعدی با اثر انگشت یا قفل صفحه گوشی وارد باملک شوید؟"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setHasPromptedBiometric(true)
                        BiometricHelper.authenticate(
                            context = context,
                            title = "فعال‌سازی ورود با اثر انگشت",
                            subtitle = "برای فعال شدن ورود با اثر انگشت تایید کنید",
                            onSuccess = {
                                viewModel.setBiometricLockEnabled(true)
                                viewModel.showToast("ورود با اثر انگشت فعال شد.")
                            },
                            onError = { err ->
                                viewModel.showToast(err)
                            }
                        )
                    },
                    modifier = Modifier.testTag("biometric_optin_confirm_button")
                ) {
                    Text("بله، فعال کن")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.setHasPromptedBiometric(true) },
                    modifier = Modifier.testTag("biometric_optin_dismiss_button")
                ) {
                    Text("فعلاً نه")
                }
            }
        )
    }
}

@Composable
private fun BiometricUnlockScreen(
    userEmail: String,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val launchPrompt: () -> Unit = {
        errorMessage = null
        if (!BiometricHelper.canUseBiometrics(context)) {
            errorMessage = "سنسور اثر انگشت یا قفل صفحه روی این گوشی در دسترس نیست. می‌توانید وارد تنظیمات گوشی شوید یا از حساب خارج شوید."
        } else {
            BiometricHelper.authenticate(
                context = context,
                title = "ورود به باملک با اثر انگشت",
                subtitle = if (userEmail.isNotBlank()) {
                    "تایید هویت برای حساب $userEmail"
                } else {
                    "برای باز کردن قفل برنامه اثر انگشت خود را اسکن کنید"
                },
                onSuccess = onUnlocked,
                onError = { err -> errorMessage = err }
            )
        }
    }

    LaunchedEffect(Unit) {
        launchPrompt()
    }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "اثر انگشت",
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Text(
                        text = "قفل اثر انگشت باملک",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = if (userEmail.isNotBlank()) {
                            "برای دسترسی به اطلاعات حساب $userEmail اثر انگشت یا قفل دستگاه را تایید کنید."
                        } else {
                            "برای دسترسی به برنامه اثر انگشت یا قفل دستگاه را تایید کنید."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = launchPrompt,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("biometric_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("ورود با اثر انگشت")
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("biometric_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("خروج و تغییر حساب")
                    }
                }
            }
        }
    }
}
