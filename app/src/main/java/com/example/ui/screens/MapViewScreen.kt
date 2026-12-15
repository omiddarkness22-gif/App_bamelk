package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.OsmMultiPropertyMapView
import com.example.util.PersianFormatters

@Composable
fun MapViewScreen(
    currentUser: User,
    allUsers: List<User>,
    visibleProperties: List<Property>,
    onDeleteProperty: (String) -> Unit,
    onStatusChange: (Property, PropertyStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTransaction by remember { mutableStateOf<TransactionType?>(null) }
    var activeTypes by remember { mutableStateOf(PropertyType.entries.toSet()) }
    var selectedProperty by remember { mutableStateOf<Property?>(null) }
    var deletingProperty by remember { mutableStateOf<Property?>(null) }

    val mappedProperties = remember(visibleProperties, selectedTransaction, activeTypes) {
        visibleProperties.filter { prop ->
            prop.location != null &&
                (selectedTransaction == null || prop.transactionType == selectedTransaction) &&
                activeTypes.contains(prop.type)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned top filter panel with high zIndex; map container below is hardware-clipped
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(2f)
                .testTag("map_filters_panel")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text(
                                text = "${PersianFormatters.formatInt(mappedProperties.size)} موقعیت",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        FilterChip(
                            selected = selectedTransaction == null,
                            onClick = { selectedTransaction = null },
                            label = { Text("همه") },
                            modifier = Modifier.testTag("map_filter_tx_all")
                        )
                        TransactionType.entries.forEach { tx ->
                            FilterChip(
                                selected = selectedTransaction == tx,
                                onClick = { selectedTransaction = tx },
                                label = { Text(tx.labelFa) },
                                modifier = Modifier.testTag("map_filter_tx_${tx.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PropertyType.entries.forEach { pt ->
                            val color = when (pt) {
                                PropertyType.VILLA -> Color(0xFF10B981)
                                PropertyType.APARTMENT -> Color(0xFF3B82F6)
                                PropertyType.LAND -> Color(0xFFF59E0B)
                                PropertyType.SHOP -> Color(0xFF8B5CF6)
                            }
                            val checked = activeTypes.contains(pt)
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    activeTypes = if (checked) activeTypes - pt else activeTypes + pt
                                },
                                leadingIcon = {
                                    Surface(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape),
                                        color = color
                                    ) {}
                                },
                                label = { Text(pt.labelFa) },
                                modifier = Modifier.testTag("map_filter_${pt.name.lowercase()}")
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 1.25.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds()
        ) {
            OsmMultiPropertyMapView(
                properties = mappedProperties,
                onPropertyClick = { selectedProperty = it },
                modifier = Modifier.fillMaxSize()
            )

            if (mappedProperties.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "ملکی با موقعیت مکانی ثبت‌شده با این فیلتر یافت نشد.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }

    selectedProperty?.let { currentProp ->
        val fresh = visibleProperties.firstOrNull { it.id == currentProp.id } ?: currentProp
        val owner = allUsers.firstOrNull { it.id == fresh.ownerId }
        PropertyDetailsDialog(
            property = fresh,
            currentUser = currentUser,
            ownerUser = owner,
            onEdit = { selectedProperty = null },
            onDelete = {
                selectedProperty = null
                deletingProperty = fresh
            },
            onStatusChange = { st -> onStatusChange(fresh, st) },
            onDismiss = { selectedProperty = null }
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
