package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

@Serializable
data class CfHealthResponse(
    val ok: Boolean = false,
    val service: String = "",
    val databaseConnected: Boolean = false,
    val schemaReady: Boolean = false,
    val authSecretConfigured: Boolean = false,
    val message: String = ""
)

@Serializable
data class CfErrorResponse(
    val error: String = ""
)

@Serializable
data class CfLocationDto(
    val lat: Double,
    val lng: Double
)

@Serializable
data class CfUserDto(
    val id: String,
    val name: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = "CONSULTANT",
    val emailNotificationsEnabled: Boolean = false,
    val permissions: UserPermissions = UserPermissions(),
    val dismissedMatches: List<String> = emptyList(),
    val createdAt: Long = 0L
) {
    fun toDomain(): User = User(
        id = id,
        name = name.ifBlank { displayName },
        displayName = displayName.ifBlank { name },
        email = email,
        role = UserRole.fromString(role),
        emailNotificationsEnabled = emailNotificationsEnabled,
        permissions = permissions,
        dismissedMatches = dismissedMatches,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis()
    )
}

@Serializable
data class CfPropertyDto(
    val id: String,
    val title: String,
    val type: String = PropertyType.APARTMENT.name,
    val transactionType: String = TransactionType.SALE.name,
    val price: Long = 0L,
    val deposit: Long? = null,
    val rent: Long? = null,
    val description: String = "",
    val location: CfLocationDto? = null,
    val ownerId: String = "",
    val createdAt: Long = 0L,
    val status: String = PropertyStatus.AVAILABLE.name,
    val images: List<String> = emptyList(),
    val area: Double? = null,
    val yearBuilt: Int? = null,
    val address: String? = null,
    val isPrivate: Boolean = false,
    val propertyOwnerName: String? = null,
    val propertyOwnerPhone: String? = null,
    val occupancyStatus: String? = null,
    val documentType: String? = null,
    val heatingSystem: String? = null,
    val floorMaterial: String? = null,
    val facadeType: String? = null,
    val rooms: Int? = null,
    val floor: Int? = null,
    val unitPosition: String? = null,
    val elevator: Boolean = false,
    val parking: Boolean = false,
    val storage: Boolean = false
) {
    fun toDomain(): Property = Property(
        id = id,
        title = title,
        type = PropertyType.fromString(type),
        transactionType = TransactionType.fromString(transactionType),
        price = price,
        deposit = deposit,
        rent = rent,
        description = description,
        location = location?.let { PropertyLocation(it.lat, it.lng) },
        ownerId = ownerId,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis(),
        status = PropertyStatus.fromString(status),
        images = images,
        area = area,
        yearBuilt = yearBuilt,
        address = address,
        isPrivate = isPrivate,
        propertyOwnerName = propertyOwnerName,
        propertyOwnerPhone = propertyOwnerPhone,
        occupancyStatus = occupancyStatus,
        documentType = documentType,
        heatingSystem = heatingSystem,
        floorMaterial = floorMaterial,
        facadeType = facadeType,
        rooms = rooms,
        floor = floor,
        unitPosition = unitPosition,
        elevator = elevator,
        parking = parking,
        storage = storage
    )
}

@Serializable
data class CfBuyerDto(
    val id: String,
    val name: String = "",
    val phone: String = "",
    val transactionType: String = TransactionType.SALE.name,
    val budget: Long = 0L,
    val maxDeposit: Long? = null,
    val maxRent: Long? = null,
    val preferredType: List<String> = emptyList(),
    val notes: String = "",
    val ownerId: String = "",
    val createdAt: Long = 0L,
    val isPrivate: Boolean = false,
    val divarMonitored: Boolean = false
) {
    fun toDomain(): Buyer = Buyer(
        id = id,
        name = name,
        phone = phone,
        transactionType = TransactionType.fromString(transactionType),
        budget = budget,
        maxDeposit = maxDeposit,
        maxRent = maxRent,
        preferredType = preferredType.map { PropertyType.fromString(it) },
        notes = notes,
        ownerId = ownerId,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis(),
        isPrivate = isPrivate,
        divarMonitored = divarMonitored
    )
}

@Serializable
data class CfAppointmentDto(
    val id: String,
    val matchId: String = "",
    val buyerName: String = "",
    val propertyTitle: String = "",
    val date: String = "",
    val time: String = "",
    val notes: String = "",
    val ownerId: String = "",
    val createdAt: Long = 0L
) {
    fun toDomain(): Appointment = Appointment(
        id = id,
        matchId = matchId,
        buyerName = buyerName,
        propertyTitle = propertyTitle,
        date = date,
        time = time,
        notes = notes,
        ownerId = ownerId,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis()
    )
}

