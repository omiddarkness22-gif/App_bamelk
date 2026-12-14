package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Buyer
import com.example.data.BuyerPrivateNote
import com.example.data.PropertyType
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.ContactPickerIconButton
import com.example.ui.components.PriceOutlinedField
import com.example.ui.components.dialPhone
import com.example.ui.components.openExternalUrl
import com.example.util.PersianFormatters
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyerDetailsDialog(
    buyer: Buyer,
    currentUser: User,
    ownerUser: User?,
    notes: List<BuyerPrivateNote>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddNote: (text: String, stage: String?) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isOwner = buyer.ownerId == currentUser.id
    val myNotes = remember(notes, buyer.id, currentUser.id) {
        notes.filter { it.buyerId == buyer.id && it.userId == currentUser.id }
            .sortedByDescending { it.createdAt }
    }
    var noteText by remember { mutableStateOf("") }
    var selectedStage by remember { mutableStateOf("پیگیری") }
    val stages = listOf("تماس اولیه", "بازدید شده", "در حال مذاکره", "پیگیری", "توافق نهایی")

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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isOwner) buyer.name.ifBlank { "متقاضی" } else "متقاضی همکار",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        if (isOwner) {
                            IconButton(
                                onClick = onEdit,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("edit_buyer_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "ویرایش متقاضی")
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_buyer_button")
                            ) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "حذف متقاضی",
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
                                text = "درخواست ${buyer.transactionType.labelFa}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (buyer.transactionType == TransactionType.SALE) {
                                Text(
                                    text = "بودجه: ${PersianFormatters.formatPriceToman(buyer.budget)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            } else {
                                Text(
                                    text = "حداکثر رهن: ${PersianFormatters.formatPriceToman(buyer.maxDeposit)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "حداکثر اجاره: ${PersianFormatters.formatPriceToman(buyer.maxRent)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (buyer.preferredType.isNotEmpty()) {
                                Text(
                                    text = "املاک مورد نظر: ${buyer.preferredType.joinToString("، ") { it.labelFa }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (isOwner) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (buyer.phone.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { dialPhone(context, buyer.phone) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("call_buyer_button")
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(PersianFormatters.toPersianDigits(buyer.phone))
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    openExternalUrl(context, PersianFormatters.buildDivarSearchUrl(buyer))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("buyer_divar_link_button")
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("جستجو در دیوار")
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "ثبت‌شده توسط ${ownerUser?.displayName ?: "همکار"} • شماره تماس محفوظ است",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (buyer.notes.isNotBlank()) {
                        Column {
                            Text("توضیحات متقاضی:", style = MaterialTheme.typography.labelLarge)
                            Text(buyer.notes, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    HorizontalDivider()

                    // Private Notes CRM section
                    Text("یادداشت‌های پیگیری خصوصی شما", style = MaterialTheme.typography.titleMedium)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stages.forEach { stage ->
                            FilterChip(
                                selected = selectedStage == stage,
                                onClick = { selectedStage = stage },
                                label = { Text(stage) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("یادداشت پیگیری...") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("buyer_note_input")
                        )
                        IconButton(
                            onClick = {
                                if (noteText.isNotBlank()) {
                                    onAddNote(noteText, selectedStage)
                                    noteText = ""
                                }
                            },
                            enabled = noteText.isNotBlank(),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("buyer_add_note_button")
                        ) {
                            Icon(
                                Icons.Default.AddComment,
                                contentDescription = "افزودن یادداشت",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (myNotes.isEmpty()) {
                        Text(
                            text = "هنوز یادداشتی برای این متقاضی ثبت نکرده‌اید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        myNotes.forEach { note ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            note.stage?.let { st ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ) {
                                                    Text(
                                                        text = st,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = PersianFormatters.formatShamsiDate(note.createdAt),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = note.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteNote(note.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BuyerFormDialog(
    existing: Buyer?,
    ownerId: String,
    onSave: (Buyer) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var transactionType by remember { mutableStateOf(existing?.transactionType ?: TransactionType.SALE) }
    var budgetText by remember { mutableStateOf(existing?.budget?.takeIf { it > 0 }?.toString() ?: "") }
    var maxDepositText by remember { mutableStateOf(existing?.maxDeposit?.takeIf { it > 0 }?.toString() ?: "") }
    var maxRentText by remember { mutableStateOf(existing?.maxRent?.takeIf { it > 0 }?.toString() ?: "") }
    var preferredTypes by remember { mutableStateOf(existing?.preferredType ?: listOf(PropertyType.APARTMENT)) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var isPrivate by remember { mutableStateOf(existing?.isPrivate ?: false) }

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
                .padding(horizontal = 16.dp, vertical = 20.dp)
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
                        text = if (existing == null) "ثبت متقاضی جدید" else "ویرایش اطلاعات متقاضی",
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("نام و نام خانوادگی متقاضی *") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("buyer_name_input")
                        )
                        ContactPickerIconButton(
                            onPicked = { pickedName, pickedPhone ->
                                if (!pickedName.isNullOrBlank()) name = pickedName
                                if (!pickedPhone.isNullOrBlank()) phone = pickedPhone
                            },
                            testTag = "buyer_contact_picker"
                        )
                    }

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("شماره تماس") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("buyer_phone_input")
                    )

                    Text("نوع درخواست:", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionType.entries.forEach { tx ->
                            FilterChip(
                                selected = transactionType == tx,
                                onClick = { transactionType = tx },
                                label = { Text(tx.labelFa) }
                            )
                        }
                    }

                    if (transactionType == TransactionType.SALE) {
                        PriceOutlinedField(
                            value = budgetText,
                            onValueChange = { budgetText = it },
                            label = "حداکثر بودجه خرید (تومان)",
                            testTag = "buyer_budget_input"
                        )
                    } else {
                        PriceOutlinedField(
                            value = maxDepositText,
                            onValueChange = { maxDepositText = it },
                            label = "حداکثر مبلغ رهن (تومان)",
                            testTag = "buyer_deposit_input"
                        )
                        PriceOutlinedField(
                            value = maxRentText,
                            onValueChange = { maxRentText = it },
                            label = "حداکثر اجاره ماهانه (تومان)",
                            testTag = "buyer_rent_input"
                        )
                    }

                    Text("انواع ملک مورد نظر:", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PropertyType.entries.forEach { pt ->
                            val selected = preferredTypes.contains(pt)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    preferredTypes = if (selected) {
                                        preferredTypes - pt
                                    } else {
                                        preferredTypes + pt
                                    }
                                },
                                label = { Text(pt.labelFa) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("توضیحات و شرایط مورد انتظار") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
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
                                Text("متقاضی خصوصی", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "در صورت فعال بودن، همکاران این متقاضی را نمی‌بینند.",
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
                            val built = Buyer(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                phone = phone.trim(),
                                transactionType = transactionType,
                                budget = if (transactionType == TransactionType.SALE) budgetText.toLongOrNull() ?: 0L else 0L,
                                maxDeposit = if (transactionType == TransactionType.RENT) maxDepositText.toLongOrNull() else null,
                                maxRent = if (transactionType == TransactionType.RENT) maxRentText.toLongOrNull() else null,
                                preferredType = preferredTypes,
                                notes = notes.trim(),
                                ownerId = existing?.ownerId ?: ownerId,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                                isPrivate = isPrivate,
                                divarMonitored = existing?.divarMonitored ?: false
                            )
                            onSave(built)
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier
                            .weight(2f)
                            .testTag("save_buyer_button")
                    ) {
                        Text(if (existing == null) "ثبت متقاضی" else "ذخیره تغییرات")
                    }
                }
            }
        }
    }
}
