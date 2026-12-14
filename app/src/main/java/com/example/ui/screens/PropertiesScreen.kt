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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.ConfirmDeleteDialog
import com.example.util.PersianFormatters
import java.io.File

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
            // Search & Filter Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("جستجوی عنوان، آدرس یا توضیحات...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "پاک کردن جستجو")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("properties_search_input")
                    )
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
                                .size(52.dp)
                                .testTag("properties_toggle_filters")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterList,
                                contentDescription = "فیلتر پیشرفته",
                                tint = if (showFilters) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
                        val isExpired = prop.status == PropertyStatus.AVAILABLE &&
                            (nowMillis - prop.createdAt) >= thirtyDaysMillis
                        val owner = allUsers.firstOrNull { it.id == prop.ownerId }

                        PropertyCard(
                            property = prop,
                            ownerName = owner?.displayName?.ifBlank { owner.name } ?: "مشاور",
                            isOwner = isOwner,
                            isExpired = isExpired,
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
    isExpired: Boolean,
    onClick: () -> Unit,
    onRenew: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("property_card_${property.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Thumbnail & Badges
            if (property.images.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                ) {
                    val firstImg = property.images.first()
                    AsyncImage(
                        model = if (firstImg.startsWith("/")) File(firstImg) else firstImg,
                        contentDescription = property.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))
                                )
                            )
                    )
                    if (property.images.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Black.copy(alpha = 0.62f),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoLibrary,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "${PersianFormatters.formatInt(property.images.size)} تصویر",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    if (property.status != PropertyStatus.AVAILABLE) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = property.status.labelFa,
                                color = MaterialTheme.colorScheme.onError,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = property.transactionType.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = property.type.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (property.isPrivate) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        "خصوصی",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                    }

                    if (property.status != PropertyStatus.AVAILABLE && property.images.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = property.status.labelFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Text(
                    text = property.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (property.transactionType == TransactionType.SALE) {
                            PersianFormatters.formatShortCurrency(property.price)
                        } else {
                            "رهن ${PersianFormatters.formatShortCurrency(property.deposit)} • اجاره ${PersianFormatters.formatShortCurrency(property.rent)}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        property.area?.let { area ->
                            Text(
                                text = "${PersianFormatters.formatInt(area.toInt())} متر",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(" • ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (isOwner) "ثبت‌شده توسط شما" else "همکار: $ownerName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (property.location != null) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "دارای موقعیت نقشه",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (isExpired && isOwner) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth()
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
