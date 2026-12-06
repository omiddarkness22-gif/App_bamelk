package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val jsonCodec = Json { ignoreUnknownKeys = true }

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val displayName: String,
    val email: String,
    val role: String,
    val passwordHash: String,
    val emailNotificationsEnabled: Boolean = false,
    val canChatWithJson: String = "[]",
    val canViewFilesOfJson: String = "[]",
    val dismissedMatchesJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): User = User(
        id = id,
        name = name,
        displayName = displayName,
        email = email,
        role = UserRole.fromString(role),
        emailNotificationsEnabled = emailNotificationsEnabled,
        permissions = UserPermissions(
            canChatWith = runCatching { jsonCodec.decodeFromString<List<String>>(canChatWithJson) }.getOrDefault(emptyList()),
            canViewFilesOf = runCatching { jsonCodec.decodeFromString<List<String>>(canViewFilesOfJson) }.getOrDefault(emptyList())
        ),
        dismissedMatches = runCatching { jsonCodec.decodeFromString<List<String>>(dismissedMatchesJson) }.getOrDefault(emptyList()),
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(user: User, passwordHash: String): UserEntity = UserEntity(
            id = user.id,
            name = user.name,
            displayName = user.displayName,
            email = user.email,
            role = user.role.name,
            passwordHash = passwordHash,
            emailNotificationsEnabled = user.emailNotificationsEnabled,
            canChatWithJson = jsonCodec.encodeToString(user.permissions.canChatWith),
            canViewFilesOfJson = jsonCodec.encodeToString(user.permissions.canViewFilesOf),
            dismissedMatchesJson = jsonCodec.encodeToString(user.dismissedMatches),
            createdAt = user.createdAt
        )
    }
}

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String,
    val transactionType: String,
    val price: Long,
    val deposit: Long? = null,
    val rent: Long? = null,
    val description: String = "",
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = PropertyStatus.AVAILABLE.name,
    val imagesJson: String = "[]",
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
        location = if (locationLat != null && locationLng != null) PropertyLocation(locationLat, locationLng) else null,
        ownerId = ownerId,
        createdAt = createdAt,
        status = PropertyStatus.fromString(status),
        images = runCatching { jsonCodec.decodeFromString<List<String>>(imagesJson) }.getOrDefault(emptyList()),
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

    companion object {
        fun fromDomain(property: Property): PropertyEntity = PropertyEntity(
            id = property.id,
            title = property.title,
            type = property.type.name,
            transactionType = property.transactionType.name,
            price = property.price,
            deposit = property.deposit,
            rent = property.rent,
            description = property.description,
            locationLat = property.location?.lat,
            locationLng = property.location?.lng,
            ownerId = property.ownerId,
            createdAt = property.createdAt,
            status = property.status.name,
            imagesJson = jsonCodec.encodeToString(property.images),
            area = property.area,
            yearBuilt = property.yearBuilt,
            address = property.address,
            isPrivate = property.isPrivate,
            propertyOwnerName = property.propertyOwnerName,
            propertyOwnerPhone = property.propertyOwnerPhone,
            occupancyStatus = property.occupancyStatus,
            documentType = property.documentType,
            heatingSystem = property.heatingSystem,
            floorMaterial = property.floorMaterial,
            facadeType = property.facadeType,
            rooms = property.rooms,
            floor = property.floor,
            unitPosition = property.unitPosition,
            elevator = property.elevator,
            parking = property.parking,
            storage = property.storage
        )
    }
}

@Entity(tableName = "buyers")
data class BuyerEntity(
    @PrimaryKey val id: String,
    val name: String = "",
    val phone: String = "",
    val transactionType: String,
    val budget: Long = 0L,
    val maxDeposit: Long? = null,
    val maxRent: Long? = null,
    val preferredTypesJson: String = "[]",
    val notes: String = "",
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis(),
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
        preferredType = runCatching {
            jsonCodec.decodeFromString<List<String>>(preferredTypesJson).map { PropertyType.fromString(it) }
        }.getOrDefault(emptyList()),
        notes = notes,
        ownerId = ownerId,
        createdAt = createdAt,
        isPrivate = isPrivate,
        divarMonitored = divarMonitored
    )

    companion object {
        fun fromDomain(buyer: Buyer): BuyerEntity = BuyerEntity(
            id = buyer.id,
            name = buyer.name,
            phone = buyer.phone,
            transactionType = buyer.transactionType.name,
            budget = buyer.budget,
            maxDeposit = buyer.maxDeposit,
            maxRent = buyer.maxRent,
            preferredTypesJson = jsonCodec.encodeToString(buyer.preferredType.map { it.name }),
            notes = buyer.notes,
            ownerId = buyer.ownerId,
            createdAt = buyer.createdAt,
            isPrivate = buyer.isPrivate,
            divarMonitored = buyer.divarMonitored
        )
    }
}

@Entity(tableName = "appointments")
data class AppointmentEntity(
    @PrimaryKey val id: String,
    val matchId: String,
    val buyerName: String,
    val propertyTitle: String,
    val date: String,
    val time: String,
    val notes: String = "",
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis()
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
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(a: Appointment): AppointmentEntity = AppointmentEntity(
            id = a.id,
            matchId = a.matchId,
            buyerName = a.buyerName,
            propertyTitle = a.propertyTitle,
            date = a.date,
            time = a.time,
            notes = a.notes,
            ownerId = a.ownerId,
            createdAt = a.createdAt
        )
    }
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val read: Boolean = false
) {
    fun toDomain(): ChatMessage = ChatMessage(id, senderId, receiverId, text, createdAt, read)

    companion object {
        fun fromDomain(m: ChatMessage): ChatMessageEntity =
            ChatMessageEntity(m.id, m.senderId, m.receiverId, m.text, m.createdAt, m.read)
    }
}

@Entity(tableName = "buyer_private_notes")
data class BuyerPrivateNoteEntity(
    @PrimaryKey val id: String,
    val buyerId: String,
    val userId: String,
    val text: String,
    val stage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): BuyerPrivateNote = BuyerPrivateNote(id, buyerId, userId, text, stage, createdAt)

    companion object {
        fun fromDomain(n: BuyerPrivateNote): BuyerPrivateNoteEntity =
            BuyerPrivateNoteEntity(n.id, n.buyerId, n.userId, n.text, n.stage, n.createdAt)
    }
}

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val text: String,
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): AppNotification = AppNotification(id, userId, text, read, createdAt)

    companion object {
        fun fromDomain(n: AppNotification): NotificationEntity =
            NotificationEntity(n.id, n.userId, n.text, n.read, n.createdAt)
    }
}
