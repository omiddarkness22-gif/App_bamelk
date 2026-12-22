package com.example.data

import kotlinx.serialization.Serializable

enum class UserRole(val labelFa: String) {
    ADMIN("مدیر کل"),
    CONSULTANT("مشاور");

    companion object {
        fun fromString(value: String): UserRole {
            val clean = value.trim()
            return entries.firstOrNull {
                it.name.equals(clean, ignoreCase = true) || it.labelFa == clean
            } ?: CONSULTANT
        }
    }
}

enum class PropertyType(val labelFa: String) {
    VILLA("ویلایی"),
    APARTMENT("آپارتمان"),
    LAND("زمین"),
    SHOP("مغازه");

    companion object {
        fun fromString(value: String): PropertyType {
            val clean = value.trim()
            val lower = clean.lowercase()
            return when {
                lower == "villa" || clean.contains("ویلا") -> VILLA
                lower == "land" || clean.contains("زمین") || clean.contains("باغ") -> LAND
                lower == "shop" || clean.contains("مغازه") || clean.contains("تجاری") -> SHOP
                lower == "apartment" || clean.contains("آپارتمان") -> APARTMENT
                else -> entries.firstOrNull {
                    it.name.equals(clean, ignoreCase = true) || it.labelFa == clean
                } ?: APARTMENT
            }
        }
    }
}

enum class TransactionType(val labelFa: String) {
    SALE("فروش"),
    RENT("اجاره");

    companion object {
        fun fromString(value: String): TransactionType {
            val clean = value.trim()
            val lower = clean.lowercase()
            return when {
                lower == "rent" || lower == "lease" ||
                    clean.contains("اجاره") || clean.contains("رهن") -> RENT
                lower == "sale" || lower == "buy" ||
                    clean.contains("فروش") || clean.contains("خرید") -> SALE
                else -> entries.firstOrNull {
                    it.name.equals(clean, ignoreCase = true) || it.labelFa == clean
                } ?: SALE
            }
        }
    }
}

enum class PropertyStatus(val labelFa: String) {
    AVAILABLE("موجود"),
    SOLD("فروخته شد"),
    RENTED("اجاره رفته");

    companion object {
        fun fromString(value: String): PropertyStatus {
            val clean = value.trim()
            val lower = clean.lowercase()
            return when {
                lower == "sold" || clean.contains("فروخته") -> SOLD
                lower == "rented" || clean.contains("اجاره رفته") -> RENTED
                lower == "available" || clean.contains("موجود") -> AVAILABLE
                else -> entries.firstOrNull {
                    it.name.equals(clean, ignoreCase = true) || it.labelFa == clean
                } ?: AVAILABLE
            }
        }
    }
}

@Serializable
data class UserPermissions(
    val canChatWith: List<String> = emptyList(),
    val canViewFilesOf: List<String> = emptyList()
)

data class PropertyLocation(
    val lat: Double,
    val lng: Double
)

data class User(
    val id: String,
    val name: String,
    val displayName: String,
    val email: String,
    val role: UserRole,
    val emailNotificationsEnabled: Boolean = false,
    val permissions: UserPermissions = UserPermissions(),
    val dismissedMatches: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class Property(
    val id: String,
    val title: String,
    val type: PropertyType,
    val transactionType: TransactionType,
    val price: Long,
    val deposit: Long? = null,
    val rent: Long? = null,
    val description: String = "",
    val location: PropertyLocation? = null,
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val status: PropertyStatus = PropertyStatus.AVAILABLE,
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
)

data class Buyer(
    val id: String,
    val name: String = "",
    val phone: String = "",
    val transactionType: TransactionType,
    val budget: Long = 0L,
    val maxDeposit: Long? = null,
    val maxRent: Long? = null,
    val preferredType: List<PropertyType> = emptyList(),
    val notes: String = "",
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isPrivate: Boolean = false,
    val divarMonitored: Boolean = false
)

data class MatchResult(
    val id: String,
    val buyer: Buyer,
    val property: Property,
    val matchPercentage: Int,
    val matchReasons: List<String>
)

data class Appointment(
    val id: String,
    val matchId: String,
    val buyerName: String,
    val propertyTitle: String,
    val date: String,
    val time: String,
    val notes: String = "",
    val ownerId: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class ChatMessage(
    val id: String,
    val senderId: String,
    val receiverId: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
    val read: Boolean = false
)

data class BuyerPrivateNote(
    val id: String,
    val buyerId: String,
    val userId: String,
    val text: String,
    val stage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class AppNotification(
    val id: String,
    val userId: String,
    val text: String,
    val read: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
