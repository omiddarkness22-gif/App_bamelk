package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Property
import com.example.data.PropertyLocation
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.data.UserRole
import com.example.ui.components.ContactPickerIconButton
import com.example.ui.components.OsmMapPickerView
import com.example.ui.components.PriceOutlinedField
import com.example.ui.components.PropertyImage
import com.example.ui.components.dialPhone
import com.example.ui.components.shareText
import com.example.util.PersianFormatters
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertyDetailsDialog(
    property: Property,
    currentUser: User,
    ownerUser: User?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStatusChange: (PropertyStatus) -> Unit,
    onDismiss: () -> Unit,
    onTogglePrivate: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isOwner = property.ownerId == currentUser.id
    val canManage = isOwner || currentUser.role == UserRole.ADMIN
    val consultantDisplayName = ownerUser?.displayName?.ifBlank { ownerUser.name } ?: "مشاور باملک"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = property.title,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        IconButton(
                            onClick = {
                                shareText(
                                    context,
                                    PersianFormatters.buildPropertyShareText(property, consultantDisplayName)
                                )
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("share_property_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "اشتراک‌گذاری ملک")
                        }
                        if (canManage) {
                            if (onTogglePrivate != null) {
                                IconButton(
                                    onClick = onTogglePrivate,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("toggle_private_property_button")
                                ) {
                                    Icon(
                                        imageVector = if (property.isPrivate) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                        contentDescription = if (property.isPrivate) "تغییر به عمومی" else "تغییر به خصوصی",
                                        tint = if (property.isPrivate) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_property_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "ویرایش ملک")
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_property_button")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف ملک",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "بستن")
                        }
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Images Pager
                    if (property.images.isNotEmpty()) {
                        val pagerState = rememberPagerState(pageCount = { property.images.size })
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.25.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        ) {
                            HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                                val imgPath = property.images[page]
                                PropertyImage(
                                    rawImage = imgPath,
                                    contentDescription = "تصویر ملک ${page + 1}",
                                    contentScale = ContentScale.Crop,
                                    placeholderIconSize = 48.dp,
                                    showErrorDiagnostic = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (property.images.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.5f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    repeat(property.images.size) { index ->
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (pagerState.currentPage == index) Color.White
                                                    else Color.White.copy(alpha = 0.4f)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Price & Transaction Chips
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${property.type.labelFa} • ${property.transactionType.labelFa}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (property.transactionType == TransactionType.SALE) {
                                Text(
                                    text = PersianFormatters.formatPriceToman(property.price),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Text(
                                    text = "رهن: ${PersianFormatters.formatPriceToman(property.deposit)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "اجاره: ${PersianFormatters.formatPriceToman(property.rent)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Status Changer for owner/admin
                    if (canManage) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("وضعیت فایل:", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PropertyStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = property.status == st,
                                        onClick = { onStatusChange(st) },
                                        label = { Text(st.labelFa) }
                                    )
                                }
                            }
                        }
                    }

                    // Specs grid
                    val specs = listOfNotNull(
                        property.area?.let { "متراژ" to "${PersianFormatters.formatInt(it.toInt())} متر" },
                        property.yearBuilt?.let { "سال ساخت" to PersianFormatters.toPersianDigits(it.toString()) },
                        property.rooms?.let { "تعداد اتاق" to PersianFormatters.formatInt(it) },
                        property.floor?.let { "طبقه" to PersianFormatters.formatInt(it) },
                        property.unitPosition?.takeIf { it.isNotBlank() }?.let { "جهت / واحد" to it },
                        property.documentType?.takeIf { it.isNotBlank() }?.let { "نوع سند" to it },
                        property.occupancyStatus?.takeIf { it.isNotBlank() }?.let { "وضعیت سکونت" to it },
                        property.heatingSystem?.takeIf { it.isNotBlank() }?.let { "سرمایش/گرمایش" to it },
                        property.floorMaterial?.takeIf { it.isNotBlank() }?.let { "کف‌پوش" to it },
                        property.facadeType?.takeIf { it.isNotBlank() }?.let { "نما" to it }
                    )
                    if (specs.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            specs.forEach { (k, v) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Text(
                                        text = "$k: $v",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Amenities
                    val amenities = listOfNotNull(
                        if (property.elevator) "آسانسور" else null,
                        if (property.parking) "پارکینگ" else null,
                        if (property.storage) "انباری" else null
                    )
                    if (amenities.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            amenities.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Address & Description
                    property.address?.takeIf { it.isNotBlank() }?.let { addr ->
                        Column {
                            Text("آدرس:", style = MaterialTheme.typography.labelLarge)
                            Text(addr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (property.description.isNotBlank()) {
                        Column {
                            Text("توضیحات:", style = MaterialTheme.typography.labelLarge)
                            Text(property.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    // Owner contact masking
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isOwner) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "اطلاعات مالک (محرمانه)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = property.propertyOwnerName?.ifBlank { "ثبت نشده" } ?: "ثبت نشده",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!property.propertyOwnerPhone.isNullOrBlank()) {
                                        Text(
                                            text = PersianFormatters.toPersianDigits(property.propertyOwnerPhone),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (!property.propertyOwnerPhone.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = { dialPhone(context, property.propertyOwnerPhone) },
                                        modifier = Modifier.testTag("call_property_owner_button")
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("تماس")
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "فایل همکار ($consultantDisplayName) • شماره مالک محرمانه است",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Read-only Map
                    property.location?.let { loc ->
                        Text("موقعیت روی نقشه:", style = MaterialTheme.typography.labelLarge)
                        OsmMapPickerView(
                            location = loc,
                            readOnly = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertyFormDialog(
    existing: Property?,
    ownerId: String,
    onImportImages: suspend (List<android.net.Uri>) -> List<String>,
    onSave: (Property) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: PropertyType.APARTMENT) }
    var transactionType by remember { mutableStateOf(existing?.transactionType ?: TransactionType.SALE) }
    var priceText by remember { mutableStateOf(existing?.price?.takeIf { it > 0 }?.toString() ?: "") }
    var depositText by remember { mutableStateOf(existing?.deposit?.takeIf { it > 0 }?.toString() ?: "") }
    var rentText by remember { mutableStateOf(existing?.rent?.takeIf { it > 0 }?.toString() ?: "") }
    var areaText by remember { mutableStateOf(existing?.area?.toInt()?.toString() ?: "") }
    var yearBuiltText by remember { mutableStateOf(existing?.yearBuilt?.toString() ?: "") }
    var roomsText by remember { mutableStateOf(existing?.rooms?.toString() ?: "") }
    var floorText by remember { mutableStateOf(existing?.floor?.toString() ?: "") }
    var unitPosition by remember { mutableStateOf(existing?.unitPosition ?: "") }
    var documentType by remember { mutableStateOf(existing?.documentType ?: "سند تک‌برگ") }
    var occupancyStatus by remember { mutableStateOf(existing?.occupancyStatus ?: "تخلیه") }
    var heatingSystem by remember { mutableStateOf(existing?.heatingSystem ?: "") }
    var floorMaterial by remember { mutableStateOf(existing?.floorMaterial ?: "") }
    var facadeType by remember { mutableStateOf(existing?.facadeType ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var ownerName by remember { mutableStateOf(existing?.propertyOwnerName ?: "") }
    var ownerPhone by remember { mutableStateOf(existing?.propertyOwnerPhone ?: "") }
    var elevator by remember { mutableStateOf(existing?.elevator ?: false) }
    var parking by remember { mutableStateOf(existing?.parking ?: false) }
    var storage by remember { mutableStateOf(existing?.storage ?: false) }
    var isPrivate by remember { mutableStateOf(existing?.isPrivate ?: false) }
    var location by remember { mutableStateOf<PropertyLocation?>(existing?.location) }
    var images by remember { mutableStateOf(existing?.images ?: emptyList()) }
    var showDocMenu by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val remaining = (10 - images.size).coerceAtLeast(1)
                val imported = onImportImages(uris.take(remaining))
                images = (images + imported).distinct().take(10)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (existing == null) "ثبت ملک جدید" else "ویرایش مشخصات ملک",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "بستن")
                    }
                }
                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان آگهی / ملک *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("property_title_input")
                    )

                    Text("نوع معامله:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionType.entries.forEach { tx ->
                            FilterChip(
                                selected = transactionType == tx,
                                onClick = { transactionType = tx },
                                label = { Text(tx.labelFa) }
                            )
                        }
                    }

                    Text("نوع ملک:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PropertyType.entries.forEach { pt ->
                            FilterChip(
                                selected = type == pt,
                                onClick = { type = pt },
                                label = { Text(pt.labelFa) }
                            )
                        }
                    }

                    if (transactionType == TransactionType.SALE) {
                        PriceOutlinedField(
                            value = priceText,
                            onValueChange = { priceText = it },
                            label = "قیمت کل (تومان)",
                            testTag = "property_price_input"
                        )
                    } else {
                        PriceOutlinedField(
                            value = depositText,
                            onValueChange = { depositText = it },
                            label = "مبلغ رهن / ودیعه (تومان)",
                            testTag = "property_deposit_input"
                        )
                        PriceOutlinedField(
                            value = rentText,
                            onValueChange = { rentText = it },
                            label = "اجاره ماهانه (تومان)",
                            testTag = "property_rent_input"
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = areaText,
                            onValueChange = { areaText = it.filter { c -> c.isDigit() } },
                            label = { Text("متراژ (متر)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (type != PropertyType.LAND) {
                            OutlinedTextField(
                                value = yearBuiltText,
                                onValueChange = { yearBuiltText = it.filter { c -> c.isDigit() } },
                                label = { Text("سال ساخت") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (type == PropertyType.APARTMENT || type == PropertyType.VILLA) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = roomsText,
                                onValueChange = { roomsText = it.filter { c -> c.isDigit() } },
                                label = { Text("تعداد اتاق") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (type == PropertyType.APARTMENT) {
                                OutlinedTextField(
                                    value = floorText,
                                    onValueChange = { floorText = it.filter { c -> c.isDigit() } },
                                    label = { Text("طبقه") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (type == PropertyType.APARTMENT) {
                        OutlinedTextField(
                            value = unitPosition,
                            onValueChange = { unitPosition = it },
                            label = { Text("جهت واحد (مثلاً جلو / پشت / دو نبش)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    ExposedDropdownMenuBox(
                        expanded = showDocMenu,
                        onExpandedChange = { showDocMenu = it }
                    ) {
                        OutlinedTextField(
                            value = documentType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("نوع سند") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showDocMenu) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = showDocMenu,
                            onDismissRequest = { showDocMenu = false }
                        ) {
                            listOf("سند تک‌برگ", "قولنامه‌ای", "اوقافی", "مشاع", "در دست اقدام").forEach { doc ->
                                DropdownMenuItem(
                                    text = { Text(doc) },
                                    onClick = {
                                        documentType = doc
                                        showDocMenu = false
                                    }
                                )
                            }
                        }
                    }

                    if (type != PropertyType.LAND) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = occupancyStatus,
                                onValueChange = { occupancyStatus = it },
                                label = { Text("وضعیت سکونت") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = facadeType,
                                onValueChange = { facadeType = it },
                                label = { Text("نوع نما") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = heatingSystem,
                                onValueChange = { heatingSystem = it },
                                label = { Text("گرمایش/سرمایش") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = floorMaterial,
                                onValueChange = { floorMaterial = it },
                                label = { Text("کف‌پوش") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (type == PropertyType.APARTMENT) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = elevator, onCheckedChange = { elevator = it })
                                    Text("آسانسور")
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = parking, onCheckedChange = { parking = it })
                                Text("پارکینگ")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = storage, onCheckedChange = { storage = it })
                                Text("انباری")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("آدرس و محله (مثلاً دزفول، فرهنگ‌شهر)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("نام مالک") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ownerPhone,
                            onValueChange = { ownerPhone = it },
                            label = { Text("تلفن مالک") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        ContactPickerIconButton(
                            onPicked = { pickedName, pickedPhone ->
                                if (!pickedName.isNullOrBlank()) ownerName = pickedName
                                if (!pickedPhone.isNullOrBlank()) ownerPhone = pickedPhone
                            },
                            testTag = "property_owner_contact_picker"
                        )
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("توضیحات تکمیلی") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Photo Picker
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("تصاویر ملک (${PersianFormatters.formatInt(images.size)}):", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(
                            onClick = {
                                imagePicker.launch(arrayOf("image/*"))
                            },
                            modifier = Modifier.testTag("pick_property_images_button")
                        ) {
                            Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("افزودن عکس")
                        }
                    }

                    if (images.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(images) { imgPath ->
                                Box(modifier = Modifier.size(84.dp)) {
                                    PropertyImage(
                                        rawImage = imgPath,
                                        contentDescription = "پیش‌نمایش تصویر ملک",
                                        contentScale = ContentScale.Crop,
                                        placeholderIconSize = 28.dp,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    )
                                    IconButton(
                                        onClick = { images = images.filterNot { it == imgPath } },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(26.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "حذف عکس",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Text("موقعیت روی نقشه (اختیاری):", style = MaterialTheme.typography.labelLarge)
                    OsmMapPickerView(
                        location = location,
                        onLocationChange = { location = it },
                        readOnly = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("فایل خصوصی", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "در صورت فعال بودن، همکاران این فایل را نمی‌بینند.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("انصراف")
                    }
                    Button(
                        onClick = {
                            val built = Property(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                title = title.trim(),
                                type = type,
                                transactionType = transactionType,
                                price = if (transactionType == TransactionType.SALE) priceText.toLongOrNull() ?: 0L else 0L,
                                deposit = if (transactionType == TransactionType.RENT) depositText.toLongOrNull() else null,
                                rent = if (transactionType == TransactionType.RENT) rentText.toLongOrNull() else null,
                                description = description.trim(),
                                location = location,
                                ownerId = existing?.ownerId ?: ownerId,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                                status = existing?.status ?: PropertyStatus.AVAILABLE,
                                images = images,
                                area = areaText.toDoubleOrNull(),
                                yearBuilt = yearBuiltText.toIntOrNull(),
                                address = address.trim().ifBlank { null },
                                isPrivate = isPrivate,
                                propertyOwnerName = ownerName.trim().ifBlank { null },
                                propertyOwnerPhone = ownerPhone.trim().ifBlank { null },
                                occupancyStatus = occupancyStatus.trim().ifBlank { null },
                                documentType = documentType.trim().ifBlank { null },
                                heatingSystem = heatingSystem.trim().ifBlank { null },
                                floorMaterial = floorMaterial.trim().ifBlank { null },
                                facadeType = facadeType.trim().ifBlank { null },
                                rooms = roomsText.toIntOrNull(),
                                floor = floorText.toIntOrNull(),
                                unitPosition = unitPosition.trim().ifBlank { null },
                                elevator = elevator,
                                parking = parking,
                                storage = storage
                            )
                            onSave(built)
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .weight(2f)
                            .testTag("save_property_button")
                    ) {
                        Text(if (existing == null) "ثبت ملک" else "ذخیره تغییرات")
                    }
                }
            }
        }
    }
}
