package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Appointment
import com.example.data.Buyer
import com.example.data.BuyerPrivateNote
import com.example.data.Property
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.data.UserRole
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.theme.AmberTertiary
import com.example.ui.theme.EmeraldSecondary
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.LightIndigoPrimary
import com.example.ui.theme.VioletAccent
import com.example.util.PersianFormatters
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    currentUser: User,
    allUsers: List<User>,
    visibleProperties: List<Property>,
    visibleBuyers: List<Buyer>,
    allProperties: List<Property>,
    allBuyers: List<Buyer>,
    appointments: List<Appointment>,
    matchCount: Int,
    buyerNotes: List<BuyerPrivateNote>,
    onNavigateToProperties: (consultantFilterId: String?) -> Unit,
    onNavigateToBuyers: () -> Unit,
    onNavigateToMatches: () -> Unit,
    onCancelAppointment: (String) -> Unit,
    onAddNote: (buyerId: String, text: String, stage: String?) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    var chartMode by remember { mutableStateOf(TransactionType.SALE) }
    var selectedColleague by remember { mutableStateOf<User?>(null) }
    var appointmentToCancel by remember { mutableStateOf<Appointment?>(null) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    val userAppointments = remember(appointments, currentUser) {
        appointments
            .filter { currentUser.role == UserRole.ADMIN || it.ownerId == currentUser.id }
            .sortedBy {
                PersianFormatters.shamsiToEpochMillis(it.date, it.time) ?: Long.MAX_VALUE
            }
    }

    val nextAppointmentWithTime = remember(userAppointments, nowMillis) {
        userAppointments.mapNotNull { appt ->
            val target = PersianFormatters.shamsiToEpochMillis(appt.date, appt.time)
            if (target != null && target > nowMillis) appt to target else null
        }.minByOrNull { it.second }
    }

    val connectedConsultants = remember(allUsers, currentUser) {
        allUsers.filter { other ->
            other.id != currentUser.id &&
                (currentUser.role == UserRole.ADMIN || currentUser.permissions.canViewFilesOf.contains(other.id))
        }
    }

    val myPrivateNotes = remember(buyerNotes, currentUser) {
        buyerNotes.filter { it.userId == currentUser.id }.sortedByDescending { it.createdAt }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Greeting & Date Header
        item {
            WelcomeHeaderCard(
                userName = currentUser.displayName.ifBlank { currentUser.name },
                roleLabel = currentUser.role.labelFa,
                shamsiDate = PersianFormatters.formatShamsiDate(nowMillis),
                activeCount = visibleProperties.size
            )
        }

        // Countdown Banner
        item {
            NextAppointmentCountdownCard(
                nextAppointment = nextAppointmentWithTime?.first,
                targetMillis = nextAppointmentWithTime?.second,
                nowMillis = nowMillis,
                onScheduleClick = onNavigateToMatches
            )
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    label = "ثبت ملک",
                    icon = Icons.Default.Apartment,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onClick = { onNavigateToProperties(null) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_quick_properties")
                )
                QuickActionButton(
                    label = "متقاضیان",
                    icon = Icons.Default.Groups,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onClick = onNavigateToBuyers,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_quick_buyers")
                )
                QuickActionButton(
                    label = "تطبیق‌ها",
                    icon = Icons.Default.Handshake,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    onClick = onNavigateToMatches,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dash_quick_matches")
                )
            }
        }

        // Stats Overview Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatOverviewCard(
                        title = "کل املاک",
                        value = PersianFormatters.formatInt(visibleProperties.size),
                        icon = Icons.Default.Apartment,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigateToProperties(null) },
                        modifier = Modifier.weight(1f)
                    )
                    StatOverviewCard(
                        title = "کل متقاضیان",
                        value = PersianFormatters.formatInt(visibleBuyers.size),
                        icon = Icons.Default.Groups,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = onNavigateToBuyers,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatOverviewCard(
                        title = "تطبیق‌های هوشمند",
                        value = PersianFormatters.formatInt(matchCount),
                        icon = Icons.Default.Handshake,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onNavigateToMatches,
                        modifier = Modifier.weight(1f)
                    )
                    StatOverviewCard(
                        title = "قرارهای بازدید",
                        value = PersianFormatters.formatInt(userAppointments.size),
                        icon = Icons.Default.CalendarMonth,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = {},
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Connected Colleagues
        if (connectedConsultants.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FolderShared,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "همکاران متصل (${PersianFormatters.formatInt(connectedConsultants.size)})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            connectedConsultants.forEach { colleague ->
                                val colPropCount = allProperties.count { it.ownerId == colleague.id && !it.isPrivate }
                                val colBuyerCount = allBuyers.count { it.ownerId == colleague.id && !it.isPrivate }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clickable { selectedColleague = colleague }
                                        .testTag("colleague_card_${colleague.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = colleague.displayName.ifBlank { colleague.name }.take(1),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = colleague.displayName.ifBlank { colleague.name },
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = "${PersianFormatters.formatInt(colPropCount)} ملک • ${PersianFormatters.formatInt(colBuyerCount)} متقاضی",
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

        // Market Analytics Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "تحلیل قیمت و تقاضای بازار",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = chartMode == TransactionType.SALE,
                                onClick = { chartMode = TransactionType.SALE },
                                label = { Text("فروش") }
                            )
                            FilterChip(
                                selected = chartMode == TransactionType.RENT,
                                onClick = { chartMode = TransactionType.RENT },
                                label = { Text("اجاره") }
                            )
                        }
                    }

                    val priceBuckets = remember(visibleProperties, chartMode) {
                        val filtered = visibleProperties.filter { it.transactionType == chartMode }
                        if (chartMode == TransactionType.SALE) {
                            listOf(
                                "زیر ۳ میلیارد" to filtered.count { it.price in 1L until 3_000_000_000L },
                                "۳ تا ۵ میلیارد" to filtered.count { it.price in 3_000_000_000L until 5_000_000_000L },
                                "۵ تا ۱۰ میلیارد" to filtered.count { it.price in 5_000_000_000L until 10_000_000_000L },
                                "بالای ۱۰ میلیارد" to filtered.count { it.price >= 10_000_000_000L }
                            )
                        } else {
                            listOf(
                                "رهن زیر ۲۰۰ م" to filtered.count { (it.deposit ?: 0L) in 1L until 200_000_000L },
                                "۲۰۰ تا ۵۰۰ م" to filtered.count { (it.deposit ?: 0L) in 200_000_000L until 500_000_000L },
                                "۵۰۰ م تا ۱ م" to filtered.count { (it.deposit ?: 0L) in 500_000_000L until 1_000_000_000L },
                                "بالای ۱ میلیارد" to filtered.count { (it.deposit ?: 0L) >= 1_000_000_000L }
                            )
                        }
                    }
                    val maxBucket = (priceBuckets.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

                    priceBuckets.forEach { (label, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${PersianFormatters.formatInt(count)} فایل",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxBucket.toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "پراکندگی تقاضا بر اساس نوع ملک",
                        style = MaterialTheme.typography.labelLarge
                    )
                    val demandStats = remember(visibleBuyers) {
                        PropertyType.entries.map { type ->
                            type to visibleBuyers.count { it.preferredType.contains(type) }
                        }
                    }
                    val maxDemand = (demandStats.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
                    demandStats.forEach { (type, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = type.labelFa,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(68.dp)
                            )
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxDemand.toFloat() },
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = PersianFormatters.formatInt(count),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // Upcoming Appointments
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("بازدیدهای پیش‌رو", style = MaterialTheme.typography.titleMedium)
                    }
                    if (userAppointments.isEmpty()) {
                        Text(
                            text = "هنوز قرار بازدیدی ثبت نشده است. از بخش تطبیق‌های هوشمند می‌توانید بازدید تنظیم کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        userAppointments.take(6).forEach { appt ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = appt.propertyTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "متقاضی: ${appt.buyerName} • ${PersianFormatters.toPersianDigits(appt.date)} ساعت ${PersianFormatters.toPersianDigits(appt.time)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (appt.notes.isNotBlank()) {
                                            Text(
                                                text = appt.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { appointmentToCancel = appt },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("cancel_appointment_${appt.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "لغو قرار بازدید",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Personal Private Notes
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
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
                                imageVector = Icons.Default.EditNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("یادداشت‌های خصوصی من", style = MaterialTheme.typography.titleMedium)
                        }
                        if (visibleBuyers.isNotEmpty()) {
                            TextButton(
                                onClick = { showAddNoteDialog = true },
                                modifier = Modifier.testTag("dash_add_note_button")
                            ) {
                                Icon(Icons.Default.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("یادداشت جدید")
                            }
                        }
                    }

                    if (myPrivateNotes.isEmpty()) {
                        Text(
                            text = "یادداشت خصوصی ثبت نشده است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        myPrivateNotes.take(5).forEach { note ->
                            val buyer = allBuyers.firstOrNull { it.id == note.buyerId }
                            val buyerLabel = when {
                                buyer == null -> "متقاضی"
                                buyer.ownerId == currentUser.id -> buyer.name.ifBlank { "متقاضی" }
                                else -> "متقاضی همکار"
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = buyerLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            note.stage?.let { st ->
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                                ) {
                                                    Text(
                                                        text = st,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(note.text, style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "حذف یادداشت",
                                            tint = MaterialTheme.colorScheme.error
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

    selectedColleague?.let { colleague ->
        ColleagueFilesModal(
            colleague = colleague,
            properties = allProperties.filter { it.ownerId == colleague.id && !it.isPrivate },
            buyers = allBuyers.filter { it.ownerId == colleague.id && !it.isPrivate },
            onViewAllProperties = {
                selectedColleague = null
                onNavigateToProperties(colleague.id)
            },
            onDismiss = { selectedColleague = null }
        )
    }

    appointmentToCancel?.let { appt ->
        ConfirmDeleteDialog(
            title = "لغو قرار بازدید",
            message = "آیا از لغو قرار بازدید ملک «${appt.propertyTitle}» مطمئن هستید؟",
            confirmText = "بله، لغو شود",
            onConfirm = {
                onCancelAppointment(appt.id)
                appointmentToCancel = null
            },
            onDismiss = { appointmentToCancel = null }
        )
    }

    if (showAddNoteDialog && visibleBuyers.isNotEmpty()) {
        QuickAddNoteDialog(
            buyers = visibleBuyers,
            currentUserId = currentUser.id,
            onSave = { buyerId, text, stage ->
                onAddNote(buyerId, text, stage)
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false }
        )
    }
}

@Composable
private fun WelcomeHeaderCard(
    userName: String,
    roleLabel: String,
    shamsiDate: String,
    activeCount: Int
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.WavingHand,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "سلام، $userName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "امروز $shamsiDate • $roleLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = "${PersianFormatters.formatInt(activeCount)} فایل",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun NextAppointmentCountdownCard(
    nextAppointment: Appointment?,
    targetMillis: Long?,
    nowMillis: Long,
    onScheduleClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.25.dp, Color.White.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(IndigoContainer, LightIndigoPrimary, VioletAccent)
                    )
                )
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.height * 0.65f,
                        center = Offset(size.width * 0.9f, size.height * 0.15f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = size.height * 0.45f,
                        center = Offset(size.width * 0.12f, size.height * 0.88f)
                    )
                }
                .padding(18.dp)
        ) {
            if (nextAppointment != null && targetMillis != null) {
                val diffSeconds = ((targetMillis - nowMillis) / 1_000L).coerceAtLeast(0L)
                val days = diffSeconds / 86_400L
                val hours = (diffSeconds % 86_400L) / 3_600L
                val minutes = (diffSeconds % 3_600L) / 60L
                val seconds = diffSeconds % 60L

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "شمارش معکوس بازدید بعدی",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "${nextAppointment.propertyTitle} • ${nextAppointment.buyerName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.94f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CountdownBox("روز", days, Modifier.weight(1f))
                        CountdownBox("ساعت", hours, Modifier.weight(1f))
                        CountdownBox("دقیقه", minutes, Modifier.weight(1f))
                        CountdownBox("ثانیه", seconds, Modifier.weight(1f))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "برنامه‌ریزی بازدیدها",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "قرار بازدید فعالی در پیش نیست. تطبیق‌ها را بررسی کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = onScheduleClick,
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.18f),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("dash_schedule_cta")
                    ) {
                        Text("تطبیق‌ها", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownBox(label: String, value: Long, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.15f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = PersianFormatters.toPersianDigits(value.toString().padStart(2, '0')),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.25.dp, accentColor.copy(alpha = 0.65f)),
        tonalElevation = 2.dp,
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = accentColor.copy(alpha = 0.15f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatOverviewCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = accentColor)
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColleagueFilesModal(
    colleague: User,
    properties: List<Property>,
    buyers: List<Buyer>,
    onViewAllProperties: () -> Unit,
    onDismiss: () -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "فایل‌های ${colleague.displayName.ifBlank { colleague.name }}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("جستجو در فایل‌های همکار...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TabRow(selectedTabIndex = tabIndex) {
                    Tab(
                        selected = tabIndex == 0,
                        onClick = { tabIndex = 0 },
                        text = { Text("املاک (${PersianFormatters.formatInt(properties.size)})") }
                    )
                    Tab(
                        selected = tabIndex == 1,
                        onClick = { tabIndex = 1 },
                        text = { Text("متقاضیان (${PersianFormatters.formatInt(buyers.size)})") }
                    )
                }

                LazyColumn(
                    modifier = Modifier.heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tabIndex == 0) {
                        val filtered = properties.filter {
                            search.isBlank() || it.title.contains(search, ignoreCase = true) ||
                                (it.address?.contains(search, ignoreCase = true) == true)
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Text("ملکی یافت نشد.", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            items(filtered, key = { it.id }) { prop ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(prop.title, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "${prop.type.labelFa} • ${prop.transactionType.labelFa} • " +
                                                if (prop.transactionType == TransactionType.SALE) {
                                                    PersianFormatters.formatShortCurrency(prop.price)
                                                } else {
                                                    "رهن ${PersianFormatters.formatShortCurrency(prop.deposit)}"
                                                },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val filtered = buyers.filter {
                            search.isBlank() || it.notes.contains(search, ignoreCase = true)
                        }
                        if (filtered.isEmpty()) {
                            item {
                                Text("متقاضی یافت نشد.", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            items(filtered, key = { it.id }) { buyer ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("متقاضی همکار (مشخصات تماس محفوظ)", style = MaterialTheme.typography.labelLarge)
                                        }
                                        Text(
                                            text = "${buyer.transactionType.labelFa} • " +
                                                if (buyer.transactionType == TransactionType.SALE) {
                                                    "بودجه: ${PersianFormatters.formatShortCurrency(buyer.budget)}"
                                                } else {
                                                    "حداکثر رهن: ${PersianFormatters.formatShortCurrency(buyer.maxDeposit)}"
                                                },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onViewAllProperties) {
                Text("نمایش در صفحه املاک")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("بستن") }
        }
    )
}

@Composable
private fun QuickAddNoteDialog(
    buyers: List<Buyer>,
    currentUserId: String,
    onSave: (buyerId: String, text: String, stage: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedBuyerId by remember { mutableStateOf(buyers.first().id) }
    var text by remember { mutableStateOf("") }
    var selectedStage by remember { mutableStateOf("پیگیری") }
    val stages = listOf("تماس اولیه", "بازدید شده", "در حال مذاکره", "پیگیری", "توافق نهایی")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت یادداشت خصوصی") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("انتخاب متقاضی:", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(buyers, key = { it.id }) { buyer ->
                        val label = if (buyer.ownerId == currentUserId) {
                            buyer.name.ifBlank { "بدون نام" }
                        } else {
                            "متقاضی همکار"
                        }
                        FilterChip(
                            selected = selectedBuyerId == buyer.id,
                            onClick = { selectedBuyerId = buyer.id },
                            label = { Text("$label (${buyer.transactionType.labelFa})") }
                        )
                    }
                }

                Text("مرحله پیگیری:", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    modifier = Modifier.heightIn(max = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(stages) { stage ->
                        FilterChip(
                            selected = selectedStage == stage,
                            onClick = { selectedStage = stage },
                            label = { Text(stage) }
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("متن یادداشت") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_note_text_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedBuyerId, text, selectedStage) },
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("quick_note_save_button")
            ) {
                Text("ذخیره یادداشت")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
