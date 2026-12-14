package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.OsmMultiPropertyMapView
import com.example.util.PersianFormatters

@OptIn(ExperimentalLayoutApi::class)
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
        Card(
            shape = RoundedCornerShape(0.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "نقشه املاک (${PersianFormatters.formatInt(mappedProperties.size)} موقعیت)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedTransaction == null,
                            onClick = { selectedTransaction = null },
                            label = { Text("همه") }
                        )
                        TransactionType.entries.forEach { tx ->
                            FilterChip(
                                selected = selectedTransaction == tx,
                                onClick = { selectedTransaction = tx },
                                label = { Text(tx.labelFa) }
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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

        Box(modifier = Modifier.weight(1f)) {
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
