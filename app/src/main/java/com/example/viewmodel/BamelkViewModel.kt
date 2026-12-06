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
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.User
import com.example.data.UserPermissions
import com.example.data.UserRole
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class BamelkUiState(
    val isInitialized: Boolean = false,
    val needsSetup: Boolean = false,
    val currentUser: User? = null,
    val users: List<User> = emptyList(),
    val properties: List<Property> = emptyList(),
    val buyers: List<Buyer> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val buyerNotes: List<BuyerPrivateNote> = emptyList(),
    val notifications: List<AppNotification> = emptyList(),
    val isDarkMode: Boolean = false,
    val hasCompletedTour: Boolean = false,
    val divarBotActive: Boolean = true,
    val selectedConsultantFilterId: String? = null,
    val authError: String? = null,
    val isAuthLoading: Boolean = false
)

private data class BaseCollections(
    val users: List<User>,
    val properties: List<Property>,
    val buyers: List<Buyer>,
    val appointments: List<Appointment>,
    val messages: List<ChatMessage>
)

private data class PrefsAndAux(
    val buyerNotes: List<BuyerPrivateNote>,
    val notifications: List<AppNotification>,
    val loggedInUserId: String?,
    val isDarkMode: Boolean,
    val hasCompletedTour: Boolean,
    val divarBotActive: Boolean
)

