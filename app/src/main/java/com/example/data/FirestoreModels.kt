package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val emailNotificationsEnabled: Boolean = false,
    val dismissedMatches: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreTeamMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val role: String = UserRole.CONSULTANT.name,
    val canChatWith: List<String> = emptyList(),
    val canViewFilesOf: List<String> = emptyList(),
    val visibleToUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUser(profile: FirestoreUserProfile? = null): User = User(
        id = userId.ifBlank { id },
        name = displayName,
        displayName = displayName,
        email = profile?.email ?: "",
        role = UserRole.fromString(role),
        emailNotificationsEnabled = profile?.emailNotificationsEnabled ?: false,
        permissions = UserPermissions(
            canChatWith = canChatWith,
            canViewFilesOf = canViewFilesOf
        ),
        dismissedMatches = profile?.dismissedMatches ?: emptyList(),
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestorePropertyContact(
    @DocumentId val id: String = "",
    val propertyOwnerName: String = "",
    val propertyOwnerPhone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreBuyerContact(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreProperty(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val type: String = PropertyType.APARTMENT.name,
    val transactionType: String = TransactionType.SALE.name,
    val price: Long = 0L,
    val deposit: Long? = null,
    val rent: Long? = null,
    val description: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val status: String = PropertyStatus.AVAILABLE.name,
    val images: List<String> = emptyList(),
    val area: Double? = null,
    val yearBuilt: Int? = null,
    val address: String? = null,
    val privateListing: Boolean = false,
    val viewerUids: List<String> = emptyList(),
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
    val storage: Boolean = false,
    val renewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(contact: FirestorePropertyContact?): Property {
        val location = if (lat != null && lng != null) PropertyLocation(lat, lng) else null
        val effectiveCreatedAt = (renewedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis()
        return Property(
            id = id,
            title = title,
            type = PropertyType.fromString(type),
            transactionType = TransactionType.fromString(transactionType),
            price = price,
            deposit = deposit,
            rent = rent,
            description = description,
            location = location,
            ownerId = ownerId,
            createdAt = effectiveCreatedAt,
            status = PropertyStatus.fromString(status),
            images = images,
            area = area,
            yearBuilt = yearBuilt,
            address = address,
            isPrivate = privateListing,
            propertyOwnerName = contact?.propertyOwnerName?.takeIf { it.isNotBlank() },
            propertyOwnerPhone = contact?.propertyOwnerPhone?.takeIf { it.isNotBlank() },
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
}

@Keep
@IgnoreExtraProperties
data class FirestoreBuyer(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val transactionType: String = TransactionType.SALE.name,
    val budget: Long = 0L,
    val maxDeposit: Long? = null,
    val maxRent: Long? = null,
    val preferredType: List<String> = emptyList(),
    val notes: String = "",
    val privateListing: Boolean = false,
    val divarMonitored: Boolean = false,
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(contact: FirestoreBuyerContact?): Buyer = Buyer(
        id = id,
        name = contact?.name ?: "",
        phone = contact?.phone ?: "",
        transactionType = TransactionType.fromString(transactionType),
        budget = budget,
        maxDeposit = maxDeposit,
        maxRent = maxRent,
        preferredType = preferredType.map { PropertyType.fromString(it) },
        notes = notes,
        ownerId = ownerId,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        isPrivate = privateListing,
        divarMonitored = divarMonitored
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreBuyerNote(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val userId: String = "",
    val text: String = "",
    val stage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): BuyerPrivateNote = BuyerPrivateNote(
        id = id,
        buyerId = buyerId,
        userId = userId,
        text = text,
        stage = stage,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreAppointment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val matchId: String = "",
    val buyerName: String = "",
    val propertyTitle: String = "",
    val date: String = "",
    val time: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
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
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        senderId = senderId,
        receiverId = receiverId,
        text = text,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        read = read
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderId: String = "",
    val text: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): AppNotification = AppNotification(
        id = id,
        userId = userId,
        text = text,
        read = read,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}