@Serializable
data class CfChatMessageDto(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val createdAt: Long = 0L,
    val read: Boolean = false
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        senderId = senderId,
        receiverId = receiverId,
        text = text,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis(),
        read = read
    )
}

@Serializable
data class CfBuyerNoteDto(
    val id: String,
    val buyerId: String,
    val userId: String,
    val text: String,
    val stage: String? = null,
    val createdAt: Long = 0L
) {
    fun toDomain(): BuyerPrivateNote = BuyerPrivateNote(
        id = id,
        buyerId = buyerId,
        userId = userId,
        text = text,
        stage = stage,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis()
    )
}

@Serializable
data class CfNotificationDto(
    val id: String,
    val userId: String,
    val text: String,
    val read: Boolean = false,
    val createdAt: Long = 0L
) {
    fun toDomain(): AppNotification = AppNotification(
        id = id,
        userId = userId,
        text = text,
        read = read,
        createdAt = if (createdAt > 0L) createdAt else System.currentTimeMillis()
    )
}

@Serializable
data class CfAuthResponse(
    val token: String,
    val user: CfUserDto
)

@Serializable
data class CfSyncResponse(
    val currentUser: CfUserDto,
    val users: List<CfUserDto> = emptyList(),
    val properties: List<CfPropertyDto> = emptyList(),
    val buyers: List<CfBuyerDto> = emptyList(),
    val appointments: List<CfAppointmentDto> = emptyList(),
    val messages: List<CfChatMessageDto> = emptyList(),
    val buyerNotes: List<CfBuyerNoteDto> = emptyList(),
    val notifications: List<CfNotificationDto> = emptyList()
)

@Serializable
data class CfUnreadNotificationsResponse(
    val notifications: List<CfNotificationDto> = emptyList()
)

@Serializable
private data class CfLoginRequest(val username: String, val password: String)

@Serializable
private data class CfRegisterRequest(
    val username: String,
    val password: String,
    val displayName: String,
    val email: String = ""
)

@Serializable
private data class CfDivarMonitoredRequest(val monitored: Boolean)

@Serializable
private data class CfMarkReadRequest(val senderId: String)

@Serializable
private data class CfProfileRequest(
    val displayName: String,
    val email: String,
    val emailNotificationsEnabled: Boolean
)

@Serializable
private data class CfDismissMatchRequest(val matchId: String)

@Serializable
private data class CfRoleRequest(val role: String)

@Serializable
private data class CfEnsureNotifRequest(val text: String)

class CloudflareApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

