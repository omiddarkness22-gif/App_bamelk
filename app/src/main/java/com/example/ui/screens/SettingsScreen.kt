package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.BuildConfig
import com.example.util.PersianFormatters
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.BackendMode
import com.example.data.BiometricHelper
import com.example.data.User
import com.example.notifications.BamelkNotificationHelper

@Composable
fun SettingsScreen(
    currentUser: User,
    backendMode: BackendMode,
    cloudflareBaseUrl: String,
    biometricLockEnabled: Boolean,
    themeMode: String,
    onSelectThemeMode: (String) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onShowMessage: (String) -> Unit,
    onUpdateProfile: (displayName: String, email: String, emailNotifications: Boolean) -> Unit,
    onOpenTour: () -> Unit,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdates: () -> Unit = {},
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var displayName by remember(currentUser.id, currentUser.displayName) { mutableStateOf(currentUser.displayName) }
    var email by remember(currentUser.id, currentUser.email) { mutableStateOf(currentUser.email) }
    var emailNotifications by remember(currentUser.id, currentUser.emailNotificationsEnabled) {
        mutableStateOf(currentUser.emailNotificationsEnabled)
    }
    var systemNotifEnabled by remember {
        mutableStateOf(BamelkNotificationHelper.hasNotificationPermission(context))
    }
    var batteryUnrestricted by remember {
        mutableStateOf(BamelkNotificationHelper.isIgnoringBatteryOptimizations(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemNotifEnabled = BamelkNotificationHelper.hasNotificationPermission(context)
                batteryUnrestricted = BamelkNotificationHelper.isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        systemNotifEnabled = BamelkNotificationHelper.hasNotificationPermission(context)
        if (systemNotifEnabled) {
            BamelkNotificationHelper.schedulePeriodicSync(context)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Appearance Theme Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("ظاهر و تم برنامه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "نمای روز برای کار در فضای باز و نور زیاد، یا نمای شب برای راحتی چشم.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple("dark", "شب (تیره)", Icons.Default.DarkMode),
                            Triple("light", "روز (روشن)", Icons.Default.LightMode),
                            Triple("system", "خودکار", Icons.Default.BrightnessAuto)
                        )
                        options.forEach { (key, label, icon) ->
                            val selected = themeMode == key
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectThemeMode(key) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_$key")
                            )
                        }
                    }
                }
            }
        }

        // Profile Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("مشخصات کاربری", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "نقش فعلی: ${currentUser.role.labelFa} • ${backendMode.labelFa}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (backendMode == BackendMode.CLOUDFLARE && cloudflareBaseUrl.isNotBlank()) {
                                Text(
                                    text = "سرور متصل: $cloudflareBaseUrl",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("نام نمایشی (نام در متن اشتراک‌گذاری)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_display_name_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("ایمیل") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_email_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("دریافت خلاصه اعلان‌ها", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = emailNotifications, onCheckedChange = { emailNotifications = it })
                    }

                    Button(
                        onClick = { onUpdateProfile(displayName, email, emailNotifications) },
                        modifier = Modifier.fillMaxWidth().testTag("settings_save_profile_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ذخیره مشخصات")
                    }
                }
            }
        }

        // System Notifications Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (systemNotifEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = if (systemNotifEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "نوتیفیکیشن سیستمی گوشی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (systemNotifEnabled) {
                            "اعلان سیستمی فعال است؛ پیام‌های جدید و فایل‌های همکاران به‌صورت لحظه‌ای در زمان باز بودن برنامه و به‌صورت دوره‌ای (حدود هر ۱۵ دقیقه) در پس‌زمینه نمایش داده می‌شوند."
                        } else {
                            "دسترسی اعلان سیستمی غیرفعال است. برای دریافت هشدار روی نوار بالای گوشی هنگام بسته بودن برنامه، مجوز اعلان را فعال کنید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !systemNotifEnabled) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                BamelkNotificationHelper.openNotificationSettings(context)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_system_notifications_button")
                    ) {
                        Text(if (systemNotifEnabled) "تنظیمات اعلان در سیستم" else "فعال‌سازی اعلان سیستمی")
                    }
                    OutlinedButton(
                        onClick = {
                            BamelkNotificationHelper.openBatteryOptimizationSettings(context)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("settings_battery_optimization_button")
                    ) {
                        Text(
                            if (batteryUnrestricted) {
                                "باتری پس‌زمینه: بدون محدودیت (تنظیم مجدد)"
                            } else {
                                "تنظیم باتری پس‌زمینه (بدون محدودیت)"
                            }
                        )
                    }
                }
            }
        }

        // Biometric Unlock Card
        item {
            val biometricsAvailable = remember(context) { BiometricHelper.canUseBiometrics(context) }
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = if (biometricLockEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "قفل و ورود با اثر انگشت",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = if (biometricsAvailable) {
                            "پس از ورود اول به حساب، در اجراهای بعدی می‌توانید با اثر انگشت یا قفل گوشی وارد برنامه شوید."
                        } else {
                            "در این دستگاه اثر انگشت یا قفل صفحه تنظیم نشده است."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (biometricLockEnabled) "ورود با اثر انگشت فعال است" else "فعال‌سازی ورود با اثر انگشت",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = biometricLockEnabled,
                            onCheckedChange = { shouldEnable ->
                                if (shouldEnable) {
                                    if (!BiometricHelper.canUseBiometrics(context)) {
                                        onShowMessage("اثر انگشت یا قفل صفحه روی گوشی تنظیم نشده است.")
                                    } else {
                                        BiometricHelper.authenticate(
                                            context = context,
                                            title = "فعال‌سازی ورود با اثر انگشت",
                                            subtitle = "برای فعال شدن قفل برنامه اثر انگشت خود را تایید کنید",
                                            onSuccess = {
                                                onToggleBiometricLock(true)
                                                onShowMessage("ورود با اثر انگشت فعال شد.")
                                            },
                                            onError = { err ->
                                                onShowMessage(err)
                                            }
                                        )
                                    }
                                } else {
                                    onToggleBiometricLock(false)
                                    onShowMessage("ورود با اثر انگشت غیرفعال شد.")
                                }
                            },
                            modifier = Modifier.testTag("settings_biometric_switch")
                        )
                    }
                }
            }
        }

        // App Version & Update Check Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "به‌روزرسانی برنامه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ) {
                            Text(
                                text = "نسخه ${PersianFormatters.toPersianDigits(BuildConfig.VERSION_NAME)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "نسخه‌های جدید بدون نیاز به حذف نسخه قبلی، مستقیم روی برنامه نصب می‌شوند و اطلاعات شما حفظ می‌گردد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !isCheckingUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_check_update_button")
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("در حال بررسی...")
                        } else {
                            Icon(
                                imageVector = Icons.Default.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("بررسی آپدیت جدید")
                        }
                    }
                }
            }
        }

        // Tour Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenTour,
                        modifier = Modifier.fillMaxWidth().testTag("settings_open_tour_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("نمایش راهنمای استفاده از برنامه")
                    }
                }
            }
        }

        // Logout Card
        item {
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("خروج از حساب کاربری", fontWeight = FontWeight.Bold)
            }
        }
    }
}
