package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.data.UserRole
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PropertyImage
import com.example.util.PersianFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PropertiesScreen(
    currentUser: User,
    allUsers: List<User>,
    visibleProperties: List<Property>,
    consultantFilterId: String?,
    onClearConsultantFilter: () -> Unit,
    onImportImages: suspend (List<Uri>) -> List<String>,
    onSaveProperty: (Property, isNew: Boolean) -> Unit,
    onDeleteProperty: (String) -> Unit,
    onRenewProperty: (String) -> Unit,
    onStatusChange: (Property, PropertyStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTransaction by remember { mutableStateOf<TransactionType?>(null) }
    var selectedType by remember { mutableStateOf<PropertyType?>(null) }
    var onlyMine by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var priceRangeMillions by remember { mutableStateOf(0f..25_000f) }

    var showFormDialog by remember { mutableStateOf(false) }
    var editingProperty by remember { mutableStateOf<Property?>(null) }
    var viewingProperty by remember { mutableStateOf<Property?>(null) }
    var deletingProperty by remember { mutableStateOf<Property?>(null) }

    val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
    val nowMillis = System.currentTimeMillis()

    val filteredProperties = remember(
        visibleProperties,
        searchQuery,
        selectedTransaction,
        selectedType,
        onlyMine,
        consultantFilterId,
        priceRangeMillions,
        currentUser.id
    ) {
        visibleProperties.filter { prop ->
            val matchesConsultant = consultantFilterId == null || prop.ownerId == consultantFilterId
            val matchesMine = !onlyMine || prop.ownerId == currentUser.id
            val matchesTx = selectedTransaction == null || prop.transactionType == selectedTransaction
            val matchesType = selectedType == null || prop.type == selectedType
            val matchesSearch = searchQuery.isBlank() ||
                prop.title.contains(searchQuery, ignoreCase = true) ||
                prop.description.contains(searchQuery, ignoreCase = true) ||
                (prop.address?.contains(searchQuery, ignoreCase = true) == true)
            val relevantPrice = if (prop.transactionType == TransactionType.SALE) {
                prop.price
            } else {
                prop.deposit ?: 0L
            }
            val priceInMillions = relevantPrice.toFloat() / 1_000_000f
            val matchesPrice = priceRangeMillions == (0f..25_000f) ||
                (priceInMillions >= priceRangeMillions.start && priceInMillions <= priceRangeMillions.endInclusive)

            matchesConsultant && matchesMine && matchesTx && matchesType && matchesSearch && matchesPrice
        }.sortedByDescending { it.createdAt }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProperty = null
                    showFormDialog = true
                },
                modifier = Modifier.testTag("add_property_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "ثبت ملک جدید")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Compact Search & Filter Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "جستجوی عنوان، آدرس یا توضیحات...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("properties_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "پاک کردن جستجو",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showFilters) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (showFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        )
                    ) {
                        IconButton(
                            onClick = { showFilters = !showFilters },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("properties_toggle_filters")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "فیلتر پیشرفته",
                                tint = if (showFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                consultantFilterId?.let { cId ->
                    val colleague = allUsers.firstOrNull { it.id == cId }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "فیلتر همکار: ${colleague?.displayName ?: "همکار"}",
                                style = MaterialTheme.typography.labelLarge
                            )
                            IconButton(onClick = onClearConsultantFilter, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Default.Close, contentDescription = "حذف فیلتر همکار")
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showFilters) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = onlyMine,
                                    onClick = { onlyMine = !onlyMine },
                                    label = { Text("فقط فایل‌های من") }
                                )
                                TransactionType.entries.forEach { tx ->
                                    FilterChip(
                                        selected = selectedTransaction == tx,
                                        onClick = {
                                            selectedTransaction = if (selectedTransaction == tx) null else tx
                                        },
                                        label = { Text(tx.labelFa) }
                                    )
                                }
                                PropertyType.entries.forEach { pt ->
                                    FilterChip(
                                        selected = selectedType == pt,
                                        onClick = {
                                            selectedType = if (selectedType == pt) null else pt
                                        },
                                        label = { Text(pt.labelFa) }
                                    )
                                }
                            }

                            Text(
                                text = "محدوده قیمت / رهن: ${PersianFormatters.formatInt(priceRangeMillions.start.toInt())} تا ${PersianFormatters.formatInt(priceRangeMillions.endInclusive.toInt())} میلیون تومان",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RangeSlider(
                                value = priceRangeMillions,
                                onValueChange = { priceRangeMillions = it },
                                valueRange = 0f..25_000f
                            )
                        }
                    }
                }
            }

            if (filteredProperties.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "هیچ ملکی با این مشخصات یافت نشد.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredProperties, key = { it.id }) { prop ->
                        val isOwner = prop.ownerId == currentUser.id
                        val canManage = isOwner || currentUser.role == UserRole.ADMIN
                        val isExpired = prop.status == PropertyStatus.AVAILABLE &&
                            (nowMillis - prop.createdAt) >= thirtyDaysMillis
                        val owner = allUsers.firstOrNull { it.id == prop.ownerId }

                        PropertyCard(
                            property = prop,
                            ownerName = owner?.displayName?.ifBlank { owner.name } ?: "باملک",
                            isOwner = isOwner,
                            canManage = canManage,
                            isExpired = isExpired,
                            onClick = { viewingProperty = prop },
                            onEdit = {
                                editingProperty = prop
                                showFormDialog = true
                            },
                            onTogglePrivate = {
                                onSaveProperty(prop.copy(isPrivate = !prop.isPrivate), false)
                            },
                            onToggleContract = {
                                val nextStatus = if (prop.status == PropertyStatus.AVAILABLE) {
                                    if (prop.transactionType == TransactionType.SALE) PropertyStatus.SOLD else PropertyStatus.RENTED
                                } else {
                                    PropertyStatus.AVAILABLE
                                }
                                onStatusChange(prop, nextStatus)
                            },
                            onRenew = { onRenewProperty(prop.id) },
                            onDelete = { deletingProperty = prop }
                        )
                    }
                }
            }
        }
    }

    viewingProperty?.let { currentProp ->
        val freshProp = visibleProperties.firstOrNull { it.id == currentProp.id } ?: currentProp
        val owner = allUsers.firstOrNull { it.id == freshProp.ownerId }
        PropertyDetailsDialog(
            property = freshProp,
            currentUser = currentUser,
            ownerUser = owner,
            onEdit = {
                viewingProperty = null
                editingProperty = freshProp
                showFormDialog = true
            },
            onDelete = {
                viewingProperty = null
                deletingProperty = freshProp
            },
            onStatusChange = { st -> onStatusChange(freshProp, st) },
            onDismiss = { viewingProperty = null }
        )
    }

    if (showFormDialog) {
        PropertyFormDialog(
            existing = editingProperty,
            ownerId = currentUser.id,
            onImportImages = onImportImages,
            onSave = { built ->
                onSaveProperty(built, editingProperty == null)
                showFormDialog = false
                editingProperty = null
            },
            onDismiss = {
                showFormDialog = false
                editingProperty = null
            }
        )
    }

    deletingProperty?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف فایل ملک",
            message = "آیا از حذف ملک «${target.title}» مطمئن هستید؟",
            onConfirm = {
                onDeleteProperty(target.id)
                deletingProperty = null
            },
            onDismiss = { deletingProperty = null }
        )
    }
}

