package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Buyer
import com.example.data.TransactionType
import com.example.data.User
import com.example.ui.components.openExternalUrl
import com.example.ui.theme.DivarRed
import com.example.util.PersianFormatters

@Composable
fun DivarAutomationScreen(
    currentUser: User,
    buyers: List<Buyer>,
    divarActive: Boolean,
    onToggleDivarActive: (Boolean) -> Unit,
    onToggleBuyerMonitored: (Buyer, Boolean) -> Unit,
    onSelectAllMyBuyers: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val myBuyers = remember(buyers, currentUser.id) {
        buyers.filter { it.ownerId == currentUser.id }
            .sortedByDescending { it.createdAt }
    }
    val monitoredCount = myBuyers.count { it.divarMonitored }
    val allSelected = myBuyers.isNotEmpty() && monitoredCount == myBuyers.size

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DivarRed.copy(alpha = 0.14f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Radar,
                                        contentDescription = null,
                                        tint = DivarRed
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "جستجوی سریع و پایش دیوار",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${PersianFormatters.formatInt(monitoredCount)} از ${PersianFormatters.formatInt(myBuyers.size)} متقاضی فعال",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = divarActive,
                            onCheckedChange = onToggleDivarActive,
                            modifier = Modifier.testTag("divar_master_switch")
                        )
                    }

                    Text(
                        text = "متقاضیان منتخب خود را علامت بزنید تا با یک لمس فیلتر دقیق بودجه و نوع ملک آن‌ها در دیوار دزفول باز شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (myBuyers.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onSelectAllMyBuyers(!allSelected) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("divar_toggle_all_buyers")
                        ) {
                            Icon(Icons.Default.SelectAll, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (allSelected) "لغو انتخاب همه متقاضیان" else "انتخاب همه متقاضیان من")
                        }
                    }
                }
            }
        }

        if (myBuyers.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "ابتدا متقاضیانی را در بخش «متقاضیان» ثبت کنید.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(myBuyers, key = { it.id }) { buyer ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = buyer.divarMonitored,
                                onCheckedChange = { checked -> onToggleBuyerMonitored(buyer, checked) },
                                modifier = Modifier.testTag("divar_buyer_check_${buyer.id}")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buyer.name.ifBlank { "متقاضی" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${buyer.transactionType.labelFa} • " +
                                        if (buyer.transactionType == TransactionType.SALE) {
                                            PersianFormatters.formatShortCurrency(buyer.budget)
                                        } else {
                                            "رهن ${PersianFormatters.formatShortCurrency(buyer.maxDeposit)}"
                                        },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (buyer.preferredType.isNotEmpty()) {
                                    Text(
                                        text = buyer.preferredType.joinToString("، ") { it.labelFa },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                openExternalUrl(context, PersianFormatters.buildDivarSearchUrl(buyer))
                            },
                            enabled = divarActive,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DivarRed,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("divar_open_search_${buyer.id}")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("باز کردن فیلتر در دیوار دزفول")
                        }
                    }
                }
            }
        }
    }
}
