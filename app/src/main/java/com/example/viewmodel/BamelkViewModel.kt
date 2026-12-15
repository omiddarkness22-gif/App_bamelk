package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.Appointment
import com.example.data.BamelkRepository
import com.example.data.Buyer
import com.example.data.BuyerPrivateNote
import com.example.data.ChatMessage
import com.example.data.FirestoreTeamMember
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.User
import com.example.data.UserPermissions
import com.example.data.UserRole
import com.example.notifications.BamelkNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class BamelkUiState(
    val isInitialized: Boolean = false,
    val currentUser: User? = null,
    val users: List<User> = emptyList(),
    val teamMembers: List<FirestoreTeamMember> = emptyList(),
    val properties: List<Property> = emptyList(),
    val buyers: List<Buyer> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val buyerNotes: List<BuyerPrivateNote> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val hasCompletedTour: Boolean = false,
    val divarBotActive: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val hasPromptedBiometric: Boolean = false,
    val themeMode: String = "dark",
    val selectedConsultantFilterId: String? = null,
    val matchTolerancePercent: Int = 10,
    val streamError: String? = null
)

private data class PrefsStreams(
    val hasCompletedTour: Boolean,
    val divarBotActive: Boolean,
    val biometricLockEnabled: Boolean,
    val hasPromptedBiometric: Boolean,
    val themeMode: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class BamelkViewModel(
    private val repository: BamelkRepository,
    val currentUserId: String
) : ViewModel() {

    private val selectedConsultantFilterId = MutableStateFlow<String?>(null)
    private val matchTolerancePercent = MutableStateFlow(10)
    private val bootstrapState = MutableStateFlow<Result<Unit>?>(null)
    private val expiryNotificationMutex = Mutex()
    private var cachedNotifiedExpiredKeys: MutableSet<String>? = null

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    val uiState: StateFlow<BamelkUiState> = bootstrapState
        .flatMapLatest { bootResult ->
            when {
                bootResult == null -> flowOf(BamelkUiState(isInitialized = false))
                bootResult.isFailure -> flowOf(
                    BamelkUiState(
                        isInitialized = true,
                        streamError = bootResult.exceptionOrNull()?.localizedMessage
                            ?: "خطا در راه‌اندازی پروفایل کاربری"
                    )
                )
                else -> {
                    val prefsFlow = combine(
                        repository.preferences.hasCompletedTour,
                        repository.preferences.divarBotActive,
                        repository.preferences.biometricLockEnabled,
                        repository.preferences.hasPromptedBiometric,
                        repository.preferences.themeMode
                    ) { tourDone, divarActive, biometricEnabled, biometricPrompted, themeMode ->
                        PrefsStreams(tourDone, divarActive, biometricEnabled, biometricPrompted, themeMode)
                    }

                    combine(
                        repository.observeSnapshot(currentUserId),
                        prefsFlow,
                        selectedConsultantFilterId,
                        matchTolerancePercent
                    ) { snapshot, prefs, filterId, tolerance ->
                        BamelkUiState(
                            isInitialized = true,
                            currentUser = snapshot.currentUser,
                            users = snapshot.users,
                            teamMembers = snapshot.teamMembers,
                            properties = snapshot.properties,
                            buyers = snapshot.buyers,
                            appointments = snapshot.appointments,
                            messages = snapshot.messages,
                            buyerNotes = snapshot.buyerNotes,
                            notifications = snapshot.notifications,
                            hasCompletedTour = prefs.hasCompletedTour,
                            divarBotActive = prefs.divarBotActive,
                            biometricLockEnabled = prefs.biometricLockEnabled,
                            hasPromptedBiometric = prefs.hasPromptedBiometric,
                            themeMode = prefs.themeMode,
                            selectedConsultantFilterId = filterId,
                            matchTolerancePercent = tolerance,
                            streamError = null
                        )
                    }.catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(
                            BamelkUiState(
                                isInitialized = true,
                                streamError = rootError.localizedMessage ?: "خطا در ارتباط با سرور"
                            )
                        )
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BamelkUiState()
        )

    init {
        bootstrapCurrentUser()
        viewModelScope.launch {
            uiState.collect { state ->
                val user = state.currentUser ?: return@collect
                if (state.streamError != null) return@collect
                syncExpiredPropertyNotifications(state, user)
                val unreadUserNotifs = state.notifications.filter { it.userId == user.id && !it.read }
                if (unreadUserNotifs.isNotEmpty()) {
                    BamelkNotificationHelper.notifyUnreadIfNew(
                        context = repository.appContext,
                        preferences = repository.preferences,
                        notifications = unreadUserNotifs
                    )
                }
            }
        }
    }

    private fun buildExpiryKey(userId: String, prop: Property): String =
        "$userId|${prop.id}|${prop.createdAt}"

    private fun buildExpiryMessage(prop: Property): String =
        "فایل ملک \"${prop.title}\" به پایان مهلت ۳۰ روزه رسیده است. لطفاً تمدید یا حذف کنید."

    private fun findExpiredOwnedProperties(state: BamelkUiState, user: User): List<Property> {
        val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
        val now = System.currentTimeMillis()
        return state.properties.filter {
            it.ownerId == user.id &&
                it.status == PropertyStatus.AVAILABLE &&
                (now - it.createdAt) >= thirtyDaysMillis
        }
    }

    private suspend fun getOrLoadNotifiedExpiredKeys(): MutableSet<String> {
        cachedNotifiedExpiredKeys?.let { return it }
        val loaded = repository.preferences.getNotifiedExpiredPropertyKeys().toMutableSet()
        cachedNotifiedExpiredKeys = loaded
        return loaded
    }

    private suspend fun acknowledgeExpiredProperties(keys: Collection<String>) {
        if (keys.isEmpty()) return
        expiryNotificationMutex.withLock {
            val knownKeys = getOrLoadNotifiedExpiredKeys()
            val added = keys.filter { knownKeys.add(it) }
            if (added.isNotEmpty()) {
                repository.preferences.markExpiredPropertiesNotified(added)
            }
        }
    }

    private suspend fun syncExpiredPropertyNotifications(state: BamelkUiState, user: User) {
        val expiredProps = findExpiredOwnedProperties(state, user)
        if (expiredProps.isEmpty()) return

        val toCreate = mutableListOf<Pair<String, String>>()
        expiryNotificationMutex.withLock {
            val knownKeys = getOrLoadNotifiedExpiredKeys()
            val newlyAcknowledged = mutableListOf<String>()

            expiredProps.forEach { prop ->
                val key = buildExpiryKey(user.id, prop)
                if (key in knownKeys) return@forEach

                val msg = buildExpiryMessage(prop)
                knownKeys.add(key)
                newlyAcknowledged.add(key)

                val alreadyExists = state.notifications.any { it.userId == user.id && it.text == msg }
                if (!alreadyExists) {
                    toCreate.add(key to msg)
                }
            }

            if (newlyAcknowledged.isNotEmpty()) {
                repository.preferences.markExpiredPropertiesNotified(newlyAcknowledged)
            }
        }

        toCreate.forEach { (_, msg) ->
            repository.createNotificationIfMissing(user.id, msg, state.notifications)
        }
    }

    fun bootstrapCurrentUser() {
        viewModelScope.launch {
            bootstrapState.value = null
            bootstrapState.value = repository.initializeUser(currentUserId)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            repository.syncNow()
                .onSuccess { _toastMessages.tryEmit("اطلاعات با سرور وب همگام‌سازی شد.") }
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "خطا در همگام‌سازی با سرور")
                }
        }
    }

    fun showToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun setConsultantFilter(consultantId: String?) {
        selectedConsultantFilterId.value = consultantId
    }

    fun setTourCompleted(completed: Boolean) {
        viewModelScope.launch {
            repository.preferences.setHasCompletedTour(completed)
        }
    }

    fun setDivarBotActive(active: Boolean) {
        viewModelScope.launch {
            repository.preferences.setDivarBotActive(active)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setBiometricLockEnabled(enabled)
        }
    }

    fun setHasPromptedBiometric(prompted: Boolean) {
        viewModelScope.launch {
            repository.preferences.setHasPromptedBiometric(prompted)
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            repository.preferences.setThemeMode(mode)
        }
    }

    fun setMatchTolerancePercent(percent: Int) {
        matchTolerancePercent.value = percent.coerceIn(0, 50)
    }

    // --- Properties ---
    suspend fun importImagesFromPicker(uris: List<Uri>): List<String> {
        return uris.mapNotNull { uri -> repository.copyImageUriToAppStorage(uri) }
    }

    fun saveProperty(property: Property, isNew: Boolean) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            val res = if (isNew) {
                repository.addProperty(property, user, state.users)
            } else {
                repository.updateProperty(property, state.users)
            }
            res.onSuccess {
                _toastMessages.tryEmit(if (isNew) "ملک جدید با موفقیت ثبت شد." else "اطلاعات ملک بروزرسانی شد.")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره ملک")
            }
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
                .onSuccess { _toastMessages.tryEmit("فایل ملک حذف شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در حذف فایل ملک") }
        }
    }

    fun renewProperty(propertyId: String) {
        viewModelScope.launch {
            repository.renewProperty(propertyId)
                .onSuccess { _toastMessages.tryEmit("مهلت فایل ملک برای ۳۰ روز دیگر تمدید شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در تمدید ملک") }
        }
    }

    fun updatePropertyStatus(property: Property, status: PropertyStatus) {
        val state = uiState.value
        viewModelScope.launch {
            repository.updateProperty(property.copy(status = status), state.users)
                .onSuccess { _toastMessages.tryEmit("وضعیت ملک به «${status.labelFa}» تغییر یافت.") }
                .onFailure { _toastMessages.tryEmit("خطا در تغییر وضعیت ملک") }
        }
    }

    // --- Buyers & Notes ---
    fun saveBuyer(buyer: Buyer, isNew: Boolean) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            val res = if (isNew) {
                repository.addBuyer(buyer, user, state.users)
            } else {
                repository.updateBuyer(buyer, state.users)
            }
            res.onSuccess {
                _toastMessages.tryEmit(if (isNew) "متقاضی جدید با موفقیت ثبت شد." else "اطلاعات متقاضی بروزرسانی شد.")
            }.onFailure { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره متقاضی")
            }
        }
    }

    fun deleteBuyer(buyerId: String) {
        viewModelScope.launch {
            repository.deleteBuyer(buyerId)
                .onSuccess { _toastMessages.tryEmit("متقاضی حذف شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در حذف متقاضی") }
        }
    }

    fun toggleBuyerDivarMonitored(buyer: Buyer, monitored: Boolean) {
        val state = uiState.value
        viewModelScope.launch {
            repository.updateBuyer(buyer.copy(divarMonitored = monitored), state.users)
                .onFailure { _toastMessages.tryEmit("خطا در بروزرسانی وضعیت پایش") }
        }
    }

    fun setAllMyBuyersDivarMonitored(monitored: Boolean) {
        val buyers = uiState.value.buyers
        viewModelScope.launch {
            repository.setAllBuyersDivarMonitored(buyers, monitored)
                .onFailure { _toastMessages.tryEmit("خطا در بروزرسانی متقاضیان") }
        }
    }

    fun addBuyerNote(buyerId: String, text: String, stage: String?) {
        val user = uiState.value.currentUser ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addBuyerNote(
                BuyerPrivateNote(
                    id = UUID.randomUUID().toString(),
                    buyerId = buyerId,
                    userId = user.id,
                    text = text.trim(),
                    stage = stage?.takeIf { it.isNotBlank() }
                )
            ).onSuccess {
                _toastMessages.tryEmit("یادداشت خصوصی ثبت شد.")
            }.onFailure {
                _toastMessages.tryEmit("خطا در ثبت یادداشت")
            }
        }
    }

    fun deleteBuyerNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteBuyerNote(noteId)
                .onSuccess { _toastMessages.tryEmit("یادداشت حذف شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در حذف یادداشت") }
        }
    }

    // --- Matches & Appointments ---
    fun dismissMatch(matchId: String) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.dismissMatch(user.dismissedMatches, matchId)
                .onSuccess { _toastMessages.tryEmit("تطابق از لیست پنهان شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در پنهان کردن تطابق") }
        }
    }

    fun scheduleAppointment(
        matchId: String,
        buyerName: String,
        propertyTitle: String,
        date: String,
        time: String,
        notes: String
    ) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            repository.addAppointment(
                appointment = Appointment(
                    id = UUID.randomUUID().toString(),
                    matchId = matchId,
                    buyerName = buyerName,
                    propertyTitle = propertyTitle,
                    date = date,
                    time = time,
                    notes = notes,
                    ownerId = user.id
                ),
                currentUser = user,
                allUsers = state.users
            ).onSuccess {
                _toastMessages.tryEmit("قرار بازدید با موفقیت ثبت شد.")
            }.onFailure {
                _toastMessages.tryEmit("خطا در ثبت قرار بازدید")
            }
        }
    }

    fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            repository.deleteAppointment(appointmentId)
                .onSuccess { _toastMessages.tryEmit("قرار بازدید لغو شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در لغو قرار بازدید") }
        }
    }

    // --- Team & Permissions ---
    fun updateUserPermissions(targetUser: User, permissions: UserPermissions) {
        val state = uiState.value
        viewModelScope.launch {
            repository.updateTeamMemberPermissions(
                targetUser = targetUser,
                permissions = permissions,
                allMembers = state.teamMembers,
                allProperties = state.properties,
                allBuyers = state.buyers
            ).onSuccess {
                _toastMessages.tryEmit("دسترسی‌های ${targetUser.displayName.ifBlank { targetUser.name }} بروزرسانی شد.")
            }.onFailure {
                _toastMessages.tryEmit("خطا در بروزرسانی دسترسی‌ها")
            }
        }
    }

    fun updateUserRole(targetUser: User, newRole: UserRole) {
        val admin = uiState.value.currentUser ?: return
        if (admin.role != UserRole.ADMIN || targetUser.id == admin.id) return
        viewModelScope.launch {
            repository.updateTeamMemberRole(targetUser, newRole)
                .onSuccess {
                    _toastMessages.tryEmit("نقش ${targetUser.displayName} به «${newRole.labelFa}» تغییر یافت.")
                }
                .onFailure {
                    _toastMessages.tryEmit("خطا در تغییر نقش کاربر")
                }
        }
    }

    fun deleteConsultant(consultantId: String) {
        val state = uiState.value
        val admin = state.currentUser ?: return
        if (admin.role != UserRole.ADMIN) return
        viewModelScope.launch {
            val consultantProps = state.properties.filter { it.ownerId == consultantId }
            val consultantBuyers = state.buyers.filter { it.ownerId == consultantId }
            val remainingUsers = state.users.filter { it.id != consultantId }
            repository.deleteConsultant(
                consultantId = consultantId,
                adminId = admin.id,
                consultantProperties = consultantProps,
                consultantBuyers = consultantBuyers,
                remainingUsers = remainingUsers
            ).onSuccess {
                _toastMessages.tryEmit("مشاور حذف شد و فایل‌های او به مدیر منتقل گردید.")
            }.onFailure {
                _toastMessages.tryEmit("خطا در حذف مشاور")
            }
        }
    }

    // --- Chat ---
    fun sendChatMessage(receiverId: String, text: String) {
        val user = uiState.value.currentUser ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.sendMessage(
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    senderId = user.id,
                    receiverId = receiverId,
                    text = clean
                ),
                user
            ).onFailure {
                _toastMessages.tryEmit("خطا در ارسال پیام")
            }
        }
    }

    fun markChatRead(partnerId: String) {
        val state = uiState.value
        val user = state.currentUser ?: return
        val unreadFromPartner = state.messages.filter {
            it.senderId == partnerId && it.receiverId == user.id && !it.read
        }
        if (unreadFromPartner.isEmpty()) return
        viewModelScope.launch {
            repository.markMessagesAsRead(partnerId, unreadFromPartner)
        }
    }

    // --- Notifications ---
    fun markNotificationRead(id: String) {
        val state = uiState.value
        val user = state.currentUser
        val targetNotif = state.notifications.firstOrNull { it.id == id }
        BamelkNotificationHelper.cancelSystemNotification(repository.appContext, id)
        viewModelScope.launch {
            repository.preferences.markNotificationsShown(listOf(id))
            if (user != null && targetNotif != null) {
                val matchingExpiredKeys = findExpiredOwnedProperties(state, user)
                    .filter { buildExpiryMessage(it) == targetNotif.text }
                    .map { buildExpiryKey(user.id, it) }
                acknowledgeExpiredProperties(matchingExpiredKeys)
            }
            repository.markNotificationAsRead(id)
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "خطا در ثبت وضعیت اعلان")
                }
        }
    }

    fun markAllNotificationsRead() {
        val state = uiState.value
        val user = state.currentUser
        val notifs = state.notifications
        BamelkNotificationHelper.cancelAllSystemNotifications(repository.appContext)
        viewModelScope.launch {
            repository.preferences.markNotificationsShown(notifs.map { it.id })
            if (user != null) {
                val expiredKeys = findExpiredOwnedProperties(state, user).map { buildExpiryKey(user.id, it) }
                acknowledgeExpiredProperties(expiredKeys)
            }
            repository.markAllNotificationsAsRead(notifs)
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "خطا در خوانده شدن اعلان‌ها")
                }
        }
    }

    fun clearAllNotifications() {
        val state = uiState.value
        val user = state.currentUser
        val notifs = state.notifications
        BamelkNotificationHelper.cancelAllSystemNotifications(repository.appContext)
        viewModelScope.launch {
            repository.preferences.markNotificationsShown(notifs.map { it.id })
            if (user != null) {
                val expiredKeys = findExpiredOwnedProperties(state, user).map { buildExpiryKey(user.id, it) }
                acknowledgeExpiredProperties(expiredKeys)
            }
            repository.deleteAllNotifications(notifs)
                .onSuccess { _toastMessages.tryEmit("همه اعلان‌ها پاک شدند.") }
                .onFailure { err ->
                    _toastMessages.tryEmit(err.localizedMessage ?: "خطا در پاک کردن اعلان‌ها")
                }
        }
    }

    // --- Settings / Profile ---
    fun updateProfile(displayName: String, email: String, emailNotifications: Boolean) {
        viewModelScope.launch {
            repository.updateProfile(displayName, email, emailNotifications)
                .onSuccess { _toastMessages.tryEmit("مشخصات پروفایل ذخیره شد.") }
                .onFailure { _toastMessages.tryEmit("خطا در ذخیره پروفایل") }
        }
    }

    // --- Visibility Helpers ---
    fun getVisibleProperties(state: BamelkUiState = uiState.value): List<Property> {
        val user = state.currentUser ?: return emptyList()
        return state.properties.filter { prop ->
            if (prop.ownerId == user.id) true
            else if (prop.isPrivate) false
            else user.role == UserRole.ADMIN || user.permissions.canViewFilesOf.contains(prop.ownerId)
        }
    }

    fun getVisibleBuyers(state: BamelkUiState = uiState.value): List<Buyer> {
        val user = state.currentUser ?: return emptyList()
        return state.buyers.filter { buyer ->
            if (buyer.ownerId == user.id) true
            else if (buyer.isPrivate) false
            else user.role == UserRole.ADMIN || user.permissions.canViewFilesOf.contains(buyer.ownerId)
        }
    }

    fun getAvailableChatPartners(state: BamelkUiState = uiState.value): List<User> {
        val user = state.currentUser ?: return emptyList()
        return state.users.filter { other ->
            other.id != user.id &&
                (user.role == UserRole.ADMIN ||
                    user.permissions.canChatWith.contains(other.id))
        }
    }

    class Factory(
        private val repository: BamelkRepository,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BamelkViewModel(repository, currentUserId) as T
        }
    }
}
