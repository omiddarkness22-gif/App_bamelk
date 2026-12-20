package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Buyer
import com.example.data.BuyerPrivateNote
import com.example.data.PropertyType
import com.example.data.SessionPreferences
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.dialPhone
import com.example.util.PersianFormatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyersScreen(
    currentUser: User,
    allUsers: List<User>,
    visibleBuyers: List<Buyer>,
    buyerNotes: List<BuyerPrivateNote>,
    onSaveBuyer: (Buyer, isNew: Boolean) -> Unit,
    onDeleteBuyer: (String) -> Unit,
    onAddNote: (buyerId: String, text: String, stage: String?) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTransaction by remember { mutableStateOf<TransactionType?>(null) }
    var selectedType by remember { mutableStateOf<PropertyType?>(null) }
    var onlyMine by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var budgetRangeMillions by remember { mutableStateOf(0f..25_000f) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { SessionPreferences(context) }
    val favoriteBuyerIds by preferences.favoriteBuyerIds.collectAsStateWithLifecycle(initialValue = emptySet())

    var showFormDialog by remember { mutableStateOf(false) }
    var editingBuyer by remember { mutableStateOf<Buyer?>(null) }
    var viewingBuyer by remember { mutableStateOf<Buyer?>(null) }
    var deletingBuyer by remember { mutableStateOf<Buyer?>(null) }

    val filteredBuyers = remember(
        visibleBuyers,
        searchQuery,
        selectedTransaction,
        selectedType,
        onlyMine,
        budgetRangeMillions,
        currentUser.id
    ) {
        visibleBuyers.filter { buyer ->
            val isOwner = buyer.ownerId == currentUser.id
            val matchesMine = !onlyMine || isOwner
            val matchesTx = selectedTransaction == null || buyer.transactionType == selectedTransaction
            val matchesType = selectedType == null || buyer.preferredType.contains(selectedType)
            val matchesSearch = searchQuery.isBlank() ||
                (isOwner && (buyer.name.contains(searchQuery, ignoreCase = true) || buyer.phone.contains(searchQuery))) ||
                buyer.notes.contains(searchQuery, ignoreCase = true)
            val relevantBudget = if (buyer.transactionType == TransactionType.SALE) {
                buyer.budget
            } else {
                buyer.maxDeposit ?: 0L
            }
            val budgetInMillions = relevantBudget.toFloat() / 1_000_000f
            val matchesBudget = budgetRangeMillions == (0f..25_000f) ||
                (budgetInMillions >= budgetRangeMillions.start && budgetInMillions <= budgetRangeMillions.endInclusive)

            matchesMine && matchesTx && matchesType && matchesSearch && matchesBudget
        }.sortedByDescending { it.createdAt }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingBuyer = null
                    showFormDialog = true
                },
                modifier = Modifier.testTag("add_buyer_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "ثبت متقاضی جدید")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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
                                        text = "جستجوی نام، تلفن یا توضیحات...",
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
                                        .testTag("buyers_search_input")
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
                                .testTag("buyers_toggle_filters")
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
                                    label = { Text("فقط متقاضیان من") }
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
                                text = "محدوده بودجه / رهن: ${PersianFormatters.formatInt(budgetRangeMillions.start.toInt())} تا ${PersianFormatters.formatInt(budgetRangeMillions.endInclusive.toInt())} میلیون تومان",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RangeSlider(
                                value = budgetRangeMillions,
                                onValueChange = { budgetRangeMillions = it },
                                valueRange = 0f..25_000f
                            )
                        }
                    }
                }
            }

            if (filteredBuyers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "متقاضی با این مشخصات یافت نشد.",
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
                    items(filteredBuyers, key = { it.id }) { buyer ->
                        val isOwner = buyer.ownerId == currentUser.id
                        val owner = allUsers.firstOrNull { it.id == buyer.ownerId }
                        val latestStage = buyerNotes
                            .filter { it.buyerId == buyer.id && it.userId == currentUser.id }
                            .maxByOrNull { it.createdAt }
                            ?.stage
                        val isFavorite = buyer.id in favoriteBuyerIds

                        BuyerCard(
                            buyer = buyer,
                            isOwner = isOwner,
                            ownerName = owner?.displayName?.ifBlank { owner.name } ?: "همکار",
                            latestStage = latestStage,
                            isFavorite = isFavorite,
                            onToggleFavorite = {
                                scope.launch { preferences.toggleFavoriteBuyer(buyer.id) }
                            },
                            onClick = { viewingBuyer = buyer }
                        )
                    }
                }
            }
        }
    }

    viewingBuyer?.let { currentBuyer ->
        val freshBuyer = visibleBuyers.firstOrNull { it.id == currentBuyer.id } ?: currentBuyer
        val owner = allUsers.firstOrNull { it.id == freshBuyer.ownerId }
        BuyerDetailsDialog(
            buyer = freshBuyer,
            currentUser = currentUser,
            ownerUser = owner,
            notes = buyerNotes,
            onEdit = {
                viewingBuyer = null
                editingBuyer = freshBuyer
                showFormDialog = true
            },
            onDelete = {
                viewingBuyer = null
                deletingBuyer = freshBuyer
            },
            onAddNote = { text, stage -> onAddNote(freshBuyer.id, text, stage) },
            onDeleteNote = onDeleteNote,
            onDismiss = { viewingBuyer = null }
        )
    }

    if (showFormDialog) {
        BuyerFormDialog(
            existing = editingBuyer,
            ownerId = currentUser.id,
            onSave = { built ->
                onSaveBuyer(built, editingBuyer == null)
                showFormDialog = false
                editingBuyer = null
            },
            onDismiss = {
                showFormDialog = false
                editingBuyer = null
            }
        )
    }

    deletingBuyer?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف متقاضی",
            message = "آیا از حذف متقاضی «${target.name}» مطمئن هستید؟",
            onConfirm = {
                onDeleteBuyer(target.id)
                deletingBuyer = null
            },
            onDismiss = { deletingBuyer = null }
        )
    }
}

