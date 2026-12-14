package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class FirestoreBamelkRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    override val preferences: SessionPreferences
) : BamelkRepository {
    override val appContext: Context get() = context
    override val backendMode: BackendMode = BackendMode.FIREBASE

    @Volatile
    private var resolvedUserRole: UserRole = UserRole.CONSULTANT

    constructor(context: Context, preferences: SessionPreferences) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        preferences = preferences
    )

    private val auth: FirebaseAuth = Firebase.auth

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "omid.darkness22@gmail.com"
    }

    override suspend fun initializeUser(uid: String): Result<Unit> {
        val firebaseUser = auth.currentUser
        if (firebaseUser == null || firebaseUser.uid != uid) {
            return Result.failure(IllegalStateException("نشست کاربری گوگل معتبر نیست."))
        }
        return ensureCurrentUserBootstrapped(firebaseUser).map { role ->
            resolvedUserRole = role
        }
    }

    override fun observeSnapshot(uid: String): Flow<BamelkRemoteSnapshot> {
        val isAdmin = resolvedUserRole == UserRole.ADMIN
        val coreFlow = combine(
            observeUserProfile(uid),
            observeTeamDirectory(uid, isAdmin),
            observeProperties(uid, isAdmin),
            observeBuyers(uid, isAdmin),
            observeAppointments(uid, isAdmin)
        ) { profile, team, props, buyers, appts ->
            val allUsers = team.map { member ->
                member.toUser(if (member.userId == uid) profile else null)
            }
            val selfUser = allUsers.firstOrNull { it.id == uid } ?: profile?.let { p ->
                User(
                    id = uid,
                    name = p.displayName,
                    displayName = p.displayName,
                    email = p.email,
                    role = if (isAdmin) UserRole.ADMIN else UserRole.CONSULTANT,
                    emailNotificationsEnabled = p.emailNotificationsEnabled,
                    dismissedMatches = p.dismissedMatches
                )
            }
            BamelkRemoteSnapshot(
                currentUser = selfUser,
                users = allUsers,
                teamMembers = team,
                properties = props,
                buyers = buyers,
                appointments = appts,
                messages = emptyList(),
                buyerNotes = emptyList(),
                notifications = emptyList()
            )
        }
        return combine(
            coreFlow,
            observeMessages(uid),
            observeBuyerNotes(uid),
            observeNotifications(uid)
        ) { core, msgs, notes, notifs ->
            core.copy(
                messages = msgs,
                buyerNotes = notes,
                notifications = notifs
            )
        }
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("کاربر باید با حساب گوگل وارد شده باشد.")
    }

    private fun isValidDocId(id: String): Boolean {
        return id.isNotBlank() && id.length <= 128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
    }

    private fun computeViewerUids(
        ownerId: String,
        isPrivate: Boolean,
        allUsers: List<User>
    ): List<String> {
        if (isPrivate) return listOf(ownerId)
        val viewers = buildSet {
            add(ownerId)
            allUsers.forEach { user ->
                if (user.role == UserRole.ADMIN || user.permissions.canViewFilesOf.contains(ownerId)) {
                    add(user.id)
                }
            }
        }
        return viewers.take(200)
    }

    private fun computeVisibleToUids(
        targetUserId: String,
        allMembers: List<FirestoreTeamMember>
    ): List<String> {
        val visible = buildSet {
            add(targetUserId)
            allMembers.forEach { member ->
                if (member.role == UserRole.ADMIN.name ||
                    member.canChatWith.contains(targetUserId) ||
                    member.canViewFilesOf.contains(targetUserId)
                ) {
                    add(member.userId)
                }
            }
            val self = allMembers.firstOrNull { it.userId == targetUserId }
            self?.canChatWith?.forEach { add(it) }
            self?.canViewFilesOf?.forEach { add(it) }
        }
        return visible.take(200)
    }

    private fun <T> Flow<T>.handleFirestoreStreamError(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        trySend(auth.currentUser)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun ensureCurrentUserBootstrapped(firebaseUser: FirebaseUser): Result<UserRole> {
        val uid = firebaseUser.uid
        if (!isValidDocId(uid)) {
            return Result.failure(IllegalArgumentException("شناسه کاربری معتبر نیست."))
        }
        val email = firebaseUser.email?.trim().orEmpty()
        val isBootstrapped = email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true) && firebaseUser.isEmailVerified
        val defaultName = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            ?: email.substringBefore("@").takeIf { it.isNotBlank() }?.take(80)
            ?: "کاربر باملک"

        return try {
            if (isBootstrapped) {
                val adminRef = db.collection("admins").document(uid)
                val adminSnap = adminRef.get().await()
                if (!adminSnap.exists()) {
                    adminRef.set(
                        mapOf(
                            "userId" to uid,
                            "grantedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to defaultName,
                        "email" to email.take(150),
                        "emailNotificationsEnabled" to false,
                        "dismissedMatches" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val teamRef = db.collection("team_directory").document(uid)
            val teamSnap = teamRef.get().await()
            val resolvedRole: UserRole
            if (!teamSnap.exists()) {
                val role = if (isBootstrapped) UserRole.ADMIN else UserRole.CONSULTANT
                teamRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to defaultName,
                        "role" to role.name,
                        "canChatWith" to emptyList<String>(),
                        "canViewFilesOf" to emptyList<String>(),
                        "visibleToUids" to listOf(uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                resolvedRole = role
            } else {
                val existingRole = UserRole.fromString(teamSnap.getString("role") ?: UserRole.CONSULTANT.name)
                resolvedRole = if (isBootstrapped) UserRole.ADMIN else existingRole
            }
            Result.success(resolvedRole)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<FirestoreUserProfile?> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(FirestoreUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, OperationType.GET, path)
        )
    }

    fun observeTeamDirectory(uid: String, isAdmin: Boolean): Flow<List<FirestoreTeamMember>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val path = "team_directory"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereArrayContains("visibleToUids", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap -> snap.toObjects(FirestoreTeamMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeProperties(uid: String, isAdmin: Boolean): Flow<List<Property>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val propertiesQuery = if (isAdmin) {
            db.collection("properties")
        } else {
            db.collection("properties").whereArrayContains("viewerUids", uid)
        }
        val propertiesFlow = propertiesQuery.snapshots()
            .map { snap -> snap.toObjects(FirestoreProperty::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleFirestoreStreamError(uid, OperationType.LIST, "properties")

        val contactsFlow = db.collection("users").document(uid).collection("property_contacts")
            .snapshots()
            .map { snap ->
                snap.toObjects(FirestorePropertyContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.id }
            }
            .handleFirestoreStreamError(uid, OperationType.LIST, "users/$uid/property_contacts")

        emitAll(
            combine(propertiesFlow, contactsFlow) { list, contacts ->
                list.map { item -> item.toDomain(contacts[item.id]) }
            }
        )
    }

    fun observeBuyers(uid: String, isAdmin: Boolean): Flow<List<Buyer>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val buyersQuery = if (isAdmin) {
            db.collection("buyers")
        } else {
            db.collection("buyers").whereArrayContains("viewerUids", uid)
        }
        val buyersFlow = buyersQuery.snapshots()
            .map { snap -> snap.toObjects(FirestoreBuyer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .handleFirestoreStreamError(uid, OperationType.LIST, "buyers")

        val contactsFlow = db.collection("users").document(uid).collection("buyer_contacts")
            .snapshots()
            .map { snap ->
                snap.toObjects(FirestoreBuyerContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.id }
            }
            .handleFirestoreStreamError(uid, OperationType.LIST, "users/$uid/buyer_contacts")

        emitAll(
            combine(buyersFlow, contactsFlow) { list, contacts ->
                list.map { item -> item.toDomain(contacts[item.id]) }
            }
        )
    }

    fun observeAppointments(uid: String, isAdmin: Boolean): Flow<List<Appointment>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val query = if (isAdmin) {
            db.collection("appointments")
        } else {
            db.collection("appointments").whereEqualTo("ownerId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreAppointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .handleFirestoreStreamError(uid, OperationType.LIST, "appointments")
        )
    }

    fun observeMessages(uid: String): Flow<List<ChatMessage>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        emitAll(
            db.collection("chat_messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .handleFirestoreStreamError(uid, OperationType.LIST, "chat_messages")
        )
    }

    fun observeBuyerNotes(uid: String): Flow<List<BuyerPrivateNote>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val path = "users/$uid/buyer_notes"
        emitAll(
            db.collection("users").document(uid).collection("buyer_notes")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreBuyerNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                }
                .handleFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeNotifications(uid: String): Flow<List<AppNotification>> = flow {
        val activeUid = requireUserId()
        require(activeUid == uid)
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FirestoreNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .map { it.toDomain() }
                        .sortedByDescending { it.createdAt }
                }
                .handleFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    // --- Images ---
    override suspend fun copyImageUriToAppStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val imagesDir = File(context.filesDir, "property_images")
            if (!imagesDir.exists()) imagesDir.mkdirs()
            val fileName = "prop_${UUID.randomUUID()}.jpg"
            val destFile = File(imagesDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        }.getOrNull()
    }

    // --- Properties ---
    override suspend fun addProperty(property: Property, currentUser: User, allUsers: List<User>): Result<Unit> {
        var docPath = "properties/${property.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(property.id)) { "شناسه ملک نامعتبر است." }
            val cleanTitle = property.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "عنوان ملک الزامی است." }

            val viewers = computeViewerUids(uid, property.isPrivate, allUsers)
            val payload = buildPropertyPayload(
                property = property.copy(title = cleanTitle, ownerId = uid),
                viewerUids = viewers,
                isCreate = true
            )
            val propRef = db.collection("properties").document(property.id)
            docPath = propRef.path
            propRef.set(payload).await()

            val contactRef = db.collection("users").document(uid)
                .collection("property_contacts").document(property.id)
            contactRef.set(
                mapOf(
                    "propertyOwnerName" to (property.propertyOwnerName?.trim()?.take(100) ?: ""),
                    "propertyOwnerPhone" to (property.propertyOwnerPhone?.trim()?.take(40) ?: ""),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val senderName = currentUser.displayName.ifBlank { currentUser.name }
            val notifText = "ملک جدید \"$cleanTitle\" توسط $senderName ثبت شد."
            if (!property.isPrivate) {
                allUsers.filter { it.id != uid }.forEach { other ->
                    val canView = other.role == UserRole.ADMIN || other.permissions.canViewFilesOf.contains(uid)
                    if (canView) {
                        sendNotificationInternal(other.id, uid, notifText)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProperty(property: Property, allUsers: List<User>): Result<Unit> {
        var docPath = "properties/${property.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(property.id)) { "شناسه ملک نامعتبر است." }
            val cleanTitle = property.title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "عنوان ملک الزامی است." }

            val viewers = computeViewerUids(property.ownerId, property.isPrivate, allUsers)
            val updateMap = buildPropertyPayload(
                property = property.copy(title = cleanTitle),
                viewerUids = viewers,
                isCreate = false
            )
            val propRef = db.collection("properties").document(property.id)
            docPath = propRef.path
            propRef.update(updateMap).await()

            if (property.ownerId == uid) {
                val contactRef = db.collection("users").document(uid)
                    .collection("property_contacts").document(property.id)
                val existingContact = contactRef.get().await()
                val ownerName = property.propertyOwnerName?.trim()?.take(100) ?: ""
                val ownerPhone = property.propertyOwnerPhone?.trim()?.take(40) ?: ""
                if (existingContact.exists()) {
                    contactRef.update(
                        mapOf(
                            "propertyOwnerName" to ownerName,
                            "propertyOwnerPhone" to ownerPhone,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    contactRef.set(
                        mapOf(
                            "propertyOwnerName" to ownerName,
                            "propertyOwnerPhone" to ownerPhone,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildPropertyPayload(
        property: Property,
        viewerUids: List<String>,
        isCreate: Boolean
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "ownerId" to if (isCreate) property.ownerId else null,
            "title" to property.title.trim().take(120),
            "type" to property.type.name,
            "transactionType" to property.transactionType.name,
            "price" to property.price.coerceAtLeast(0L),
            "deposit" to property.deposit?.coerceAtLeast(0L),
            "rent" to property.rent?.coerceAtLeast(0L),
            "description" to property.description.trim().take(2000),
            "lat" to property.location?.lat,
            "lng" to property.location?.lng,
            "status" to if (isCreate) PropertyStatus.AVAILABLE.name else property.status.name,
            "images" to property.images.take(15).map { it.take(500) },
            "area" to property.area?.coerceAtLeast(0.0),
            "yearBuilt" to property.yearBuilt?.coerceIn(0, 2500),
            "address" to property.address?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "privateListing" to property.isPrivate,
            "viewerUids" to viewerUids,
            "occupancyStatus" to property.occupancyStatus?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "documentType" to property.documentType?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "heatingSystem" to property.heatingSystem?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "floorMaterial" to property.floorMaterial?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "facadeType" to property.facadeType?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "rooms" to property.rooms?.coerceIn(0, 50),
            "floor" to property.floor?.coerceIn(-5, 150),
            "unitPosition" to property.unitPosition?.trim()?.takeIf { it.isNotBlank() }?.take(60),
            "elevator" to property.elevator,
            "parking" to property.parking,
            "storage" to property.storage,
            "createdAt" to if (isCreate) FieldValue.serverTimestamp() else null,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    override suspend fun deleteProperty(propertyId: String): Result<Unit> {
        var docPath = "properties/$propertyId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(propertyId))
            val propRef = db.collection("properties").document(propertyId)
            docPath = propRef.path
            propRef.delete().await()
            runCatching {
                db.collection("users").document(uid)
                    .collection("property_contacts").document(propertyId)
                    .delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun renewProperty(propertyId: String): Result<Unit> {
        var docPath = "properties/$propertyId"
        return try {
            requireUserId()
            require(isValidDocId(propertyId))
            val propRef = db.collection("properties").document(propertyId)
            docPath = propRef.path
            propRef.update(
                mapOf(
                    "renewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Buyers ---
    override suspend fun addBuyer(buyer: Buyer, currentUser: User, allUsers: List<User>): Result<Unit> {
        var docPath = "buyers/${buyer.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(buyer.id))
            val viewers = computeViewerUids(uid, buyer.isPrivate, allUsers)
            val payload = buildBuyerPayload(buyer.copy(ownerId = uid), viewers, isCreate = true)
            val buyerRef = db.collection("buyers").document(buyer.id)
            docPath = buyerRef.path
            buyerRef.set(payload).await()

            val contactRef = db.collection("users").document(uid)
                .collection("buyer_contacts").document(buyer.id)
            contactRef.set(
                mapOf(
                    "name" to buyer.name.trim().take(100),
                    "phone" to buyer.phone.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!buyer.isPrivate) {
                val senderName = currentUser.displayName.ifBlank { currentUser.name }
                val typeStr = if (buyer.transactionType == TransactionType.SALE) "خرید" else "اجاره"
                val notifText = "متقاضی جدید ($typeStr) توسط $senderName ثبت شد."
                allUsers.filter { it.id != uid }.forEach { other ->
                    val canView = other.role == UserRole.ADMIN || other.permissions.canViewFilesOf.contains(uid)
                    if (canView) {
                        sendNotificationInternal(other.id, uid, notifText)
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateBuyer(buyer: Buyer, allUsers: List<User>): Result<Unit> {
        var docPath = "buyers/${buyer.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(buyer.id))
            val viewers = computeViewerUids(buyer.ownerId, buyer.isPrivate, allUsers)
            val updateMap = buildBuyerPayload(buyer, viewers, isCreate = false)
            val buyerRef = db.collection("buyers").document(buyer.id)
            docPath = buyerRef.path
            buyerRef.update(updateMap).await()

            if (buyer.ownerId == uid) {
                val contactRef = db.collection("users").document(uid)
                    .collection("buyer_contacts").document(buyer.id)
                val existingContact = contactRef.get().await()
                val cleanName = buyer.name.trim().take(100)
                val cleanPhone = buyer.phone.trim().take(40)
                if (existingContact.exists()) {
                    contactRef.update(
                        mapOf(
                            "name" to cleanName,
                            "phone" to cleanPhone,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    contactRef.set(
                        mapOf(
                            "name" to cleanName,
                            "phone" to cleanPhone,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun buildBuyerPayload(
        buyer: Buyer,
        viewerUids: List<String>,
        isCreate: Boolean
    ): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "ownerId" to if (isCreate) buyer.ownerId else null,
            "transactionType" to buyer.transactionType.name,
            "budget" to buyer.budget.coerceAtLeast(0L),
            "maxDeposit" to buyer.maxDeposit?.coerceAtLeast(0L),
            "maxRent" to buyer.maxRent?.coerceAtLeast(0L),
            "preferredType" to buyer.preferredType.take(4).map { it.name },
            "notes" to buyer.notes.trim().take(2000),
            "privateListing" to buyer.isPrivate,
            "divarMonitored" to buyer.divarMonitored,
            "viewerUids" to viewerUids,
            "createdAt" to if (isCreate) FieldValue.serverTimestamp() else null,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return raw.filterValues { it != null }.mapValues { it.value!! }
    }

    override suspend fun deleteBuyer(buyerId: String): Result<Unit> {
        var docPath = "buyers/$buyerId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(buyerId))
            val buyerRef = db.collection("buyers").document(buyerId)
            docPath = buyerRef.path
            buyerRef.delete().await()
            runCatching {
                db.collection("users").document(uid)
                    .collection("buyer_contacts").document(buyerId)
                    .delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun setAllBuyersDivarMonitored(myBuyers: List<Buyer>, monitored: Boolean): Result<Unit> {
        val docPath = "buyers"
        return try {
            val uid = requireUserId()
            val owned = myBuyers.filter { it.ownerId == uid }
            owned.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { buyer ->
                    batch.update(
                        db.collection("buyers").document(buyer.id),
                        mapOf(
                            "divarMonitored" to monitored,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Buyer Notes ---
    override suspend fun addBuyerNote(note: BuyerPrivateNote): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/buyer_notes/${note.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(note.id))
            require(isValidDocId(note.buyerId))
            val cleanText = note.text.trim().take(1000)
            require(cleanText.isNotEmpty())

            val noteRef = db.collection("users").document(uid)
                .collection("buyer_notes").document(note.id)
            docPath = noteRef.path
            val payload = mutableMapOf<String, Any?>(
                "buyerId" to note.buyerId,
                "userId" to uid,
                "text" to cleanText,
                "stage" to note.stage?.trim()?.takeIf { it.isNotBlank() }?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }
            noteRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteBuyerNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/buyer_notes/$noteId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(noteId))
            val noteRef = db.collection("users").document(uid)
                .collection("buyer_notes").document(noteId)
            docPath = noteRef.path
            noteRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Appointments ---
    override suspend fun addAppointment(appointment: Appointment, currentUser: User, allUsers: List<User>): Result<Unit> {
        var docPath = "appointments/${appointment.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(appointment.id))
            val apptRef = db.collection("appointments").document(appointment.id)
            docPath = apptRef.path
            apptRef.set(
                mapOf(
                    "ownerId" to uid,
                    "matchId" to appointment.matchId.take(256),
                    "buyerName" to appointment.buyerName.trim().ifBlank { "متقاضی" }.take(100),
                    "propertyTitle" to appointment.propertyTitle.trim().ifBlank { "ملک" }.take(150),
                    "date" to appointment.date.trim().take(20),
                    "time" to appointment.time.trim().take(10),
                    "notes" to appointment.notes.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            allUsers.filter { it.role == UserRole.ADMIN && it.id != uid }.forEach { admin ->
                sendNotificationInternal(
                    targetUserId = admin.id,
                    senderId = uid,
                    text = "قرار بازدید جدید برای ملک ${appointment.propertyTitle} در تاریخ ${appointment.date}"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAppointment(appointmentId: String): Result<Unit> {
        var docPath = "appointments/$appointmentId"
        return try {
            requireUserId()
            require(isValidDocId(appointmentId))
            val ref = db.collection("appointments").document(appointmentId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Chat ---
    override suspend fun sendMessage(message: ChatMessage, currentUser: User): Result<Unit> {
        var docPath = "chat_messages/${message.id}"
        return try {
            val uid = requireUserId()
            require(isValidDocId(message.id))
            require(isValidDocId(message.receiverId))
            require(message.receiverId != uid)
            val cleanText = message.text.trim().take(2000)
            require(cleanText.isNotEmpty())

            val msgRef = db.collection("chat_messages").document(message.id)
            docPath = msgRef.path
            msgRef.set(
                mapOf(
                    "senderId" to uid,
                    "receiverId" to message.receiverId,
                    "participantUids" to listOf(uid, message.receiverId),
                    "text" to cleanText,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val senderName = currentUser.displayName.ifBlank { currentUser.name }
            val preview = if (cleanText.length > 30) cleanText.take(30) + "..." else cleanText
            sendNotificationInternal(message.receiverId, uid, "پیام جدید از $senderName: $preview")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markMessagesAsRead(partnerId: String, unreadMessages: List<ChatMessage>): Result<Unit> {
        val docPath = "chat_messages"
        return try {
            val uid = requireUserId()
            val toMark = unreadMessages.filter { it.receiverId == uid && !it.read }
            toMark.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msg ->
                    batch.update(
                        db.collection("chat_messages").document(msg.id),
                        mapOf(
                            "read" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- User Profile & Matches ---
    override suspend fun updateProfile(
        displayName: String,
        email: String,
        emailNotificationsEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val cleanDisplayName = displayName.trim().ifBlank { "کاربر باملک" }.take(80)
            val cleanEmail = email.trim().take(150)
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "displayName" to cleanDisplayName,
                    "email" to cleanEmail,
                    "emailNotificationsEnabled" to emailNotificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("team_directory").document(uid).update(
                mapOf(
                    "displayName" to cleanDisplayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun dismissMatch(currentDismissed: List<String>, matchId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            val updated = (currentDismissed + matchId).distinct().takeLast(300)
            userRef.update(
                mapOf(
                    "dismissedMatches" to updated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Admin Team Management ---
    override suspend fun updateTeamMemberPermissions(
        targetUser: User,
        permissions: UserPermissions,
        allMembers: List<FirestoreTeamMember>,
        allProperties: List<Property>,
        allBuyers: List<Buyer>
    ): Result<Unit> {
        var docPath = "team_directory/${targetUser.id}"
        return try {
            requireUserId()
            val updatedMembers = allMembers.map { member ->
                if (member.userId == targetUser.id) {
                    member.copy(
                        canChatWith = permissions.canChatWith.take(100),
                        canViewFilesOf = permissions.canViewFilesOf.take(100)
                    )
                } else {
                    member
                }
            }
            val updatedUsers = updatedMembers.map { it.toUser() }

            val batchOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
            updatedMembers.forEach { member ->
                val newVisible = computeVisibleToUids(member.userId, updatedMembers)
                val ref = db.collection("team_directory").document(member.userId)
                if (member.userId == targetUser.id) {
                    batchOps.add(
                        ref to mapOf(
                            "canChatWith" to permissions.canChatWith.take(100),
                            "canViewFilesOf" to permissions.canViewFilesOf.take(100),
                            "visibleToUids" to newVisible,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (newVisible.toSet() != member.visibleToUids.toSet()) {
                    batchOps.add(
                        ref to mapOf(
                            "visibleToUids" to newVisible,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            allProperties.filter { !it.isPrivate }.forEach { prop ->
                val viewers = computeViewerUids(prop.ownerId, false, updatedUsers)
                batchOps.add(
                    db.collection("properties").document(prop.id) to mapOf(
                        "viewerUids" to viewers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            allBuyers.filter { !it.isPrivate }.forEach { buyer ->
                val viewers = computeViewerUids(buyer.ownerId, false, updatedUsers)
                batchOps.add(
                    db.collection("buyers").document(buyer.id) to mapOf(
                        "viewerUids" to viewers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batchOps.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.update(ref, map) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateTeamMemberRole(targetUser: User, newRole: UserRole): Result<Unit> {
        var docPath = "team_directory/${targetUser.id}"
        return try {
            val uid = requireUserId()
            require(targetUser.id != uid) { "امکان تغییر نقش خودتان وجود ندارد." }
            val adminRef = db.collection("admins").document(targetUser.id)
            docPath = adminRef.path
            if (newRole == UserRole.ADMIN) {
                val adminSnap = adminRef.get().await()
                if (!adminSnap.exists()) {
                    adminRef.set(
                        mapOf(
                            "userId" to targetUser.id,
                            "grantedBy" to uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val adminSnap = adminRef.get().await()
                if (adminSnap.exists()) {
                    adminRef.delete().await()
                }
            }
            val teamRef = db.collection("team_directory").document(targetUser.id)
            docPath = teamRef.path
            teamRef.update(
                mapOf(
                    "role" to newRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteConsultant(
        consultantId: String,
        adminId: String,
        consultantProperties: List<Property>,
        consultantBuyers: List<Buyer>,
        remainingUsers: List<User>
    ): Result<Unit> {
        var docPath = "team_directory/$consultantId"
        return try {
            val uid = requireUserId()
            require(uid == adminId)
            require(consultantId != adminId)

            val propUpdates = consultantProperties.map { prop ->
                val viewers = computeViewerUids(adminId, prop.isPrivate, remainingUsers)
                db.collection("properties").document(prop.id) to mapOf(
                    "ownerId" to adminId,
                    "viewerUids" to viewers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            val buyerUpdates = consultantBuyers.map { buyer ->
                val viewers = computeViewerUids(adminId, buyer.isPrivate, remainingUsers)
                db.collection("buyers").document(buyer.id) to mapOf(
                    "ownerId" to adminId,
                    "viewerUids" to viewers,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            (propUpdates + buyerUpdates).chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, map) -> batch.update(ref, map) }
                batch.commit().await()
            }

            runCatching {
                val adminRef = db.collection("admins").document(consultantId)
                if (adminRef.get().await().exists()) adminRef.delete().await()
            }
            val teamRef = db.collection("team_directory").document(consultantId)
            docPath = teamRef.path
            teamRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    private suspend fun sendNotificationInternal(
        targetUserId: String,
        senderId: String,
        text: String
    ) {
        if (!isValidDocId(targetUserId) || !isValidDocId(senderId)) return
        val notifId = UUID.randomUUID().toString()
        val notifRef = db.collection("users").document(targetUserId)
            .collection("notifications").document(notifId)
        runCatching {
            notifRef.set(
                mapOf(
                    "userId" to targetUserId,
                    "senderId" to senderId,
                    "text" to text.trim().take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }.onFailure { err ->
            if (err is CancellationException) throw err
            handleFirestoreError(err, OperationType.CREATE, notifRef.path)
        }
    }

    override suspend fun createNotificationIfMissing(
        userId: String,
        text: String,
        existing: List<AppNotification>
    ): Result<Unit> {
        var docPath = "users/$userId/notifications"
        return try {
            val uid = requireUserId()
            if (existing.any { it.userId == userId && it.text == text }) {
                return Result.success(Unit)
            }
            val notifId = UUID.randomUUID().toString()
            val notifRef = db.collection("users").document(userId)
                .collection("notifications").document(notifId)
            docPath = notifRef.path
            notifRef.set(
                mapOf(
                    "userId" to userId,
                    "senderId" to uid,
                    "text" to text.trim().take(500),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markNotificationAsRead(notificationId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauth"}/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(isValidDocId(notificationId))
            val ref = db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun markAllNotificationsAsRead(notifications: List<AppNotification>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauth"
        val docPath = "users/$uid/notifications"
        return try {
            val activeUid = requireUserId()
            val unread = notifications.filter { it.userId == activeUid && !it.read }
            unread.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { n ->
                    batch.update(
                        db.collection("users").document(activeUid).collection("notifications").document(n.id),
                        mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAllNotifications(notifications: List<AppNotification>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauth"
        val docPath = "users/$uid/notifications"
        return try {
            val activeUid = requireUserId()
            val owned = notifications.filter { it.userId == activeUid }
            owned.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { n ->
                    batch.delete(
                        db.collection("users").document(activeUid).collection("notifications").document(n.id)
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
