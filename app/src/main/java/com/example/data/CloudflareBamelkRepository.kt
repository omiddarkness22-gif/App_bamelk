package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.roundToInt

class CloudflareBamelkRepository(
    context: Context,
    override val preferences: SessionPreferences
) : BamelkRepository {

    override val appContext: Context = context.applicationContext
    override val backendMode: BackendMode = BackendMode.CLOUDFLARE

    private val cachedSnapshot = MutableStateFlow<BamelkRemoteSnapshot?>(null)
    private val refreshSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val mutationVersion = AtomicLong(0L)

    companion object {
        private const val LIVE_POLL_INTERVAL_MS = 5_000L
    }

    private suspend fun requireSession(): CloudflareSession {
        val session = preferences.getCloudflareSessionNow()
        if (!session.isAuthenticated) {
            throw IllegalStateException("نشست کاربری کلادفلر معتبر نیست. لطفاً دوباره وارد شوید.")
        }
        return session
    }

    private fun CfSyncResponse.toSnapshot(): BamelkRemoteSnapshot {
        val domainCurrentUser = currentUser.toDomain()
        val domainUsers = users.map { it.toDomain() }.ifEmpty { listOf(domainCurrentUser) }
        val teamMembers = domainUsers.map { u ->
            FirestoreTeamMember(
                id = u.id,
                userId = u.id,
                displayName = u.displayName,
                role = u.role.name,
                canChatWith = u.permissions.canChatWith,
                canViewFilesOf = u.permissions.canViewFilesOf
            )
        }
        return BamelkRemoteSnapshot(
            currentUser = domainCurrentUser,
            users = domainUsers,
            teamMembers = teamMembers,
            properties = properties.map { it.toDomain() },
            buyers = buyers.map { it.toDomain() },
            appointments = appointments.map { it.toDomain() },
            messages = messages.map { it.toDomain() },
            buyerNotes = buyerNotes.map { it.toDomain() },
            notifications = notifications.map { it.toDomain() }
        )
    }

    private suspend fun fetchAndCacheSnapshot(): Result<BamelkRemoteSnapshot> {
        return try {
            val session = requireSession()
            val versionBefore = mutationVersion.get()
            val syncResult = CloudflareApiClient.sync(session.baseUrl, session.token)
            syncResult.fold(
                onSuccess = { response ->
                    val snap = response.toSnapshot()
                    if (mutationVersion.get() == versionBefore) {
                        cachedSnapshot.value = snap
                    }
                    Result.success(snap)
                },
                onFailure = { err ->
                    if (err is CloudflareApiException && err.statusCode == 401) {
                        preferences.clearCloudflareAuth()
                    }
                    Result.failure(err)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun triggerRefresh() {
        mutationVersion.incrementAndGet()
        fetchAndCacheSnapshot()
    }

    override suspend fun initializeUser(uid: String): Result<Unit> {
        return fetchAndCacheSnapshot().map { Unit }
    }

    override suspend fun syncNow(): Result<Unit> {
        return fetchAndCacheSnapshot().map { Unit }
    }

    override fun observeSnapshot(uid: String): Flow<BamelkRemoteSnapshot> = channelFlow {
        cachedSnapshot.value?.let { send(it) }

        val collectorJob = launch {
            cachedSnapshot.collect { snap ->
                if (snap != null) send(snap)
            }
        }

        val signalJob = launch {
            refreshSignal.collect {
                fetchAndCacheSnapshot()
            }
        }

        try {
            while (currentCoroutineContext().isActive) {
                val res = fetchAndCacheSnapshot()
                if (res.isFailure && cachedSnapshot.value == null) {
                    throw res.exceptionOrNull() ?: IllegalStateException("خطا در دریافت اطلاعات از سرور کلادفلر")
                }
                delay(LIVE_POLL_INTERVAL_MS)
            }
        } finally {
            collectorJob.cancel()
            signalJob.cancel()
        }
    }

    override suspend fun copyImageUriToAppStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = appContext.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return@runCatching null

            val maxDimension = 1024
            var sampleSize = 1
            while ((srcW / sampleSize) > maxDimension * 2 || (srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@runCatching null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > maxDimension) {
                val ratio = maxDimension.toFloat() / longest.toFloat()
                val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
                val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
                val resized = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                if (resized !== decoded) decoded.recycle()
                resized
            } else {
                decoded
            }

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 74, out)
            var bytes = out.toByteArray()
            if (bytes.size > 140_000) {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, 55, out)
                bytes = out.toByteArray()
            }
            scaled.recycle()

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        }.getOrNull()
    }

    override suspend fun addProperty(property: Property, currentUser: User, allUsers: List<User>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.createProperty(session.baseUrl, session.token, property).onSuccess { triggerRefresh() }
    }

    override suspend fun updateProperty(property: Property, allUsers: List<User>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.updateProperty(session.baseUrl, session.token, property).onSuccess { triggerRefresh() }
    }

    override suspend fun deleteProperty(propertyId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.deleteProperty(session.baseUrl, session.token, propertyId).onSuccess { triggerRefresh() }
    }

    override suspend fun renewProperty(propertyId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.renewProperty(session.baseUrl, session.token, propertyId).onSuccess { triggerRefresh() }
    }

    override suspend fun addBuyer(buyer: Buyer, currentUser: User, allUsers: List<User>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.createBuyer(session.baseUrl, session.token, buyer).onSuccess { triggerRefresh() }
    }

    override suspend fun updateBuyer(buyer: Buyer, allUsers: List<User>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.updateBuyer(session.baseUrl, session.token, buyer).onSuccess { triggerRefresh() }
    }

    override suspend fun deleteBuyer(buyerId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.deleteBuyer(session.baseUrl, session.token, buyerId).onSuccess { triggerRefresh() }
    }

    override suspend fun setAllBuyersDivarMonitored(myBuyers: List<Buyer>, monitored: Boolean): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.setAllBuyersDivarMonitored(session.baseUrl, session.token, monitored).onSuccess { triggerRefresh() }
    }

    override suspend fun addBuyerNote(note: BuyerPrivateNote): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.createBuyerNote(session.baseUrl, session.token, note).onSuccess { triggerRefresh() }
    }

    override suspend fun deleteBuyerNote(noteId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.deleteBuyerNote(session.baseUrl, session.token, noteId).onSuccess { triggerRefresh() }
    }

    override suspend fun addAppointment(appointment: Appointment, currentUser: User, allUsers: List<User>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.createAppointment(session.baseUrl, session.token, appointment).onSuccess { triggerRefresh() }
    }

    override suspend fun deleteAppointment(appointmentId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.deleteAppointment(session.baseUrl, session.token, appointmentId).onSuccess { triggerRefresh() }
    }

    override suspend fun sendMessage(message: ChatMessage, currentUser: User): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.sendMessage(session.baseUrl, session.token, message).onSuccess { triggerRefresh() }
    }

    override suspend fun markMessagesAsRead(partnerId: String, unreadMessages: List<ChatMessage>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.markMessagesRead(session.baseUrl, session.token, partnerId).onSuccess { triggerRefresh() }
    }

    override suspend fun updateProfile(displayName: String, email: String, emailNotificationsEnabled: Boolean): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.updateProfile(session.baseUrl, session.token, displayName, email, emailNotificationsEnabled)
            .onSuccess { triggerRefresh() }
    }

    override suspend fun dismissMatch(currentDismissed: List<String>, matchId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.dismissMatch(session.baseUrl, session.token, matchId).onSuccess { triggerRefresh() }
    }

    override suspend fun updateTeamMemberPermissions(
        targetUser: User,
        permissions: UserPermissions,
        allMembers: List<FirestoreTeamMember>,
        allProperties: List<Property>,
        allBuyers: List<Buyer>
    ): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.updateUserPermissions(session.baseUrl, session.token, targetUser.id, permissions)
            .onSuccess { triggerRefresh() }
    }

    override suspend fun updateTeamMemberRole(targetUser: User, newRole: UserRole): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.updateUserRole(session.baseUrl, session.token, targetUser.id, newRole)
            .onSuccess { triggerRefresh() }
    }

    override suspend fun deleteConsultant(
        consultantId: String,
        adminId: String,
        consultantProperties: List<Property>,
        consultantBuyers: List<Buyer>,
        remainingUsers: List<User>
    ): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.deleteConsultant(session.baseUrl, session.token, consultantId)
            .onSuccess { triggerRefresh() }
    }

    override suspend fun createNotificationIfMissing(
        userId: String,
        text: String,
        existing: List<AppNotification>
    ): Result<Unit> {
        if (existing.any { it.userId == userId && it.text == text }) {
            return Result.success(Unit)
        }
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        return CloudflareApiClient.ensureNotification(session.baseUrl, session.token, text)
    }

    override suspend fun markNotificationAsRead(notificationId: String): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        mutationVersion.incrementAndGet()
        cachedSnapshot.value?.let { snap ->
            cachedSnapshot.value = snap.copy(
                notifications = snap.notifications.map { n ->
                    if (n.id == notificationId) n.copy(read = true) else n
                }
            )
        }
        val res = CloudflareApiClient.markNotificationRead(session.baseUrl, session.token, notificationId)
        triggerRefresh()
        return res
    }

    override suspend fun markAllNotificationsAsRead(notifications: List<AppNotification>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        val unreadIds = notifications.filter { !it.read }.map { it.id }.toSet()
        mutationVersion.incrementAndGet()
        cachedSnapshot.value?.let { snap ->
            cachedSnapshot.value = snap.copy(
                notifications = snap.notifications.map { it.copy(read = true) }
            )
        }
        val res = CloudflareApiClient.markAllNotificationsRead(session.baseUrl, session.token)
        if (res.isSuccess) {
            mutationVersion.incrementAndGet()
            val refreshed = fetchAndCacheSnapshot().getOrNull()
            // Fallback for older deployed Workers whose read-all skipped rows with readStatus IS NULL
            val stillUnreadIds = refreshed?.notifications
                ?.filter { !it.read && (unreadIds.isEmpty() || it.id in unreadIds) }
                ?.map { it.id }
                ?.take(60)
                .orEmpty()
            if (stillUnreadIds.isNotEmpty()) {
                stillUnreadIds.forEach { id ->
                    CloudflareApiClient.markNotificationRead(session.baseUrl, session.token, id)
                }
                triggerRefresh()
            }
        } else {
            triggerRefresh()
        }
        return res
    }

    override suspend fun deleteAllNotifications(notifications: List<AppNotification>): Result<Unit> {
        val session = runCatching { requireSession() }.getOrElse { return Result.failure(it) }
        mutationVersion.incrementAndGet()
        cachedSnapshot.value?.let { snap ->
            cachedSnapshot.value = snap.copy(notifications = emptyList())
        }
        val res = CloudflareApiClient.deleteAllNotifications(session.baseUrl, session.token)
        triggerRefresh()
        return res
    }
}
