package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CenterAlignedTopAppBar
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
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.User
import com.example.data.UserRole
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
import com.example.util.MatchingEngine
import com.example.util.PersianFormatters
import com.example.viewmodel.BamelkUiState
import com.example.viewmodel.BamelkViewModel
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
    uiState: BamelkUiState,
    viewModel: BamelkViewModel
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!uiState.isInitialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("در حال بارگذاری...", style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val currentUser = uiState.currentUser
    if (currentUser == null) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            AuthScreen(
                needsSetup = uiState.needsSetup,
                authError = uiState.authError,
                isLoading = uiState.isAuthLoading,
                onClearError = viewModel::clearAuthError,
                onRegisterFirstAdmin = viewModel::registerFirstAdmin,
                onLogin = viewModel::login,
                modifier = Modifier.padding(innerPadding)
            )
        }
    } else {
        AuthenticatedShell(
            currentUser = currentUser,
            uiState = uiState,
            viewModel = viewModel,
            snackbarHostState = snackbarHostState
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUser: User,
    uiState: BamelkUiState,
    viewModel: BamelkViewModel,
    snackbarHostState: SnackbarHostState
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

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
    val matchCount = remember(visibleBuyers, visibleProperties, currentUser.dismissedMatches) {
        MatchingEngine.computeMatches(
            buyers = visibleBuyers,
            properties = visibleProperties,
            dismissedMatchIds = currentUser.dismissedMatches,
            tolerancePercent = 10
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
            gesturesEnabled = !isWide,
            drawerContent = {
                ModalDrawerSheet {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = currentUser.displayName.ifBlank { currentUser.name },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Text(
                        text = currentUser.role.labelFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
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
                    HorizontalDivider()
                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.logout()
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
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = currentTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                onClick = { viewModel.toggleDarkMode(!uiState.isDarkMode) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                    contentDescription = if (uiState.isDarkMode) "حالت روشن" else "حالت تاریک"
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
                },
                bottomBar = {
                    if (!isWide) {
                        NavigationBar {
                            bottomDestinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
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
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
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
                                onAddConsultant = viewModel::addConsultant,
                                onUpdatePermissions = viewModel::updateUserPermissions,
                                onDeleteConsultant = viewModel::deleteConsultant
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                currentUser = currentUser,
                                isDarkMode = uiState.isDarkMode,
                                onToggleDarkMode = viewModel::toggleDarkMode,
                                onUpdateProfile = viewModel::updateProfile,
                                onChangePassword = viewModel::changePassword,
                                onOpenTour = { showTourDialog = true },
                                onLogout = viewModel::logout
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
}