class BamelkViewModel(
    private val repository: BamelkRepository
) : ViewModel() {

    private val selectedConsultantFilterId = MutableStateFlow<String?>(null)
    private val authError = MutableStateFlow<String?>(null)
    private val isAuthLoading = MutableStateFlow(false)

    private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessages = _toastMessages.asSharedFlow()

    private val baseCollections = combine(
        repository.users,
        repository.properties,
        repository.buyers,
        repository.appointments,
        repository.messages
    ) { users, properties, buyers, appointments, messages ->
        BaseCollections(users, properties, buyers, appointments, messages)
    }

    private val prefsAndAux = combine(
        repository.buyerNotes,
        repository.notifications,
        repository.preferences.loggedInUserId,
        repository.preferences.isDarkMode,
        repository.preferences.hasCompletedTour,
        repository.preferences.divarBotActive
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        PrefsAndAux(
            buyerNotes = values[0] as List<BuyerPrivateNote>,
            notifications = values[1] as List<AppNotification>,
            loggedInUserId = values[2] as String?,
            isDarkMode = (values[3] as Boolean?) ?: false,
            hasCompletedTour = values[4] as Boolean,
            divarBotActive = values[5] as Boolean
        )
    }

    val uiState: StateFlow<BamelkUiState> = combine(
        baseCollections,
        prefsAndAux,
        selectedConsultantFilterId,
        authError,
        isAuthLoading
    ) { base, aux, filterId, error, loading ->
        val currentUser = aux.loggedInUserId?.let { id ->
            base.users.firstOrNull { it.id == id }
        }
        BamelkUiState(
            isInitialized = true,
            needsSetup = base.users.isEmpty(),
            currentUser = currentUser,
            users = base.users,
            properties = base.properties,
            buyers = base.buyers,
            appointments = base.appointments,
            messages = base.messages,
            buyerNotes = aux.buyerNotes,
            notifications = aux.notifications,
            isDarkMode = aux.isDarkMode,
            hasCompletedTour = aux.hasCompletedTour,
            divarBotActive = aux.divarBotActive,
            selectedConsultantFilterId = filterId,
            authError = error,
            isAuthLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BamelkUiState()
    )

    init {
        viewModelScope.launch {
            combine(
                uiState
            ) { states ->
                states[0]
            }.collect { state ->
                val user = state.currentUser ?: return@collect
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
            }
        }
    }

    fun showToast(message: String) {
        _toastMessages.tryEmit(message)
    }

    fun clearAuthError() {
        authError.value = null
    }

    fun registerFirstAdmin(
        username: String,
        email: String,
        displayName: String,
        password: String
    ) {
        viewModelScope.launch {
            isAuthLoading.value = true
            authError.value = null
            val res = repository.registerFirstAdmin(username, email, displayName, password)
            res.onSuccess { user ->
                repository.preferences.setLoggedInUserId(user.id)
                _toastMessages.tryEmit("حساب مدیر کل با موفقیت ایجاد شد.")
            }.onFailure { err ->
                authError.value = err.message ?: "خطا در ثبت‌نام اولیه"
            }
            isAuthLoading.value = false
        }
    }

    fun login(identifier: String, password: String) {
        viewModelScope.launch {
            isAuthLoading.value = true
            authError.value = null
            val res = repository.login(identifier, password)
            res.onFailure { err ->
                authError.value = err.message ?: "خطا در ورود"
            }
            isAuthLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            selectedConsultantFilterId.value = null
            repository.logout()
        }
    }

    fun setConsultantFilter(consultantId: String?) {
        selectedConsultantFilterId.value = consultantId
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setDarkMode(enabled)
        }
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

    // --- Properties ---
    suspend fun importImagesFromPicker(uris: List<Uri>): List<String> {
        return uris.mapNotNull { uri -> repository.copyImageUriToAppStorage(uri) }
    }

    fun saveProperty(property: Property, isNew: Boolean) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            if (isNew) {
                repository.addProperty(property, user, state.users)
                _toastMessages.tryEmit("ملک جدید با موفقیت ثبت شد.")
            } else {
                repository.updateProperty(property)
                _toastMessages.tryEmit("اطلاعات ملک بروزرسانی شد.")
            }
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
            _toastMessages.tryEmit("فایل ملک حذف شد.")
        }
    }

    fun renewProperty(propertyId: String) {
        viewModelScope.launch {
            repository.renewProperty(propertyId)
            _toastMessages.tryEmit("مهلت فایل ملک برای ۳۰ روز دیگر تمدید شد.")
        }
    }

    fun updatePropertyStatus(property: Property, status: PropertyStatus) {
        viewModelScope.launch {
            repository.updateProperty(property.copy(status = status))
            _toastMessages.tryEmit("وضعیت ملک به «${status.labelFa}» تغییر یافت.")
        }
    }

    // --- Buyers & Notes ---
    fun saveBuyer(buyer: Buyer, isNew: Boolean) {
        val state = uiState.value
        val user = state.currentUser ?: return
        viewModelScope.launch {
            if (isNew) {
                repository.addBuyer(buyer, user, state.users)
                _toastMessages.tryEmit("متقاضی جدید با موفقیت ثبت شد.")
            } else {
                repository.updateBuyer(buyer)
                _toastMessages.tryEmit("اطلاعات متقاضی بروزرسانی شد.")
            }
        }
    }

    fun deleteBuyer(buyerId: String) {
        viewModelScope.launch {
            repository.deleteBuyer(buyerId)
            _toastMessages.tryEmit("متقاضی حذف شد.")
        }
    }

    fun toggleBuyerDivarMonitored(buyer: Buyer, monitored: Boolean) {
        viewModelScope.launch {
            repository.updateBuyer(buyer.copy(divarMonitored = monitored))
        }
    }

    fun setAllMyBuyersDivarMonitored(monitored: Boolean) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.setAllBuyersDivarMonitored(user.id, monitored)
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
            )
            _toastMessages.tryEmit("یادداشت خصوصی ثبت شد.")
        }
    }

    fun deleteBuyerNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteBuyerNote(noteId)
            _toastMessages.tryEmit("یادداشت حذف شد.")
        }
    }

    // --- Matches & Appointments ---
    fun dismissMatch(matchId: String) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.dismissMatch(user.id, matchId)
            _toastMessages.tryEmit("تطابق از لیست پنهان شد.")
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
            )
            _toastMessages.tryEmit("قرار بازدید با موفقیت ثبت شد.")
        }
    }

    fun cancelAppointment(appointmentId: String) {
        viewModelScope.launch {
            repository.deleteAppointment(appointmentId)
            _toastMessages.tryEmit("قرار بازدید لغو شد.")
        }
    }

    // --- Consultants & Permissions ---
    fun addConsultant(
        username: String,
        email: String,
        displayName: String,
        password: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.addConsultant(username, email, displayName, password)
            res.onSuccess {
                _toastMessages.tryEmit("مشاور جدید اضافه شد.")
                onResult(Result.success(Unit))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun updateUserPermissions(targetUser: User, permissions: UserPermissions) {
        viewModelScope.launch {
            repository.updateUser(targetUser.copy(permissions = permissions))
            _toastMessages.tryEmit("دسترسی‌های ${targetUser.displayName.ifBlank { targetUser.name }} بروزرسانی شد.")
        }
    }

    fun deleteConsultant(consultantId: String) {
        val admin = uiState.value.currentUser ?: return
        if (admin.role != UserRole.ADMIN) return
        viewModelScope.launch {
            repository.deleteConsultant(consultantId, admin.id)
            _toastMessages.tryEmit("مشاور حذف شد و فایل‌های او به مدیر منتقل گردید.")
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
            )
        }
    }

    fun markChatRead(partnerId: String) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.markMessagesAsRead(partnerId, user.id)
        }
    }

    // --- Notifications ---
    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(id)
        }
    }

    fun markAllNotificationsRead() {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.markAllNotificationsAsRead(user.id)
        }
    }

    fun clearAllNotifications() {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.deleteAllNotifications(user.id)
        }
    }

    // --- Settings / Profile ---
    fun updateProfile(displayName: String, email: String, emailNotifications: Boolean) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.updateUser(
                user.copy(
                    displayName = displayName.trim().ifBlank { user.name },
                    email = email.trim().ifBlank { user.email },
                    emailNotificationsEnabled = emailNotifications
                )
            )
            _toastMessages.tryEmit("مشخصات پروفایل ذخیره شد.")
        }
    }

    fun changePassword(oldPass: String, newPass: String, onResult: (Result<Unit>) -> Unit) {
        val user = uiState.value.currentUser ?: return
        viewModelScope.launch {
            val res = repository.updateUserPassword(user.id, oldPass, newPass)
            if (res.isSuccess) {
                _toastMessages.tryEmit("رمز عبور با موفقیت تغییر یافت.")
            }
            onResult(res)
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
                    user.permissions.canChatWith.contains(other.id) ||
                    other.role == UserRole.ADMIN && user.permissions.canChatWith.contains(other.id))
        }
    }

    class Factory(private val repository: BamelkRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BamelkViewModel(repository) as T
        }
    }
}
