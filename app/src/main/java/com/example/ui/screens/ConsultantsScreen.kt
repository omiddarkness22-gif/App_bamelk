package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.User
import com.example.data.UserPermissions
import com.example.data.UserRole
import com.example.ui.components.ConfirmDeleteDialog
import com.example.util.PersianFormatters

@Composable
fun ConsultantsScreen(
    currentUser: User,
    allUsers: List<User>,
    onUpdatePermissions: (User, UserPermissions) -> Unit,
    onUpdateRole: (User, UserRole) -> Unit,
    onDeleteConsultant: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (currentUser.role != UserRole.ADMIN) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "فقط مدیر کل به بخش مدیریت مشاوران دسترسی دارد.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        return
    }

    val teamMembers = remember(allUsers, currentUser.id) {
        allUsers.filter { it.id != currentUser.id }
    }
    var permissionsTarget by remember { mutableStateOf<User?>(null) }
    var deleteTarget by remember { mutableStateOf<User?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "هر مشاور پس از ورود یا ثبت‌نام در سیستم به طور خودکار در این لیست ظاهر می‌شود و می‌توانید نقش و دسترسی‌های او را تنظیم کنید.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
        HorizontalDivider(thickness = 1.25.dp, color = MaterialTheme.colorScheme.outlineVariant)

        if (teamMembers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "هنوز همکار دیگری در سیستم ثبت‌نام نکرده است.",
                        style = MaterialTheme.typography.titleMedium,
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
                items(teamMembers, key = { it.id }) { member ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.25.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = member.displayName.ifBlank { member.name }.take(1),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = member.displayName.ifBlank { member.name },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "نقش: ${member.role.labelFa}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                UserRole.entries.forEach { roleOption ->
                                    FilterChip(
                                        selected = member.role == roleOption,
                                        onClick = {
                                            if (member.role != roleOption) {
                                                onUpdateRole(member, roleOption)
                                            }
                                        },
                                        leadingIcon = if (roleOption == UserRole.ADMIN) {
                                            { Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        label = { Text(roleOption.labelFa) }
                                    )
                                }
                            }

                            Text(
                                text = "دسترسی چت: ${PersianFormatters.formatInt(member.permissions.canChatWith.size)} نفر • مشاهده فایل‌ها: ${PersianFormatters.formatInt(member.permissions.canViewFilesOf.size)} نفر",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { permissionsTarget = member },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("manage_permissions_${member.id}")
                                ) {
                                    Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("دسترسی‌ها")
                                }
                                IconButton(
                                    onClick = { deleteTarget = member },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_consultant_${member.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "حذف همکار",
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

    permissionsTarget?.let { target ->
        PermissionsDialog(
            targetUser = target,
            allUsers = allUsers,
            onSave = { perms ->
                onUpdatePermissions(target, perms)
                permissionsTarget = null
            },
            onDismiss = { permissionsTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف همکار",
            message = "آیا از حذف «${target.displayName.ifBlank { target.name }}» مطمئن هستید؟ تمامی املاک و متقاضیان این همکار به حساب مدیر کل منتقل خواهد شد.",
            onConfirm = {
                onDeleteConsultant(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun PermissionsDialog(
    targetUser: User,
    allUsers: List<User>,
    onSave: (UserPermissions) -> Unit,
    onDismiss: () -> Unit
) {
    val others = remember(allUsers, targetUser.id) {
        allUsers.filter { it.id != targetUser.id }
    }
    var chatIds by remember { mutableStateOf(targetUser.permissions.canChatWith.toSet()) }
    var fileIds by remember { mutableStateOf(targetUser.permissions.canViewFilesOf.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("دسترسی‌های ${targetUser.displayName.ifBlank { targetUser.name }}")
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اجازه گفتگو (چت) با:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                others.forEach { other ->
                    val checked = chatIds.contains(other.id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                chatIds = if (c) chatIds + other.id else chatIds - other.id
                            }
                        )
                        Text("${other.displayName.ifBlank { other.name }} (${other.role.labelFa})")
                    }
                }

                HorizontalDivider()

                Text("اجازه مشاهده فایل‌های غیرخصوصی:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                others.forEach { other ->
                    val checked = fileIds.contains(other.id)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                fileIds = if (c) fileIds + other.id else fileIds - other.id
                            }
                        )
                        Text("${other.displayName.ifBlank { other.name }} (${other.role.labelFa})")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        UserPermissions(
                            canChatWith = chatIds.toList(),
                            canViewFilesOf = fileIds.toList()
                        )
                    )
                },
                modifier = Modifier.testTag("save_permissions_button")
            ) {
                Text("ذخیره دسترسی‌ها")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