@Composable
private fun BuyerCard(
    buyer: Buyer,
    isOwner: Boolean,
    ownerName: String,
    latestStage: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val buyerLabel = remember(isOwner, buyer.name, ownerName) {
        if (isOwner) buyer.name.ifBlank { "متقاضی" } else "متقاضی همکار ($ownerName)"
    }
    val txLabel = if (buyer.transactionType == TransactionType.SALE) "خرید" else "اجاره"
    val subtitleText = remember(buyer.preferredType, buyer.notes, txLabel) {
        val base = when {
            buyer.preferredType.isNotEmpty() -> buyer.preferredType.joinToString("، ") { it.labelFa }
            buyer.notes.isNotBlank() -> buyer.notes.trim()
            else -> "درخواست ملک"
        }
        "$base · $txLabel"
    }
    val budgetLabel = remember(buyer.transactionType, buyer.budget, buyer.maxDeposit, buyer.maxRent) {
        if (buyer.transactionType == TransactionType.SALE) {
            PersianFormatters.formatPriceToman(buyer.budget)
        } else {
            val dep = buyer.maxDeposit ?: 0L
            val rent = buyer.maxRent ?: 0L
            when {
                dep > 0L && rent > 0L ->
                    "${PersianFormatters.formatShortPriceCompact(dep)} رهن · ${PersianFormatters.formatShortPriceCompact(rent)} اجاره"
                dep > 0L -> "رهن ${PersianFormatters.formatPriceToman(dep)}"
                rent > 0L -> "اجاره ${PersianFormatters.formatPriceToman(rent)}"
                else -> "توافقی"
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
            .testTag("buyer_card_${buyer.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Start (Right in RTL): Rounded square avatar box matching PropertyCard thumbnail
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = buyerLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp)
                )

                if (!latestStage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.94f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = latestStage,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (buyer.isPrivate) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "خصوصی",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(12.dp)
                        )
                    }
                }
            }

            // Middle: Name, Preferred Type · Transaction, Emerald Budget, Phone / Date row
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = buyerLabel,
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
                    text = budgetLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isOwner && buyer.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = PersianFormatters.toPersianDigits(buyer.phone),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = PersianFormatters.formatShamsiDate(buyer.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // End (Left in RTL): Favorite heart + Quick Call (when owned & phone present)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("buyer_favorite_${buyer.id}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) "حذف از علاقه‌مندی" else "افزودن به علاقه‌مندی",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (isOwner && buyer.phone.isNotBlank()) {
                    IconButton(
                        onClick = { dialPhone(context, buyer.phone) },
                        modifier = Modifier.testTag("buyer_call_${buyer.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "تماس با متقاضی",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
