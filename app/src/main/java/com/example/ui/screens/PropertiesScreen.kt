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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.OpenInFull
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.SessionPreferences
import com.example.data.TransactionType
import com.example.data.User
import com.example.data.UserRole
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PropertyImage
import com.example.util.PersianFormatters
import kotlinx.coroutines.launch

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

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { SessionPreferences(context) }
    val favoritePropertyIds by preferences.favoritePropertyIds.collectAsStateWithLifecycle(initialValue = emptySet())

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
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProperties, key = { it.id }) { prop ->
                        val isOwner = prop.ownerId == currentUser.id
                        val isExpired = prop.status == PropertyStatus.AVAILABLE &&
                            (nowMillis - prop.createdAt) >= thirtyDaysMillis
                        val isFavorite = prop.id in favoritePropertyIds

                        PropertyCard(
                            property = prop,
                            isOwner = isOwner,
                            isExpired = isExpired,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                scope.launch { preferences.toggleFavoriteProperty(prop.id) }
                            },
                            onClick = { viewingProperty = prop },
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
            onTogglePrivate = {
                onSaveProperty(freshProp.copy(isPrivate = !freshProp.isPrivate), false)
            },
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
    isOwner: Boolean,
    isExpired: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onRenew: () -> Unit,
    onDelete: () -> Unit
) {
    val validImages = remember(property.images) {
        property.images.map { it.trim() }.filter { it.isNotEmpty() }
    }
    val firstImg = validImages.firstOrNull()

    val subtitleText = remember(property.address, property.description, property.type, property.transactionType) {
        val locationOrDesc = property.address?.trim()?.takeIf { it.isNotBlank() }
            ?: property.description.trim().takeIf { it.isNotBlank() }
            ?: property.type.labelFa
        "$locationOrDesc · ${property.transactionType.labelFa}"
    }

    val priceLabel = remember(property.transactionType, property.price, property.deposit, property.rent) {
        if (property.transactionType == TransactionType.SALE) {
            PersianFormatters.formatPriceToman(property.price)
        } else {
            val dep = property.deposit ?: 0L
            val rent = property.rent ?: 0L
            when {
                dep > 0L && rent > 0L ->
                    "${PersianFormatters.formatShortPriceCompact(dep)} رهن · ${PersianFormatters.formatShortPriceCompact(rent)} اجاره"
                dep > 0L -> "رهن ${PersianFormatters.formatPriceToman(dep)}"
                rent > 0L -> "اجاره ${PersianFormatters.formatPriceToman(rent)}"
                else -> "توافقی"
            }
        }
    }

    val specItems = remember(property.rooms, property.yearBuilt, property.floor, property.area) {
        buildList {
            val validRooms = property.rooms?.takeIf { it > 0 }
            val validYear = property.yearBuilt?.takeIf { it > 1200 }
            val validFloor = property.floor?.takeIf { it >= 0 }
            val validArea = property.area?.takeIf { it > 0.0 }

            if (validRooms != null) {
                add(Icons.Outlined.Bed to "${PersianFormatters.formatInt(validRooms)} خواب")
            }
            if (validYear != null) {
                add(Icons.Outlined.CalendarToday to PersianFormatters.toPersianDigits(validYear.toString()))
            } else if (validFloor != null) {
                val floorLabel = if (validFloor == 0) "همکف" else "طبقه ${PersianFormatters.formatInt(validFloor)}"
                add(Icons.Outlined.Layers to floorLabel)
            }
            if (validArea != null) {
                add(Icons.Outlined.OpenInFull to "${PersianFormatters.formatNumber(validArea.toLong())} متر")
            }
        }
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("property_card_${property.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Start (Right in RTL): Rounded square thumbnail or building placeholder
                Box(
                    modifier = Modifier
                        .size(102.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    contentAlignment = Alignment.Center
                ) {
                    if (firstImg != null) {
                        var imageLoaded by remember(firstImg) { mutableStateOf(false) }
                        PropertyImage(
                            rawImage = firstImg,
                            contentDescription = property.title,
                            contentScale = ContentScale.Crop,
                            placeholderIconSize = 32.dp,
                            showPlaceholderOnEmptyOrError = false,
                            onLoadedStateChange = { imageLoaded = it },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (!imageLoaded) {
                            Icon(
                                imageVector = Icons.Outlined.Apartment,
                                contentDescription = property.title,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Apartment,
                            contentDescription = property.title,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Top-Start (top-right in RTL): photo count badge e.g. ۵+
                    if (validImages.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                        ) {
                            Text(
                                text = "${PersianFormatters.formatInt(validImages.size)}+",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Tiny lock badge when private
                    if (property.isPrivate) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "خصوصی",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(12.dp)
                            )
                        }
                    }

                    // Compact status overlay when Sold / Rented
                    if (property.status != PropertyStatus.AVAILABLE) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        ) {
                            Text(
                                text = property.status.labelFa,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onError,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // Middle: Title, Address · Transaction, Emerald Price, Compact Specs
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = property.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = priceLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (specItems.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            specItems.forEach { (icon, label) ->
                                CompactSpecItem(icon = icon, label = label)
                            }
                        }
                    }
                }

                // End (Left in RTL): Favorite heart button (48.dp touch target)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.Top)
                        .testTag("property_favorite_${property.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "حذف از علاقه‌مندی" else "افزودن به علاقه‌مندی",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            if (isExpired && isOwner) {
                Surface(
                    shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "مهلت ۳۰ روزه تمام شده",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(
                                onClick = onRenew,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("renew_property_${property.id}")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("تمدید", style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                onClick = onDelete,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("حذف", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactSpecItem(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
