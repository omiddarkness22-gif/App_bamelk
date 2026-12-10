package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.Appointment
import com.example.data.Buyer
import com.example.data.BuyerPrivateNote
import com.example.data.ChatMessage
import com.example.data.FirestoreBamelkRepository
import com.example.data.FirestoreTeamMember
import com.example.data.FirestoreUserProfile
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.User
import com.example.data.UserPermissions
import com.example.data.UserRole
import com.example.notifications.BamelkNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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
    val selectedConsultantFilterId: String? = null,
    val streamError: String? = null
)

private data class CoreStreams(
    val profile: FirestoreUserProfile?,
    val teamMembers: List<FirestoreTeamMember>,
    val properties: List<Property>,
    val buyers: List<Buyer>,
    val appointments: List<Appointment>
)

private data class AuxStreams(
    val messages: List<ChatMessage>,
    val buyerNotes: List<BuyerPrivateNote>,
    val notifications: List<AppNotification>,
    val hasCompletedTour: Boolean,
    val divarBotActive: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class BamelkViewModel(
    private val repository: FirestoreBamelkRepository,
    val currentUserId: String
) : ViewModel() {

    private val selectedConsultantFilterId = MutableStateFlow<String?>(null)
    private val bootstrapState = MutableStateFlow<Result<UserRole>?>(null)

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
                    val isAdmin = bootResult.getOrNull() == UserRole.ADMIN
                    val coreFlow = combine(
                        repository.observeUserProfile(currentUserId),
                        repository.observeTeamDirectory(currentUserId, isAdmin),
                        repository.observeProperties(currentUserId, isAdmin),
                        repository.observeBuyers(currentUserId, isAdmin),
                        repository.observeAppointments(currentUserId, isAdmin)
                    ) { profile, team, props, buyers, appts ->
                        CoreStreams(profile, team, props, buyers, appts)
                    }

                    val auxFlow = combine(
                        repository.observeMessages(currentUserId),
                        repository.observeBuyerNotes(currentUserId),
                        repository.observeNotifications(currentUserId),
                        repository.preferences.hasCompletedTour,
                        repository.preferences.divarBotActive
                    ) { msgs, notes, notifs, tourDone, divarActive ->
                        AuxStreams(msgs, notes, notifs, tourDone, divarActive)
                    }

                    combine(
                        coreFlow,
                        auxFlow,
                        selectedConsultantFilterId,
                        repository.preferences.biometricLockEnabled,
                        repository.preferences.hasPromptedBiometric
                    ) { core, aux, filterId, biometricEnabled, biometricPrompted ->
                        val allUsers = core.teamMembers.map { member ->
                            member.toUser(if (member.userId == currentUserId) core.profile else null)
                        }
                        val selfUser = allUsers.firstOrNull { it.id == currentUserId } ?: core.profile?.let { p ->
                            User(
                                id = currentUserId,
                                name = p.displayName,
                                displayName = p.displayName,
                                email = p.email,
                                role = if (isAdmin) UserRole.ADMIN else UserRole.CONSULTANT,
                                emailNotificationsEnabled = p.emailNotificationsEnabled,
                                dismissedMatches = p.dismissedMatches
                            )
                        }
                        BamelkUiState(
                            isInitialized = true,
                            currentUser = selfUser,
                            users = allUsers,
                            teamMembers = core.teamMembers,
                            properties = core.properties,
                            buyers = core.buyers,
                            appointments = core.appointments,
                            messages = aux.messages,
                            buyerNotes = aux.buyerNotes,
                            notifications = aux.notifications,
                            hasCompletedTour = aux.hasCompletedTour,
                            divarBotActive = aux.divarBotActive,
                            biometricLockEnabled = biometricEnabled,
                            hasPromptedBiometric = biometricPrompted,
                            selectedConsultantFilterId = filterId,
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
                val thirtyDaysMillis = 30L * 24L * 60L * 60L * 1000L
                val now = System.currentTimeMillis()
                state.properties
                    .filter {
                        it.ownerId == user.id &&
                            it.status == PropertyStatus.AVAILABLE &&
                            (now - it.createdAt) >= thirtyDaysMillis
                    }
                    .forEach { prop ->
                        val msg = "فایل ملک \"${prop.title}\" به پایان مهلت ۳۰ روزه رسیده است. لطفاً تمدید یا حذف کنید."
                        repository.createNotificationIfMissing(user.id, msg, state.notifications)
                    }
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

    fun bootstrapCurrentUser() {
        val firebaseUser = Firebase.auth.currentUser
        if (firebaseUser == null || firebaseUser.uid != currentUserId) {
            bootstrapState.value = Result.failure(IllegalStateException("نشست کاربری معتبر نیست."))
            return
        }
        viewModelScope.launch {
            bootstrapState.value = null
            bootstrapState.value = repository.ensureCurrentUserBootstrapped(firebaseUser)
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
            repository.markMessagesAsRead(unreadFromPartner)
        }
    }

    // --- Notifications ---
    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(id)
        }
    }

    fun markAllNotificationsRead() {
        val notifs = uiState.value.notifications
        viewModelScope.launch {
            repository.markAllNotificationsAsRead(notifs)
        }
    }

    fun clearAllNotifications() {
        val notifs = uiState.value.notifications
        viewModelScope.launch {
            repository.deleteAllNotifications(notifs)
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
        private val repository: FirestoreBamelkRepository,
        private val currentUserId: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BamelkViewModel(repository, currentUserId) as T
        }
    }
}
