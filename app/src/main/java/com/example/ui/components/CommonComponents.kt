package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.data.AppNotification
import com.example.util.PersianFormatters

@Composable
fun PriceOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    testTag: String = "price_field"
) {
    val parsedAmount = value.filter { it.isDigit() }.toLongOrNull()
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(input.filter { it.isDigit() })
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        supportingText = {
            if (parsedAmount != null && parsedAmount > 0L) {
                Text(
                    text = PersianFormatters.formatShortCurrency(parsedAmount),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            } else {
                Text("مبلغ را به تومان وارد کنید")
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
fun rememberZeroPermissionContactPicker(
    onContactPicked: (name: String?, phone: String?) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val dataUri = result.data?.data ?: return@rememberLauncherForActivityResult
        val (name, phone) = readPickedPhoneContact(context, dataUri)
        onContactPicked(name, phone)
    }
    return {
        val intent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        launcher.launch(intent)
    }
}

private fun readPickedPhoneContact(context: Context, uri: Uri): Pair<String?, String?> {
    return runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                val rawPhone = if (phoneIdx >= 0) cursor.getString(phoneIdx) else null
                val normalizedPhone = rawPhone
                    ?.replace("\\s+".toRegex(), "")
                    ?.replace("-", "")
                    ?.replace("+98", "0")
                name to normalizedPhone
            } else {
                null to null
            }
        } ?: (null to null)
    }.getOrElse { null to null }
}

@Composable
fun ContactPickerIconButton(
    onPicked: (name: String?, phone: String?) -> Unit,
    testTag: String = "contact_picker_button"
) {
    val launchPicker = rememberZeroPermissionContactPicker(onPicked)
    IconButton(
        onClick = launchPicker,
        modifier = Modifier
            .size(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Default.Contacts,
            contentDescription = "انتخاب از مخاطبین",
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

fun dialPhone(context: Context, phone: String) {
    val clean = phone.trim()
    if (clean.isEmpty()) return
    val intent = Intent(Intent.ACTION_DIAL, "tel:$clean".toUri())
    context.startActivity(intent)
}

fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, url.toUri())
    context.startActivity(intent)
}

fun shareText(context: Context, text: String, title: String = "اشتراک‌گذاری مشخصات ملک") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String = "حذف",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "هشدار حذف",
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_button")
            ) {
                Text("انصراف")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    notifications: List<AppNotification>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "اعلان‌ها (${PersianFormatters.formatInt(notifications.size)})",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Row {
                    if (notifications.any { !it.read }) {
                        IconButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.testTag("mark_all_notifications_read")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = "خواندن همه اعلان‌ها",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (notifications.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAll,
                            modifier = Modifier.testTag("clear_all_notifications")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "پاک کردن همه اعلان‌ها",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "اعلان جدیدی وجود ندارد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications, key = { it.id }) { notif ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (notif.read) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary
                            ),
                            color = if (notif.read) {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            contentColor = if (notif.read) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (!notif.read) onMarkRead(notif.id) }
                                .testTag("notification_item_${notif.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (notif.read) Color.Transparent
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = notif.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (notif.read) FontWeight.Normal else FontWeight.SemiBold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = PersianFormatters.formatShamsiDateTime(notif.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

private data class TourStep(
    val title: String,
    val description: String,
    val icon: ImageVector
)

@Composable
fun ProductTourDialog(
    onFinish: () -> Unit,
    onDismiss: () -> Unit
) {
    val steps = remember {
        listOf(
            TourStep(
                title = "به باملک خوش آمدید!",
                description = "دستیار جامع و آنلاین مدیریت املاک شما برای ثبت فایل‌ها، مدیریت متقاضیان، تطبیق هوشمند و برنامه‌ریزی بازدیدها.",
                icon = Icons.Default.HomeWork
            ),
            TourStep(
                title = "داشبورد و یادداشت‌ها",
                description = "شمارش معکوس بازدید بعدی، نمودارهای تحلیل قیمت و تقاضای بازار دزفول، و یادداشت‌های شخصی شما در یک نگاه.",
                icon = Icons.Default.Dashboard
            ),
            TourStep(
                title = "مدیریت جامع املاک",
                description = "فایل‌های فروش و اجاره را با تصاویر، مختصات نقشه و مشخصات کامل ثبت کنید. فایل‌ها پس از ۳۰ روز یادآور تمدید خودکار دارند.",
                icon = Icons.Default.Apartment
            ),
            TourStep(
                title = "مدیریت متقاضیان و CRM",
                description = "بودجه، نوع ملک مورد نظر و یادداشت‌های پیگیری خصوصی هر مشتری را ثبت کرده و با یک لمس در دیوار جستجو کنید.",
                icon = Icons.Default.Groups
            ),
            TourStep(
                title = "موتور تطبیق هوشمند",
                description = "املاک مناسب با بودجه متقاضیان با درصد تطابق محاسبه می‌شوند و می‌توانید با تاریخ شمسی قرار بازدید تنظیم کنید.",
                icon = Icons.Default.Handshake
            ),
            TourStep(
                title = "نقشه و چت داخلی تیم",
                description = "موقعیت فایل‌ها را روی نقشه تعاملی دزفول ببینید و با همکاران مجاز خود در چت داخلی گفتگو کنید.",
                icon = Icons.Default.Map
            )
        )
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val step = steps[currentIndex]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "راهنمای باملک (${PersianFormatters.formatInt(currentIndex + 1)}/${PersianFormatters.formatInt(steps.size)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "بستن راهنما")
                }
            }
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = step.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (idx == currentIndex) 20.dp else 6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == currentIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (currentIndex < steps.lastIndex) {
                        currentIndex++
                    } else {
                        onFinish()
                    }
                },
                modifier = Modifier.testTag("tour_next_button")
            ) {
                if (currentIndex == steps.lastIndex) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("شروع کار")
                } else {
                    Text("بعدی")
                }
            }
        },
        dismissButton = {
            if (currentIndex > 0) {
                OutlinedButton(
                    onClick = { currentIndex-- },
                    modifier = Modifier.testTag("tour_prev_button")
                ) {
                    Text("قبلی")
                }
            } else {
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.testTag("tour_skip_button")
                ) {
                    Text("رد شدن")
                }
            }
        }
    )
}
