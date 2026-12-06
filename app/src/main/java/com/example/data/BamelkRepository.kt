package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.UUID

class BamelkRepository(
    private val context: Context,
    private val dao: BamelkDao,
    val preferences: SessionPreferences
) {
    val users: Flow<List<User>> = dao.observeUsers().map { list -> list.map { it.toDomain() } }
    val properties: Flow<List<Property>> = dao.observeProperties().map { list -> list.map { it.toDomain() } }
    val buyers: Flow<List<Buyer>> = dao.observeBuyers().map { list -> list.map { it.toDomain() } }
    val appointments: Flow<List<Appointment>> = dao.observeAppointments().map { list -> list.map { it.toDomain() } }
    val messages: Flow<List<ChatMessage>> = dao.observeMessages().map { list -> list.map { it.toDomain() } }
    val buyerNotes: Flow<List<BuyerPrivateNote>> = dao.observeBuyerNotes().map { list -> list.map { it.toDomain() } }
    val notifications: Flow<List<AppNotification>> = dao.observeNotifications().map { list -> list.map { it.toDomain() } }

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    suspend fun needsInitialSetup(): Boolean = dao.getUserCount() == 0

    suspend fun registerFirstAdmin(
        username: String,
        email: String,
        displayName: String,
        password: String
    ): Result<User> {
        if (dao.getUserCount() > 0) {
            return Result.failure(IllegalStateException("ادمین اولیه قبلاً ثبت شده است."))
        }
        val cleanName = username.trim()
        val cleanEmail = email.trim()
        if (cleanName.isEmpty() || password.length < 8) {
            return Result.failure(IllegalArgumentException("نام کاربری الزامی و رمز عبور باید حداقل ۸ کاراکتر باشد."))
        }
        val user = User(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            displayName = displayName.ifBlank { cleanName },
            email = cleanEmail.ifBlank { cleanName },
            role = UserRole.ADMIN,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertUser(UserEntity.fromDomain(user, hashPassword(password)))
        return Result.success(user)
    }

    suspend fun login(identifier: String, password: String): Result<User> {
        val entity = dao.findUserByIdentifier(identifier.trim())
            ?: return Result.failure(IllegalArgumentException("نام کاربری/ایمیل یا رمز عبور اشتباه است."))
        if (entity.passwordHash != hashPassword(password)) {
            return Result.failure(IllegalArgumentException("نام کاربری/ایمیل یا رمز عبور اشتباه است."))
        }
        preferences.setLoggedInUserId(entity.id)
        return Result.success(entity.toDomain())
    }

    suspend fun logout() {
        preferences.setLoggedInUserId(null)
    }

    suspend fun updateUser(updatedUser: User) {
        val existing = dao.getUserById(updatedUser.id) ?: return
        dao.upsertUser(UserEntity.fromDomain(updatedUser, existing.passwordHash))
    }

    suspend fun updateUserPassword(userId: String, oldPass: String, newPass: String): Result<Unit> {
        val existing = dao.getUserById(userId)
            ?: return Result.failure(IllegalStateException("کاربر یافت نشد."))
        if (existing.passwordHash != hashPassword(oldPass)) {
            return Result.failure(IllegalArgumentException("رمز عبور فعلی اشتباه است."))
        }
        if (newPass.length < 8) {
            return Result.failure(IllegalArgumentException("رمز عبور جدید باید حداقل ۸ کاراکتر باشد."))
        }
        dao.upsertUser(existing.copy(passwordHash = hashPassword(newPass)))
        return Result.success(Unit)
    }

    suspend fun addConsultant(
        username: String,
        email: String,
        displayName: String,
        password: String
    ): Result<User> {
        if (dao.findUserByIdentifier(username.trim()) != null) {
            return Result.failure(IllegalArgumentException("این نام کاربری یا ایمیل قبلاً ثبت شده است."))
        }
        if (password.length < 8) {
            return Result.failure(IllegalArgumentException("رمز عبور باید حداقل ۸ کاراکتر باشد."))
        }
        val consultant = User(
            id = UUID.randomUUID().toString(),
            name = username.trim(),
            displayName = displayName.trim(),
            email = email.trim(),
            role = UserRole.CONSULTANT,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertUser(UserEntity.fromDomain(consultant, hashPassword(password)))
        return Result.success(consultant)
    }

    suspend fun deleteConsultant(consultantId: String, adminId: String) {
        dao.transferPropertiesOwner(consultantId, adminId)
        dao.transferBuyersOwner(consultantId, adminId)
        dao.deleteUserById(consultantId)
    }

    suspend fun dismissMatch(userId: String, matchId: String) {
        val existing = dao.getUserById(userId) ?: return
        val domain = existing.toDomain()
        if (!domain.dismissedMatches.contains(matchId)) {
            val updated = domain.copy(dismissedMatches = domain.dismissedMatches + matchId)
            dao.upsertUser(UserEntity.fromDomain(updated, existing.passwordHash))
        }
    }

    // --- Properties ---
    suspend fun copyImageUriToAppStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val imagesDir = File(context.filesDir, "property_images")
            if (!imagesDir.exists()) imagesDir.mkdirs()
            val fileName = "prop_${UUID.randomUUID()}.jpg"
            val destFile = File(imagesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        }.getOrNull()
    }

    suspend fun addProperty(property: Property, currentUser: User, allUsers: List<User>) {
        dao.upsertProperty(PropertyEntity.fromDomain(property))
        val senderName = currentUser.displayName.ifBlank { currentUser.name }
        val notifText = "ملک جدید \"${property.title}\" توسط $senderName ثبت شد."
        allUsers.filter { it.id != currentUser.id }.forEach { other ->
            val canView = other.role == UserRole.ADMIN ||
                other.permissions.canViewFilesOf.contains(currentUser.id)
            if (canView) {
                dao.insertNotification(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = other.id,
                        text = notifText
                    )
                )
            }
        }
    }

    suspend fun updateProperty(property: Property) {
        dao.upsertProperty(PropertyEntity.fromDomain(property))
    }

    suspend fun deleteProperty(propertyId: String) {
        dao.deletePropertyById(propertyId)
    }

    suspend fun renewProperty(propertyId: String) {
        dao.renewProperty(propertyId, System.currentTimeMillis())
    }

    // --- Buyers ---
    suspend fun addBuyer(buyer: Buyer, currentUser: User, allUsers: List<User>) {
        dao.upsertBuyer(BuyerEntity.fromDomain(buyer))
        val senderName = currentUser.displayName.ifBlank { currentUser.name }
        val typeStr = if (buyer.transactionType == TransactionType.SALE) "خرید" else "اجاره"
        val notifText = "متقاضی جدید ($typeStr) توسط $senderName ثبت شد."
        allUsers.filter { it.id != currentUser.id }.forEach { other ->
            val canView = other.role == UserRole.ADMIN ||
                other.permissions.canViewFilesOf.contains(currentUser.id)
            if (canView) {
                dao.insertNotification(
                    NotificationEntity(
                        id = UUID.randomUUID().toString(),
                        userId = other.id,
                        text = notifText
                    )
                )
            }
        }
    }

    suspend fun updateBuyer(buyer: Buyer) {
        dao.upsertBuyer(BuyerEntity.fromDomain(buyer))
    }

    suspend fun deleteBuyer(buyerId: String) {
        dao.deleteBuyerById(buyerId)
    }

    suspend fun setAllBuyersDivarMonitored(ownerId: String, monitored: Boolean) {
        dao.setAllBuyersDivarMonitored(ownerId, monitored)
    }

    // --- Buyer Notes ---
    suspend fun addBuyerNote(note: BuyerPrivateNote) {
        dao.insertBuyerNote(BuyerPrivateNoteEntity.fromDomain(note))
    }

    suspend fun deleteBuyerNote(noteId: String) {
        dao.deleteBuyerNoteById(noteId)
    }

    // --- Appointments ---
    suspend fun addAppointment(appointment: Appointment, currentUser: User, allUsers: List<User>) {
        dao.upsertAppointment(AppointmentEntity.fromDomain(appointment))
        val admin = allUsers.firstOrNull { it.role == UserRole.ADMIN }
        if (admin != null && admin.id != currentUser.id) {
            dao.insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = admin.id,
                    text = "قرار بازدید جدید برای ملک ${appointment.propertyTitle} در تاریخ ${appointment.date}"
                )
            )
        }
    }

    suspend fun deleteAppointment(appointmentId: String) {
        dao.deleteAppointmentById(appointmentId)
    }

    // --- Chat ---
    suspend fun sendMessage(message: ChatMessage, currentUser: User) {
        dao.insertMessage(ChatMessageEntity.fromDomain(message))
        val senderName = currentUser.displayName.ifBlank { currentUser.name }
        val preview = if (message.text.length > 30) message.text.take(30) + "..." else message.text
        dao.insertNotification(
            NotificationEntity(
                id = UUID.randomUUID().toString(),
                userId = message.receiverId,
                text = "پیام جدید از $senderName: $preview"
            )
        )
    }

    suspend fun markMessagesAsRead(partnerId: String, currentUserId: String) {
        dao.markMessagesAsRead(partnerId, currentUserId)
    }

    // --- Notifications ---
    suspend fun createNotificationIfMissing(userId: String, text: String, existing: List<AppNotification>) {
        if (existing.none { it.userId == userId && it.text == text }) {
            dao.insertNotification(
                NotificationEntity(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    text = text
                )
            )
        }
    }

    suspend fun markNotificationAsRead(id: String) = dao.markNotificationAsRead(id)
    suspend fun markAllNotificationsAsRead(userId: String) = dao.markAllNotificationsAsRead(userId)
    suspend fun deleteAllNotifications(userId: String) = dao.deleteAllNotificationsForUser(userId)
}
