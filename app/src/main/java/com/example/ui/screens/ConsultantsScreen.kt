package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    onAddConsultant: (username: String, email: String, displayName: String, password: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onUpdatePermissions: (User, UserPermissions) -> Unit,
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
                style = MaterialTheme.typography.titleMedium
            )
        }
        return
    }

    val consultants = remember(allUsers) {
        allUsers.filter { it.role != UserRole.ADMIN }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var permissionsTarget by remember { mutableStateOf<User?>(null) }
    var deleteTarget by remember { mutableStateOf<User?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("add_consultant_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "افزودن مشاور")
            }
        }
    ) { innerPadding ->
        if (consultants.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.People,
                        contentDescription = null,
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "هنوز مشاوری اضافه نشده است.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(consultants, key = { it.id }) { consultant ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                        text = consultant.displayName.ifBlank { consultant.name }.take(1),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = consultant.displayName.ifBlank { consultant.name },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "@${consultant.name} • ${consultant.email}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Text(
                                text = "دسترسی چت: ${PersianFormatters.formatInt(consultant.permissions.canChatWith.size)} نفر • مشاهده فایل‌ها: ${PersianFormatters.formatInt(consultant.permissions.canViewFilesOf.size)} نفر",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { permissionsTarget = consultant },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("manage_permissions_${consultant.id}")
                                ) {
                                    Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("دسترسی‌ها")
                                }
                                IconButton(
                                    onClick = { deleteTarget = consultant },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("delete_consultant_${consultant.id}")
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "حذف مشاور",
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

    if (showAddDialog) {
        AddConsultantDialog(
            onAdd = onAddConsultant,
            onDismiss = { showAddDialog = false }
        )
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
            title = "حذف مشاور",
            message = "آیا از حذف مشاور «${target.displayName.ifBlank { target.name }}» مطمئن هستید؟ تمامی املاک و متقاضیان این مشاور به حساب مدیر کل منتقل خواهد شد.",
            onConfirm = {
                onDeleteConsultant(target.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun AddConsultantDialog(
    onAdd: (username: String, email: String, displayName: String, password: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("افزودن مشاور جدید")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                errorText?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; errorText = null },
                    label = { Text("نام کاربری *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("consultant_username_input")
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; errorText = null },
                    label = { Text("نام نمایشی (نام و نام خانوادگی)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("consultant_display_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorText = null },
                    label = { Text("ایمیل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("consultant_email_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorText = null },
                    label = { Text("رمز عبور (حداقل ۸ کاراکتر) *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("consultant_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onAdd(username, email, displayName, password) { res ->
                        res.onSuccess { onDismiss() }
                            .onFailure { errorText = it.message ?: "خطا در افزودن مشاور" }
                    }
                },
                enabled = username.isNotBlank() && password.length >= 8,
                modifier = Modifier.testTag("save_consultant_button")
            ) {
                Text("ثبت مشاور")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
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