object CloudflareApiClient {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun normalizeHttpsBaseUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("لطفاً آدرس سرور کلادفلر را وارد کنید (مثلاً https://api.yourdomain.com)."))
        }
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val uri = runCatching { URI(withScheme) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("فرمت آدرس سرور معتبر نیست."))
        if (!uri.scheme.equals("https", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("برای امنیت اطلاعات، آدرس سرور کلادفلر باید با https:// شروع شود."))
        }
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || !host.contains('.')) {
            return Result.failure(IllegalArgumentException("نام دامنه سرور معتبر نیست."))
        }
        return Result.success("https://$host" + (if (uri.port > 0 && uri.port != 443) ":${uri.port}" else "") + uri.rawPath.trimEnd('/'))
    }

    private suspend fun executeRaw(
        baseUrl: String,
        path: String,
        method: String,
        token: String? = null,
        jsonBody: String? = null
    ): String = withContext(Dispatchers.IO) {
        val cleanBase = normalizeHttpsBaseUrl(baseUrl).getOrThrow()
        val fullUrl = "$cleanBase$path"
        val builder = Request.Builder()
            .url(fullUrl)
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> if (jsonBody != null) builder.delete(jsonBody.toRequestBody(jsonMediaType)) else builder.delete()
            "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(jsonMediaType))
            "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(jsonMediaType))
            else -> builder.method(method, jsonBody?.toRequestBody(jsonMediaType))
        }
        try {
            httpClient.newCall(builder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val parsedErr = runCatching { json.decodeFromString<CfErrorResponse>(bodyStr).error }.getOrNull()
                    val msg = parsedErr?.takeIf { it.isNotBlank() }
                        ?: when (response.code) {
                            401 -> "نشست کاربری منقضی شده یا نامعتبر است. لطفاً مجدداً وارد شوید."
                            403 -> "دسترسی غیرمجاز برای این عملیات."
                            404 -> "آدرس API روی سرور یافت نشد. از صحیح بودن آدرس Worker مطمئن شوید."
                            else -> "خطای سرور کلادفلر (کد ${response.code})"
                        }
                    throw CloudflareApiException(response.code, msg)
                }
                bodyStr
            }
        } catch (e: CloudflareApiException) {
            throw e
        } catch (e: IOException) {
            throw IOException("اتصال به سرور کلادفلر برقرار نشد. اینترنت و آدرس دامنه را بررسی کنید.", e)
        }
    }

    suspend fun checkHealth(baseUrl: String): Result<CfHealthResponse> = runCatching {
        val raw = executeRaw(baseUrl, "/api/health", "GET")
        json.decodeFromString<CfHealthResponse>(raw)
    }

    suspend fun login(baseUrl: String, username: String, password: String): Result<CfAuthResponse> = runCatching {
        val payload = json.encodeToString(CfLoginRequest(username.trim(), password))
        val raw = executeRaw(baseUrl, "/api/auth/login", "POST", jsonBody = payload)
        json.decodeFromString<CfAuthResponse>(raw)
    }

    suspend fun register(
        baseUrl: String,
        username: String,
        password: String,
        displayName: String,
        email: String = ""
    ): Result<CfAuthResponse> = runCatching {
        val payload = json.encodeToString(
            CfRegisterRequest(
                username = username.trim(),
                password = password,
                displayName = displayName.trim().ifBlank { username.trim() },
                email = email.trim()
            )
        )
        val raw = executeRaw(baseUrl, "/api/auth/register", "POST", jsonBody = payload)
        json.decodeFromString<CfAuthResponse>(raw)
    }

    suspend fun sync(baseUrl: String, token: String): Result<CfSyncResponse> = runCatching {
        val raw = executeRaw(baseUrl, "/api/sync", "GET", token = token)
        json.decodeFromString<CfSyncResponse>(raw)
    }

    suspend fun fetchUnreadNotifications(baseUrl: String, token: String): Result<List<AppNotification>> = runCatching {
        val raw = executeRaw(baseUrl, "/api/notifications/unread", "GET", token = token)
        json.decodeFromString<CfUnreadNotificationsResponse>(raw).notifications.map { it.toDomain() }
    }

    suspend fun createProperty(baseUrl: String, token: String, property: Property): Result<Unit> = runCatching {
        val dto = property.toCfDto()
        executeRaw(baseUrl, "/api/properties", "POST", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun updateProperty(baseUrl: String, token: String, property: Property): Result<Unit> = runCatching {
        val dto = property.toCfDto()
        executeRaw(baseUrl, "/api/properties/${property.id}", "PUT", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun deleteProperty(baseUrl: String, token: String, propertyId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/properties/$propertyId", "DELETE", token = token)
    }

    suspend fun renewProperty(baseUrl: String, token: String, propertyId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/properties/$propertyId/renew", "POST", token = token)
    }

    suspend fun createBuyer(baseUrl: String, token: String, buyer: Buyer): Result<Unit> = runCatching {
        val dto = buyer.toCfDto()
        executeRaw(baseUrl, "/api/buyers", "POST", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun updateBuyer(baseUrl: String, token: String, buyer: Buyer): Result<Unit> = runCatching {
        val dto = buyer.toCfDto()
        executeRaw(baseUrl, "/api/buyers/${buyer.id}", "PUT", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun deleteBuyer(baseUrl: String, token: String, buyerId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/buyers/$buyerId", "DELETE", token = token)
    }

    suspend fun setAllBuyersDivarMonitored(baseUrl: String, token: String, monitored: Boolean): Result<Unit> = runCatching {
        val body = json.encodeToString(CfDivarMonitoredRequest(monitored))
        executeRaw(baseUrl, "/api/buyers/divar-monitored", "POST", token = token, jsonBody = body)
    }

    suspend fun createBuyerNote(baseUrl: String, token: String, note: BuyerPrivateNote): Result<Unit> = runCatching {
        val dto = CfBuyerNoteDto(
            id = note.id,
            buyerId = note.buyerId,
            userId = note.userId,
            text = note.text,
            stage = note.stage,
            createdAt = note.createdAt
        )
        executeRaw(baseUrl, "/api/buyer-notes", "POST", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun deleteBuyerNote(baseUrl: String, token: String, noteId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/buyer-notes/$noteId", "DELETE", token = token)
    }

    suspend fun createAppointment(baseUrl: String, token: String, appointment: Appointment): Result<Unit> = runCatching {
        val dto = CfAppointmentDto(
            id = appointment.id,
            matchId = appointment.matchId,
            buyerName = appointment.buyerName,
            propertyTitle = appointment.propertyTitle,
            date = appointment.date,
            time = appointment.time,
            notes = appointment.notes,
            ownerId = appointment.ownerId,
            createdAt = appointment.createdAt
        )
        executeRaw(baseUrl, "/api/appointments", "POST", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun deleteAppointment(baseUrl: String, token: String, appointmentId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/appointments/$appointmentId", "DELETE", token = token)
    }

    suspend fun sendMessage(baseUrl: String, token: String, message: ChatMessage): Result<Unit> = runCatching {
        val dto = CfChatMessageDto(
            id = message.id,
            senderId = message.senderId,
            receiverId = message.receiverId,
            text = message.text,
            createdAt = message.createdAt,
            read = false
        )
        executeRaw(baseUrl, "/api/messages", "POST", token = token, jsonBody = json.encodeToString(dto))
    }

    suspend fun markMessagesRead(baseUrl: String, token: String, senderId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/messages/mark-read", "POST", token = token, jsonBody = json.encodeToString(CfMarkReadRequest(senderId)))
    }

    suspend fun updateProfile(
        baseUrl: String,
        token: String,
        displayName: String,
        email: String,
        emailNotificationsEnabled: Boolean
    ): Result<Unit> = runCatching {
        val body = json.encodeToString(CfProfileRequest(displayName, email, emailNotificationsEnabled))
        executeRaw(baseUrl, "/api/profile", "PUT", token = token, jsonBody = body)
    }

    suspend fun dismissMatch(baseUrl: String, token: String, matchId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/matches/dismiss", "POST", token = token, jsonBody = json.encodeToString(CfDismissMatchRequest(matchId)))
    }

    suspend fun updateUserPermissions(
        baseUrl: String,
        token: String,
        targetUserId: String,
        permissions: UserPermissions
    ): Result<Unit> = runCatching {
        executeRaw(
            baseUrl,
            "/api/admin/users/$targetUserId/permissions",
            "PUT",
            token = token,
            jsonBody = json.encodeToString(permissions)
        )
    }

    suspend fun updateUserRole(baseUrl: String, token: String, targetUserId: String, newRole: UserRole): Result<Unit> = runCatching {
        executeRaw(
            baseUrl,
            "/api/admin/users/$targetUserId/role",
            "PUT",
            token = token,
            jsonBody = json.encodeToString(CfRoleRequest(newRole.name))
        )
    }

    suspend fun deleteConsultant(baseUrl: String, token: String, consultantId: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/admin/users/$consultantId", "DELETE", token = token)
    }

    suspend fun ensureNotification(baseUrl: String, token: String, text: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/notifications/ensure", "POST", token = token, jsonBody = json.encodeToString(CfEnsureNotifRequest(text)))
    }

    suspend fun markNotificationRead(baseUrl: String, token: String, notificationId: String): Result<Unit> = runCatching {
        val encodedId = android.net.Uri.encode(notificationId)
        executeRaw(baseUrl, "/api/notifications/$encodedId/read", "POST", token = token)
    }

    suspend fun markAllNotificationsRead(baseUrl: String, token: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/notifications/read-all", "POST", token = token)
    }

    suspend fun deleteAllNotifications(baseUrl: String, token: String): Result<Unit> = runCatching {
        executeRaw(baseUrl, "/api/notifications", "DELETE", token = token)
    }

    private fun Property.toCfDto(): CfPropertyDto = CfPropertyDto(
        id = id,
        title = title,
        type = type.labelFa,
        transactionType = transactionType.labelFa,
        price = price,
        deposit = deposit,
        rent = rent,
        description = description,
        location = location?.let { CfLocationDto(it.lat, it.lng) },
        ownerId = ownerId,
        createdAt = createdAt,
        status = status.name,
        images = images,
        area = area,
        yearBuilt = yearBuilt,
        address = address,
        isPrivate = isPrivate,
        propertyOwnerName = propertyOwnerName,
        propertyOwnerPhone = propertyOwnerPhone,
        occupancyStatus = occupancyStatus,
        documentType = documentType,
        heatingSystem = heatingSystem,
        floorMaterial = floorMaterial,
        facadeType = facadeType,
        rooms = rooms,
        floor = floor,
        unitPosition = unitPosition,
        elevator = elevator,
        parking = parking,
        storage = storage
    )

    private fun Buyer.toCfDto(): CfBuyerDto = CfBuyerDto(
        id = id,
        name = name,
        phone = phone,
        transactionType = transactionType.labelFa,
        budget = budget,
        maxDeposit = maxDeposit,
        maxRent = maxRent,
        preferredType = preferredType.map { it.labelFa },
        notes = notes,
        ownerId = ownerId,
        createdAt = createdAt,
        isPrivate = isPrivate,
        divarMonitored = divarMonitored
    )
}