@Composable
private fun PropertyCard(
    property: Property,
    ownerName: String,
    isOwner: Boolean,
    canManage: Boolean,
    isExpired: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onTogglePrivate: () -> Unit,
    onToggleContract: () -> Unit,
    onRenew: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("property_card_${property.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 1. Top Media Area (always displayed — photo or sleek placeholder matching web design)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(192.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surfaceContainerHighest,
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        )
                    )
            ) {
                val validImages = remember(property.images) {
                    property.images.map { it.trim() }.filter { it.isNotEmpty() }
                }
                val firstImg = validImages.firstOrNull()
                var imageLoaded by remember(firstImg) { mutableStateOf(false) }

                PropertyImage(
                    rawImage = firstImg,
                    contentDescription = property.title,
                    contentScale = ContentScale.Crop,
                    placeholderIconSize = 56.dp,
                    showPlaceholderOnEmptyOrError = true,
                    onLoadedStateChange = { imageLoaded = it },
                    modifier = Modifier.fillMaxSize()
                )
                if (imageLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.12f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                }

                // Top-Start (Right in RTL): Property Type Pill + Optional Private Badge
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shadowElevation = 2.dp
                    ) {
                        Text(
                            text = property.type.labelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                    }
                    if (property.isPrivate) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "خصوصی",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Bottom-End (Left in RTL): Transaction Type dark pill (فروش / رهن و اجاره)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.72f),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                ) {
                    Text(
                        text = property.transactionType.labelFa,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }

                // Bottom-Start (Right in RTL): Multi-image count pill when > 1 photo
                if (validImages.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhotoLibrary,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${PersianFormatters.formatInt(validImages.size)} تصویر",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                // Center status overlay if Sold / Rented
                if (property.status != PropertyStatus.AVAILABLE) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        Text(
                            text = property.status.labelFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            // 2. Center Details Area (Title, Large Full Emerald Price, Description)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = property.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val priceLabel = if (property.transactionType == TransactionType.SALE) {
                    PersianFormatters.formatPriceToman(property.price)
                } else {
                    val depText = PersianFormatters.formatPriceToman(property.deposit)
                    val rentText = if (property.rent != null && property.rent > 0L) {
                        " • اجاره ${PersianFormatters.formatPriceToman(property.rent)}"
                    } else {
                        " (رهن کامل)"
                    }
                    "رهن $depText$rentText"
                }

                Text(
                    text = priceLabel,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = property.description.trim().ifBlank { "بدون توضیحات اضافی..." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            // 3. Bottom Meta + Action Strip (Consultant + Date, Contract + Details + Edit/Privacy/Delete)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = ownerName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = PersianFormatters.formatShamsiDate(property.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Start (Right in RTL): ثبت قرارداد / بازگردانی
                    if (canManage) {
                        TextButton(
                            onClick = onToggleContract,
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("property_contract_${property.id}")
                        ) {
                            Text(
                                text = if (property.status == PropertyStatus.AVAILABLE) "ثبت قرارداد" else "بازگردانی به موجود",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (property.status == PropertyStatus.AVAILABLE) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                }
                            )
                        }
                    } else {
                        Text(
                            text = property.status.labelFa,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (property.status == PropertyStatus.AVAILABLE) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                    }

                    // Middle + End (Left in RTL): جزئیات + Edit / Privacy / Delete
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = onClick,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("property_details_${property.id}")
                        ) {
                            Text(
                                text = "جزئیات",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (canManage) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("property_edit_${property.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "ویرایش ملک",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onTogglePrivate,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("property_privacy_${property.id}")
                            ) {
                                Icon(
                                    imageVector = if (property.isPrivate) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (property.isPrivate) "تغییر به عمومی" else "تغییر به خصوصی",
                                    tint = if (property.isPrivate) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("property_delete_${property.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "حذف ملک",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (isExpired && isOwner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "مهلت ۳۰ روزه این فایل به پایان رسیده است.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onRenew,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("renew_property_${property.id}")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("تمدید ۳۰ روزه")
                                }
                                OutlinedButton(
                                    onClick = onDelete,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("حذف")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
