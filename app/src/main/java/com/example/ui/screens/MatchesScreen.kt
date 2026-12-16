package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Buyer
import com.example.data.MatchResult
import com.example.data.Property
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IndigoPrimary
import com.example.util.MatchingEngine
import com.example.util.PersianFormatters
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MatchesScreen(
    currentUser: User,
    visibleBuyers: List<Buyer>,
    visibleProperties: List<Property>,
    tolerancePercent: Int,
    onToleranceChange: (Int) -> Unit,
    onDismissMatch: (String) -> Unit,
    onScheduleAppointment: (matchId: String, buyerName: String, propertyTitle: String, date: String, time: String, notes: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedBuyerFilterId by remember { mutableStateOf<String?>(null) }
    var buyerMenuExpanded by remember { mutableStateOf(false) }
    var matchToSchedule by remember { mutableStateOf<MatchResult?>(null) }

    val filteredBuyersForMatch = remember(visibleBuyers, selectedBuyerFilterId) {
        if (selectedBuyerFilterId == null) visibleBuyers
        else visibleBuyers.filter { it.id == selectedBuyerFilterId }
    }

    val matches = remember(
        filteredBuyersForMatch,
        visibleProperties,
        currentUser.dismissedMatches,
        tolerancePercent
    ) {
        MatchingEngine.computeMatches(
            buyers = filteredBuyersForMatch,
            properties = visibleProperties,
            dismissedMatchIds = currentUser.dismissedMatches,
            tolerancePercent = tolerancePercent
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Filter Controls Header
        Card(
            shape = RoundedCornerShape(0.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = buyerMenuExpanded,
                    onExpandedChange = { buyerMenuExpanded = it }
                ) {
                    val selectedLabel = selectedBuyerFilterId?.let { id ->
                        val buyer = visibleBuyers.firstOrNull { it.id == id }
                        if (buyer == null) "همه متقاضیان"
                        else if (buyer.ownerId == currentUser.id) buyer.name.ifBlank { "متقاضی" }
                        else "متقاضی همکار"
                    } ?: "همه متقاضیان (${PersianFormatters.formatInt(visibleBuyers.size)})"

                    OutlinedTextField(
                        value = selectedLabel,
                        onValueChange = {},
                        readOnly = true,
                        shape = RoundedCornerShape(14.dp),
                        label = { Text("فیلتر بر اساس متقاضی") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = buyerMenuExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("matches_buyer_dropdown")
                    )
                    ExposedDropdownMenu(
                        expanded = buyerMenuExpanded,
                        onDismissRequest = { buyerMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("همه متقاضیان") },
                            onClick = {
                                selectedBuyerFilterId = null
                                buyerMenuExpanded = false
                            }
                        )
                        visibleBuyers.forEach { buyer ->
                            val title = if (buyer.ownerId == currentUser.id) {
                                buyer.name.ifBlank { "متقاضی" }
                            } else {
                                "متقاضی همکار"
                            }
                            DropdownMenuItem(
                                text = { Text("$title (${buyer.transactionType.labelFa})") },
                                onClick = {
                                    selectedBuyerFilterId = buyer.id
                                    buyerMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تلورانس بودجه (±):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Text(
                                    text = "${PersianFormatters.formatInt(matches.size)} تطابق",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "±${PersianFormatters.formatInt(tolerancePercent)}٪",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Slider(
                        value = tolerancePercent.toFloat(),
                        onValueChange = { onToleranceChange(it.roundToInt().coerceIn(0, 50)) },
                        valueRange = 0f..50f,
                        modifier = Modifier.testTag("matches_tolerance_slider")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(0, 5, 10, 20, 30, 50).forEach { preset ->
                            FilterChip(
                                selected = tolerancePercent == preset,
                                onClick = { onToleranceChange(preset) },
                                label = { Text("${PersianFormatters.formatInt(preset)}٪") },
                                modifier = Modifier.testTag("matches_tolerance_preset_$preset")
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.25.dp, color = MaterialTheme.colorScheme.outlineVariant)
        }

        if (matches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Handshake,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "در حال حاضر تطابقی یافت نشد.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "می‌توانید درصد تلورانس بودجه را افزایش دهید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(matches, key = { it.id }) { match ->
                    MatchCard(
                        match = match,
                        currentUserId = currentUser.id,
                        onDismissMatch = { onDismissMatch(match.id) },
                        onScheduleClick = { matchToSchedule = match }
                    )
                }
            }
        }
    }

    matchToSchedule?.let { match ->
        val buyerLabel = if (match.buyer.ownerId == currentUser.id) {
            match.buyer.name.ifBlank { "متقاضی" }
        } else {
            "متقاضی همکار"
        }
        ScheduleAppointmentDialog(
            buyerName = buyerLabel,
            propertyTitle = match.property.title,
            onSave = { date, time, notes ->
                onScheduleAppointment(
                    match.id,
                    buyerLabel,
                    match.property.title,
                    date,
                    time,
                    notes
                )
                matchToSchedule = null
            },
            onDismiss = { matchToSchedule = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MatchCard(
    match: MatchResult,
    currentUserId: String,
    onDismissMatch: () -> Unit,
    onScheduleClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val isBuyerOwner = match.buyer.ownerId == currentUserId
    val buyerDisplayName = if (isBuyerOwner) match.buyer.name.ifBlank { "متقاضی" } else "متقاضی همکار"
    val scoreColor = when {
        match.matchPercentage >= 85 -> MaterialTheme.colorScheme.secondary
        match.matchPercentage >= 65 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("match_card_${match.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Circular Score Gauge
                Box(
                    modifier = Modifier.size(58.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = scoreColor,
                            startAngle = -90f,
                            sweepAngle = (match.matchPercentage / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${PersianFormatters.formatInt(match.matchPercentage)}٪",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = scoreColor
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = match.property.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "متقاضی: $buyerDisplayName",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = onDismissMatch,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("dismiss_match_${match.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "نادیده گرفتن تطابق",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                match.matchReasons.forEach { reason ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = scoreColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.labelSmall,
                            color = scoreColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    Text(
                        text = if (match.property.transactionType == TransactionType.SALE) {
                            "قیمت ملک: ${PersianFormatters.formatShortCurrency(match.property.price)} | بودجه متقاضی: ${PersianFormatters.formatShortCurrency(match.buyer.budget)}"
                        } else {
                            "ملک: رهن ${PersianFormatters.formatShortCurrency(match.property.deposit)} - اجاره ${PersianFormatters.formatShortCurrency(match.property.rent)}\nبودجه متقاضی: رهن ${PersianFormatters.formatShortCurrency(match.buyer.maxDeposit)} - اجاره ${PersianFormatters.formatShortCurrency(match.buyer.maxRent)}"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    match.property.address?.let { addr ->
                        Text("آدرس: $addr", style = MaterialTheme.typography.bodySmall)
                    }
                    if (match.buyer.notes.isNotBlank()) {
                        Text("توضیحات متقاضی: ${match.buyer.notes}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (expanded) "بستن جزئیات" else "جزئیات مقایسه")
                }

                Button(
                    onClick = onScheduleClick,
                    modifier = Modifier.testTag("schedule_match_${match.id}")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تنظیم بازدید")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleAppointmentDialog(
    buyerName: String,
    propertyTitle: String,
    onSave: (date: String, time: String, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val (currentYear, currentMonth, currentDay) = remember { PersianFormatters.currentShamsiParts() }
    var year by remember { mutableIntStateOf(currentYear) }
    var month by remember { mutableIntStateOf(currentMonth) }
    var day by remember { mutableIntStateOf(currentDay) }
    var hour by remember { mutableIntStateOf(17) }
    var minute by remember { mutableIntStateOf(0) }
    var notes by remember { mutableStateOf("") }

    var showMonthMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تنظیم قرار بازدید (تاریخ شمسی)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$propertyTitle • $buyerName",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { day = if (day > 1) day - 1 else 30 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("روز: ${PersianFormatters.formatInt(day)} -")
                    }
                    OutlinedButton(
                        onClick = { day = if (day < 31) day + 1 else 1 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("روز: ${PersianFormatters.formatInt(day)} +")
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = showMonthMenu,
                    onExpandedChange = { showMonthMenu = it }
                ) {
                    OutlinedTextField(
                        value = "${PersianFormatters.shamsiMonths[month - 1]} ${PersianFormatters.toPersianDigits(year.toString())}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ماه و سال شمسی") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = showMonthMenu) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = showMonthMenu,
                        onDismissRequest = { showMonthMenu = false }
                    ) {
                        PersianFormatters.shamsiMonths.forEachIndexed { idx, monthName ->
                            DropdownMenuItem(
                                text = { Text("$monthName ${PersianFormatters.toPersianDigits(year.toString())}") },
                                onClick = {
                                    month = idx + 1
                                    showMonthMenu = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { hour = (hour + 1) % 24 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("ساعت: ${PersianFormatters.toPersianDigits(hour.toString().padStart(2, '0'))}")
                    }
                    OutlinedButton(
                        onClick = { minute = (minute + 15) % 60 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("دقیقه: ${PersianFormatters.toPersianDigits(minute.toString().padStart(2, '0'))}")
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("توضیحات بازدید (مثلاً آدرس دقیق)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dateStr = String.format(Locale.US, "%04d/%02d/%02d", year, month, day)
                    val timeStr = String.format(Locale.US, "%02d:%02d", hour, minute)
                    onSave(dateStr, timeStr, notes.trim())
                },
                modifier = Modifier.testTag("confirm_schedule_visit_button")
            ) {
                Text("ثبت بازدید")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
