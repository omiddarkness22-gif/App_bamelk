package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AuthHelper
import com.example.data.BackendMode
import com.example.data.CloudflareApiClient
import com.example.data.SessionPreferences
import com.example.notifications.BamelkNotificationHelper
import kotlinx.coroutines.launch

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun AuthScreen(
    preferences: SessionPreferences,
    firebaseAvailable: Boolean,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val savedCfUrl by preferences.cloudflareBaseUrl.collectAsStateWithLifecycle(
        initialValue = SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL
    )

    var selectedMode by rememberSaveable { mutableStateOf(BackendMode.CLOUDFLARE) }
    var isRegisterMode by rememberSaveable { mutableStateOf(false) }
    var showServerSettings by rememberSaveable { mutableStateOf(false) }

    var serverUrl by rememberSaveable { mutableStateOf(SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL) }
    var urlSeeded by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionStatusOk by remember { mutableStateOf<Boolean?>(null) }
    var connectionStatusMsg by remember { mutableStateOf<String?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    var notifGranted by remember {
        mutableStateOf(BamelkNotificationHelper.hasNotificationPermission(context))
    }
    var batteryUnrestricted by remember {
        mutableStateOf(BamelkNotificationHelper.isIgnoringBatteryOptimizations(context))
    }
    var autoRequestedNotif by rememberSaveable { mutableStateOf(false) }
    var runtimeNotifAttempted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(savedCfUrl) {
        if (!urlSeeded && savedCfUrl.isNotBlank()) {
            serverUrl = savedCfUrl
            urlSeeded = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifGranted = BamelkNotificationHelper.hasNotificationPermission(context)
                batteryUnrestricted = BamelkNotificationHelper.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        runtimeNotifAttempted = true
        notifGranted = granted || BamelkNotificationHelper.hasNotificationPermission(context)
        if (notifGranted) {
            BamelkNotificationHelper.ensureChannel(context)
        }
    }

    LaunchedEffect(Unit) {
        if (!autoRequestedNotif &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !BamelkNotificationHelper.hasNotificationPermission(context)
        ) {
            autoRequestedNotif = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_real_estate_hero_1796575813878),
                            contentDescription = "تصویر معرفی سامانه املاک باملک",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = 0.85f)
                                        )
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "دستیار هوشمند مشاوران املاک",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(18.dp)
                        ) {
                            Text(
                                text = "باملک",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "سامانه آنلاین و ابری مدیریت فایل و مشتریان املاک",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.94f)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "انتخاب سرور و ورود به حساب",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Backend selector chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedMode == BackendMode.CLOUDFLARE,
                                onClick = {
                                    selectedMode = BackendMode.CLOUDFLARE
                                    authError = null
                                },
                                leadingIcon = {
                                    Icon(Icons.Default.Dns, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("کلادفلر D1", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_cloudflare")
                            )
                            if (firebaseAvailable) {
                                FilterChip(
                                    selected = selectedMode == BackendMode.FIREBASE,
                                    onClick = {
                                        selectedMode = BackendMode.FIREBASE
                                        authError = null
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("فایربیس (گوگل)", maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("auth_mode_firebase")
                                )
                            }
                        }

                        if (!authError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = authError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (selectedMode == BackendMode.CLOUDFLARE) {
                            // Connected Web Database Status + Collapsible Server Settings
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CloudDone,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column {
                                                Text(
                                                    text = "متصل به دیتابیس وب‌اپلیکیشن باملک",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = serverUrl.removePrefix("https://"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = { showServerSettings = !showServerSettings },
                                            modifier = Modifier.testTag("cloudflare_toggle_server_settings")
                                        ) {
                                            Text(if (showServerSettings) "بستن" else "تنظیمات")
                                            Icon(
                                                imageVector = if (showServerSettings) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (showServerSettings) {
                                        OutlinedTextField(
                                            value = serverUrl,
                                            onValueChange = {
                                                serverUrl = it
                                                connectionStatusOk = null
                                                connectionStatusMsg = null
                                            },
                                            label = { Text("آدرس سرور باملک") },
                                            leadingIcon = { Icon(Icons.Default.Dns, contentDescription = null) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("cloudflare_server_url_input")
                                        )

                                        OutlinedButton(
                                            onClick = {
                                                authError = null
                                                isTestingConnection = true
                                                connectionStatusOk = null
                                                connectionStatusMsg = null
                                                scope.launch {
                                                    val normalized = CloudflareApiClient.normalizeHttpsBaseUrl(serverUrl)
                                                    if (normalized.isFailure) {
                                                        isTestingConnection = false
                                                        connectionStatusOk = false
                                                        connectionStatusMsg = normalized.exceptionOrNull()?.message
                                                        return@launch
                                                    }
                                                    val cleanUrl = normalized.getOrThrow()
                                                    serverUrl = cleanUrl
                                                    preferences.setCloudflareBaseUrl(cleanUrl)
                                                    CloudflareApiClient.checkHealth(cleanUrl).fold(
                                                        onSuccess = { health ->
                                                            connectionStatusOk = health.ok
                                                            connectionStatusMsg = health.message.ifBlank {
                                                                if (health.ok) "اتصال به سرور کلادفلر و D1 برقرار است."
                                                                else "سرور در دسترس است اما تنظیمات D1 یا AUTH_SECRET کامل نیست."
                                                            }
                                                        },
                                                        onFailure = { err ->
                                                            connectionStatusOk = false
                                                            connectionStatusMsg = err.message ?: "خطا در برقراری ارتباط با سرور کلادفلر"
                                                        }
                                                    )
                                                    isTestingConnection = false
                                                }
                                            },
                                            enabled = !isTestingConnection && serverUrl.isNotBlank(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("cloudflare_test_connection_button")
                                        ) {
                                            if (isTestingConnection) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Text("در حال بررسی اتصال...")
                                            } else {
                                                Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text("تست اتصال به سرور باملک")
                                            }
                                        }

                                        if (!connectionStatusMsg.isNullOrBlank()) {
                                            val ok = connectionStatusOk == true
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (ok) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                                                ),
                                                color = if (ok) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = connectionStatusMsg.orEmpty(),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (ok) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer,
                                                    modifier = Modifier.padding(10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Login / Register toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !isRegisterMode,
                                    onClick = {
                                        isRegisterMode = false
                                        authError = null
                                    },
                                    leadingIcon = {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("ورود") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cloudflare_tab_login")
                                )
                                FilterChip(
                                    selected = isRegisterMode,
                                    onClick = {
                                        isRegisterMode = true
                                        authError = null
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("ثبت‌نام جدید") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("cloudflare_tab_register")
                                )
                            }

                            if (isRegisterMode) {
                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text("نام و نام خانوادگی") },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cloudflare_display_name_input")
                                )
                            }

                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("نام کاربری (انگلیسی)") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cloudflare_username_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("رمز عبور") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "مخفی کردن رمز" else "نمایش رمز"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cloudflare_password_input")
                            )

                            if (isRegisterMode) {
                                Text(
                                    text = "نکته: اولین کاربری که در دیتابیس کلادفلر ثبت‌نام کند به‌طور خودکار «مدیر کل» می‌شود و کاربران بعدی به‌عنوان «مشاور» اضافه می‌شوند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Button(
                                onClick = {
                                    authError = null
                                    val normalized = CloudflareApiClient.normalizeHttpsBaseUrl(serverUrl)
                                    if (normalized.isFailure) {
                                        authError = normalized.exceptionOrNull()?.message
                                        return@Button
                                    }
                                    val cleanUrl = normalized.getOrThrow()
                                    val cleanUser = username.trim()
                                    if (isRegisterMode) {
                                        if (cleanUser.length < 3) {
                                            authError = "نام کاربری باید حداقل ۳ کاراکتر باشد."
                                            return@Button
                                        }
                                        if (password.length < 6) {
                                            authError = "رمز عبور باید حداقل ۶ کاراکتر باشد."
                                            return@Button
                                        }
                                    } else {
                                        if (cleanUser.isEmpty() || password.isEmpty()) {
                                            authError = "لطفاً نام کاربری و رمز عبور را وارد کنید."
                                            return@Button
                                        }
                                    }
                                    isLoading = true
                                    scope.launch {
                                        val res = if (isRegisterMode) {
                                            CloudflareApiClient.register(
                                                baseUrl = cleanUrl,
                                                username = cleanUser,
                                                password = password,
                                                displayName = displayName.trim().ifBlank { cleanUser }
                                            )
                                        } else {
                                            CloudflareApiClient.login(
                                                baseUrl = cleanUrl,
                                                username = cleanUser,
                                                password = password
                                            )
                                        }
                                        res.fold(
                                            onSuccess = { authResp ->
                                                preferences.saveCloudflareSession(
                                                    baseUrl = cleanUrl,
                                                    token = authResp.token,
                                                    userId = authResp.user.id,
                                                    username = authResp.user.displayName.ifBlank { authResp.user.name }
                                                )
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onFailure = { err ->
                                                isLoading = false
                                                authError = err.message ?: "خطا در احراز هویت با سرور کلادفلر"
                                            }
                                        )
                                    }
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("cloudflare_submit_auth_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("در حال ارتباط با کلادفلر...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = if (isRegisterMode) Icons.Default.PersonAdd else Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (isRegisterMode) "ثبت‌نام و ورود به کلادفلر" else "ورود با نام کاربری و رمز عبور",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            // Firebase Google Sign-In
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "برای همگام‌سازی لحظه‌ای روی سرور ابری فایربیس، با حساب گوگل خود وارد شوید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    authError = null
                                    isLoading = true
                                    AuthHelper.onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            scope.launch {
                                                preferences.setBackendMode(BackendMode.FIREBASE.key)
                                            }
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            authError = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isLoading = false
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("در حال ورود...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "ورود با حساب گوگل",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Required Permissions Setup Card (Notifications & Battery)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "دسترسی‌های لازم برای دریافت اعلان‌ها",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (notifGranted) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                        contentDescription = null,
                                        tint = if (notifGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "اعلان‌های سیستم (ناتیفیکیشن)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (notifGranted) "دسترسی اعلان فعال است" else "برای نمایش اعلان‌های تیمی و فایل‌ها",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (notifGranted) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "دسترسی اعلان فعال است",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        FilledTonalButton(
                                            onClick = {
                                                val activity = context.findActivity()
                                                val canAskRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                    (!runtimeNotifAttempted || (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)))
                                                if (canAskRuntime) {
                                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    BamelkNotificationHelper.openNotificationSettings(context)
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("auth_request_notification_button")
                                        ) {
                                            Text("اجازه اعلان")
                                        }
                                    }
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (batteryUnrestricted) Icons.Default.BatteryChargingFull else Icons.Default.BatteryAlert,
                                        contentDescription = null,
                                        tint = if (batteryUnrestricted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "فعالیت پس‌زمینه (باتری)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (batteryUnrestricted) {
                                                "بدون محدودیت باتری فعال است"
                                            } else {
                                                "برای دریافت اعلان هنگام بسته بودن برنامه، «باملک» را روی بدون محدودیت بگذارید."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (batteryUnrestricted) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "بدون محدودیت باتری فعال است",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    } else {
                                        FilledTonalButton(
                                            onClick = {
                                                BamelkNotificationHelper.openBatteryOptimizationSettings(context)
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("auth_request_battery_button")
                                        ) {
                                            Text("تنظیم باتری")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "طراحی و توسعه توسط امید امیدیان فرد",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
