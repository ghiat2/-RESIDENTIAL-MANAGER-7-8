package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val SUPER_ADMIN_EMAIL = "abdellatifghiat77@gmail.com"
const val COMMUNITY_AUDIENCE_TOKEN = "ALL"

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun isBootstrappedAdminSession(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
    }

    fun observeIsCloudAdmin(userId: String): Flow<Boolean> = flow {
        if (userId.isBlank()) {
            emit(false)
            return@flow
        }
        if (isBootstrappedAdminSession()) {
            emit(true)
            return@flow
        }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot -> snapshot.exists() || isBootstrappedAdminSession() }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    emit(isBootstrappedAdminSession())
                }
        )
    }

    fun observeLatestSnapshot(userId: String): Flow<CloudBackupSnapshot?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId/snapshots/latest"
        emitAll(
            db.collection("users").document(userId)
                .collection("snapshots").document("latest")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(CloudBackupSnapshot::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeChatRooms(userId: String, isAdmin: Boolean): Flow<List<CloudChatRoom>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chat_rooms"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereArrayContainsAny("memberUids", listOf(userId, COMMUNITY_AUDIENCE_TOKEN))
        }
        emitAll(
            query.snapshots()
                .map { qs ->
                    qs.toObjects(CloudChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRoomMessages(roomId: String, userId: String, isAdmin: Boolean): Flow<List<CloudChatMessage>> = flow {
        if (userId.isBlank() || roomId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "chat_rooms/$roomId/messages"
        val col = db.collection("chat_rooms").document(roomId).collection("messages")
        val query = if (isAdmin) {
            col
        } else {
            col.whereArrayContainsAny("memberUids", listOf(userId, COMMUNITY_AUDIENCE_TOKEN))
        }
        emitAll(
            query.snapshots()
                .map { qs ->
                    qs.toObjects(CloudChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAnnouncements(userId: String, isAdmin: Boolean): Flow<List<CloudAnnouncement>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "announcements"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereArrayContainsAny("audienceUids", listOf(userId, COMMUNITY_AUDIENCE_TOKEN))
        }
        emitAll(
            query.snapshots()
                .map { qs ->
                    qs.toObjects(CloudAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUpgradeRequests(userId: String, isAdmin: Boolean): Flow<List<CloudUpgradeRequest>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "upgrade_requests"
        val query = if (isAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("userId", userId)
        }
        emitAll(
            query.snapshots()
                .map { qs ->
                    qs.toObjects(CloudUpgradeRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val verifiedUid = requireUserId()
            val user = auth.currentUser
            val displayName = (user?.displayName?.takeIf { it.isNotBlank() } ?: user?.email?.substringBefore('@') ?: "Resident").take(120)
            val email = user?.email?.takeIf { it.isNotBlank() }?.take(200)
            val docRef = db.collection("users").document(verifiedUid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to verifiedUid,
                    "displayName" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email != null) payload["email"] = email
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to displayName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email != null) updates["email"] = email
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultCommunityRoom(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val roomRef = db.collection("chat_rooms").document("room_general")
        return try {
            val existing = try {
                roomRef.get().await()
            } catch (_: Exception) {
                null
            }
            if (existing == null || !existing.exists()) {
                val isAdmin = isBootstrappedAdminSession()
                if (isAdmin) {
                    val payload = mapOf(
                        "nameAr" to "النقاش العام",
                        "nameEn" to "General Chat",
                        "roomType" to "general",
                        "createdBy" to uid,
                        "memberUids" to listOf(COMMUNITY_AUDIENCE_TOKEN, uid),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    roomRef.set(payload).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, roomRef.path)
            Result.failure(e)
        }
    }

    suspend fun uploadBackupSnapshot(
        buildingsCount: Long,
        residentsCount: Long,
        contributionsCount: Long,
        payloadJson: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/snapshots/latest"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("snapshots").document("latest")
            docPath = docRef.path
            val boundedJson = if (payloadJson.length > 495_000) payloadJson.take(495_000) else payloadJson
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "buildingsCount" to buildingsCount.coerceAtLeast(0L),
                        "residentsCount" to residentsCount.coerceAtLeast(0L),
                        "contributionsCount" to contributionsCount.coerceAtLeast(0L),
                        "payloadJson" to boundedJson,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "buildingsCount" to buildingsCount.coerceAtLeast(0L),
                        "residentsCount" to residentsCount.coerceAtLeast(0L),
                        "contributionsCount" to contributionsCount.coerceAtLeast(0L),
                        "payloadJson" to boundedJson,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createChatRoom(
        nameAr: String,
        nameEn: String,
        roomType: String,
        buildingNumber: Int? = null,
        floorNumber: Int? = null,
        includeCommunityAll: Boolean = false
    ): Result<String> {
        var docPath = "chat_rooms"
        return try {
            val uid = requireUserId()
            val safeType = if (roomType in listOf("general", "building", "floor")) roomType else "general"
            val docRef = db.collection("chat_rooms").document()
            docPath = docRef.path
            val members = if (includeCommunityAll) listOf(COMMUNITY_AUDIENCE_TOKEN, uid) else listOf(uid)
            val payload = mutableMapOf<String, Any>(
                "nameAr" to nameAr.trim().take(160).ifEmpty { "غرفة نقاش" },
                "nameEn" to nameEn.trim().take(160).ifEmpty { "Chat Room" },
                "roomType" to safeType,
                "createdBy" to uid,
                "memberUids" to members,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (buildingNumber != null) payload["buildingNumber"] = buildingNumber.toLong()
            if (floorNumber != null) payload["floorNumber"] = floorNumber.toLong()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        roomId: String,
        senderName: String,
        content: String,
        roomMembers: List<String>
    ): Result<Unit> {
        var docPath = "chat_rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            require(roomId.isNotBlank()) { "Room ID is required" }
            val trimmed = content.trim()
            require(trimmed.isNotEmpty()) { "Message content cannot be blank" }
            val docRef = db.collection("chat_rooms").document(roomId)
                .collection("messages").document()
            docPath = docRef.path
            val effectiveMembers = (roomMembers + uid).distinct().take(200)
            docRef.set(
                mapOf(
                    "roomId" to roomId,
                    "senderId" to uid,
                    "senderName" to senderName.trim().take(120).ifEmpty { "Resident" },
                    "content" to trimmed.take(2000),
                    "pinned" to false,
                    "reported" to false,
                    "memberUids" to effectiveMembers,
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

    suspend fun togglePinMessage(roomId: String, messageId: String, nextPinned: Boolean): Result<Unit> {
        val docPath = "chat_rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            require(roomId.isNotBlank() && messageId.isNotBlank())
            db.collection("chat_rooms").document(roomId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "pinned" to nextPinned,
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

    suspend fun reportMessage(roomId: String, messageId: String): Result<Unit> {
        val docPath = "chat_rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            require(roomId.isNotBlank() && messageId.isNotBlank())
            db.collection("chat_rooms").document(roomId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "reported" to true,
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

    suspend fun deleteMessage(roomId: String, messageId: String): Result<Unit> {
        val docPath = "chat_rooms/$roomId/messages/$messageId"
        return try {
            requireUserId()
            require(roomId.isNotBlank() && messageId.isNotBlank())
            db.collection("chat_rooms").document(roomId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun publishAnnouncement(
        authorName: String,
        targetType: String,
        title: String,
        content: String,
        publishDate: String,
        broadcastToAll: Boolean
    ): Result<Unit> {
        var docPath = "announcements"
        return try {
            val uid = requireUserId()
            val safeTarget = if (targetType in listOf("all", "group", "building", "floor")) targetType else "all"
            val docRef = db.collection("announcements").document()
            docPath = docRef.path
            val audience = if (broadcastToAll) listOf(COMMUNITY_AUDIENCE_TOKEN, uid) else listOf(uid)
            docRef.set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to authorName.trim().take(120).ifEmpty { "Admin" },
                    "targetType" to safeTarget,
                    "title" to title.trim().take(200),
                    "content" to content.trim().take(4000),
                    "publishDate" to publishDate.trim().take(30).ifEmpty { "2026-12-08" },
                    "audienceUids" to audience,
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

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val docPath = "announcements/$announcementId"
        return try {
            requireUserId()
            require(announcementId.isNotBlank())
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitUpgradeRequest(
        residentName: String,
        phone: String,
        reason: String
    ): Result<Unit> {
        var docPath = "upgrade_requests"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 3) { "Reason must be at least 3 characters" }
            val docRef = db.collection("upgrade_requests").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "residentName" to residentName.trim().take(160).ifEmpty { "Resident" },
                    "phone" to phone.trim().take(40),
                    "reason" to reason.trim().take(1000),
                    "status" to "pending",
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

    suspend fun reviewUpgradeRequest(
        requestId: String,
        targetUserId: String,
        newStatus: String
    ): Result<Unit> {
        val reqPath = "upgrade_requests/$requestId"
        return try {
            val adminUid = requireUserId()
            require(newStatus in listOf("approved", "rejected", "revoked"))
            db.collection("upgrade_requests").document(requestId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            if (targetUserId.isNotBlank()) {
                val adminRef = db.collection("admins").document(targetUserId)
                if (newStatus == "approved") {
                    adminRef.set(
                        mapOf(
                            "userId" to targetUserId,
                            "grantedBy" to adminUid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else if (newStatus == "revoked") {
                    adminRef.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
}
