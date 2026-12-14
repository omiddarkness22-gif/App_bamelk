package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.Flow

enum class BackendMode(val key: String, val labelFa: String) {
    FIREBASE("firebase", "سرور ابری فایربیس"),
    CLOUDFLARE("cloudflare", "سرور کلادفلر D1");

    companion object {
        fun fromKey(key: String?): BackendMode =
            entries.firstOrNull { it.key == key } ?: CLOUDFLARE
    }
}

data class ActiveAuthSession(
    val mode: BackendMode,
    val userId: String,
    val accountLabel: String,
    val cloudflareBaseUrl: String = ""
)

data class BamelkRemoteSnapshot(
    val currentUser: User?,
    val users: List<User>,
    val teamMembers: List<FirestoreTeamMember>,
    val properties: List<Property>,
    val buyers: List<Buyer>,
    val appointments: List<Appointment>,
    val messages: List<ChatMessage>,
    val buyerNotes: List<BuyerPrivateNote>,
    val notifications: List<AppNotification>
)

interface BamelkRepository {
    val appContext: Context
    val preferences: SessionPreferences
    val backendMode: BackendMode

    suspend fun initializeUser(uid: String): Result<Unit>
    fun observeSnapshot(uid: String): Flow<BamelkRemoteSnapshot>
    suspend fun syncNow(): Result<Unit> = Result.success(Unit)

    suspend fun copyImageUriToAppStorage(uri: Uri): String?

    suspend fun addProperty(property: Property, currentUser: User, allUsers: List<User>): Result<Unit>
    suspend fun updateProperty(property: Property, allUsers: List<User>): Result<Unit>
    suspend fun deleteProperty(propertyId: String): Result<Unit>
    suspend fun renewProperty(propertyId: String): Result<Unit>

    suspend fun addBuyer(buyer: Buyer, currentUser: User, allUsers: List<User>): Result<Unit>
    suspend fun updateBuyer(buyer: Buyer, allUsers: List<User>): Result<Unit>
    suspend fun deleteBuyer(buyerId: String): Result<Unit>
    suspend fun setAllBuyersDivarMonitored(myBuyers: List<Buyer>, monitored: Boolean): Result<Unit>

    suspend fun addBuyerNote(note: BuyerPrivateNote): Result<Unit>
    suspend fun deleteBuyerNote(noteId: String): Result<Unit>

    suspend fun addAppointment(appointment: Appointment, currentUser: User, allUsers: List<User>): Result<Unit>
    suspend fun deleteAppointment(appointmentId: String): Result<Unit>

    suspend fun sendMessage(message: ChatMessage, currentUser: User): Result<Unit>
    suspend fun markMessagesAsRead(partnerId: String, unreadMessages: List<ChatMessage>): Result<Unit>

    suspend fun updateProfile(displayName: String, email: String, emailNotificationsEnabled: Boolean): Result<Unit>
    suspend fun dismissMatch(currentDismissed: List<String>, matchId: String): Result<Unit>

    suspend fun updateTeamMemberPermissions(
        targetUser: User,
        permissions: UserPermissions,
        allMembers: List<FirestoreTeamMember>,
        allProperties: List<Property>,
        allBuyers: List<Buyer>
    ): Result<Unit>

    suspend fun updateTeamMemberRole(targetUser: User, newRole: UserRole): Result<Unit>

    suspend fun deleteConsultant(
        consultantId: String,
        adminId: String,
        consultantProperties: List<Property>,
        consultantBuyers: List<Buyer>,
        remainingUsers: List<User>
    ): Result<Unit>

    suspend fun createNotificationIfMissing(
        userId: String,
        text: String,
        existing: List<AppNotification>
    ): Result<Unit>

    suspend fun markNotificationAsRead(notificationId: String): Result<Unit>
    suspend fun markAllNotificationsAsRead(notifications: List<AppNotification>): Result<Unit>
    suspend fun deleteAllNotifications(notifications: List<AppNotification>): Result<Unit>
}
