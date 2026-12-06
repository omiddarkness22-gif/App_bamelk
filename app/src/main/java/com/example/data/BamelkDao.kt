package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BamelkDao {
    // --- Users ---
    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE LOWER(name) = LOWER(:identifier) OR LOWER(email) = LOWER(:identifier) LIMIT 1")
    suspend fun findUserByIdentifier(identifier: String): UserEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun getUserCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUserById(userId: String)

    // --- Properties ---
    @Query("SELECT * FROM properties ORDER BY createdAt DESC")
    fun observeProperties(): Flow<List<PropertyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProperty(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :propertyId")
    suspend fun deletePropertyById(propertyId: String)

    @Query("UPDATE properties SET createdAt = :newTimestamp WHERE id = :propertyId")
    suspend fun renewProperty(propertyId: String, newTimestamp: Long)

    @Query("UPDATE properties SET ownerId = :newOwnerId WHERE ownerId = :oldOwnerId")
    suspend fun transferPropertiesOwner(oldOwnerId: String, newOwnerId: String)

    // --- Buyers ---
    @Query("SELECT * FROM buyers ORDER BY createdAt DESC")
    fun observeBuyers(): Flow<List<BuyerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuyer(buyer: BuyerEntity)

    @Query("DELETE FROM buyers WHERE id = :buyerId")
    suspend fun deleteBuyerById(buyerId: String)

    @Query("UPDATE buyers SET ownerId = :newOwnerId WHERE ownerId = :oldOwnerId")
    suspend fun transferBuyersOwner(oldOwnerId: String, newOwnerId: String)

    @Query("UPDATE buyers SET divarMonitored = :monitored WHERE ownerId = :ownerId")
    suspend fun setAllBuyersDivarMonitored(ownerId: String, monitored: Boolean)

    // --- Appointments ---
    @Query("SELECT * FROM appointments ORDER BY date ASC, time ASC")
    fun observeAppointments(): Flow<List<AppointmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppointment(appointment: AppointmentEntity)

    @Query("DELETE FROM appointments WHERE id = :appointmentId")
    suspend fun deleteAppointmentById(appointmentId: String)

    // --- Messages ---
    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    fun observeMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET read = 1 WHERE senderId = :partnerId AND receiverId = :currentUserId AND read = 0")
    suspend fun markMessagesAsRead(partnerId: String, currentUserId: String)

    // --- Buyer Private Notes ---
    @Query("SELECT * FROM buyer_private_notes ORDER BY createdAt DESC")
    fun observeBuyerNotes(): Flow<List<BuyerPrivateNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuyerNote(note: BuyerPrivateNoteEntity)

    @Query("DELETE FROM buyer_private_notes WHERE id = :noteId")
    suspend fun deleteBuyerNoteById(noteId: String)

    // --- Notifications ---
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("UPDATE notifications SET read = 1 WHERE id = :notificationId")
    suspend fun markNotificationAsRead(notificationId: String)

    @Query("UPDATE notifications SET read = 1 WHERE userId = :userId")
    suspend fun markAllNotificationsAsRead(userId: String)

    @Query("DELETE FROM notifications WHERE userId = :userId")
    suspend fun deleteAllNotificationsForUser(userId: String)
}
