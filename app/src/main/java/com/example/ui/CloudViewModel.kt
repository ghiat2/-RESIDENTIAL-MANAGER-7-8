package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.*
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModel(
    private val repo: CloudSyncRepository,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "CloudVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private val _selectedCloudRoomId = MutableStateFlow("room_general")
    private val _isSyncing = MutableStateFlow(false)
    private val _cloudMessage = MutableStateFlow<String?>(null)

    val selectedCloudRoomId: StateFlow<String> = _selectedCloudRoomId.asStateFlow()
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()
    val cloudMessage: StateFlow<String?> = _cloudMessage.asStateFlow()

    val isCloudAdmin: StateFlow<Boolean> = repo.observeIsCloudAdmin(currentUserId)
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing admin flag", firestoreError ?: error)
            emit(repo.isBootstrappedAdminSession())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = repo.isBootstrappedAdminSession()
        )

    val latestSnapshot: StateFlow<CloudUiState<CloudBackupSnapshot?>> = repo.observeLatestSnapshot(currentUserId)
        .map<CloudBackupSnapshot?, CloudUiState<CloudBackupSnapshot?>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing snapshot", root)
            emit(CloudUiState.Error(root.message ?: "Failed to load cloud backup"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val cloudRooms: StateFlow<CloudUiState<List<CloudChatRoom>>> = isCloudAdmin
        .flatMapLatest { admin ->
            repo.observeChatRooms(currentUserId, admin)
        }
        .map<List<CloudChatRoom>, CloudUiState<List<CloudChatRoom>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing chat rooms", root)
            emit(CloudUiState.Error(root.message ?: "Failed to load chat rooms"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val cloudMessages: StateFlow<CloudUiState<List<CloudChatMessage>>> = combine(
        _selectedCloudRoomId,
        isCloudAdmin
    ) { roomId, admin -> roomId to admin }
        .flatMapLatest { (roomId, admin) ->
            repo.observeRoomMessages(roomId, currentUserId, admin)
        }
        .map<List<CloudChatMessage>, CloudUiState<List<CloudChatMessage>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing chat messages", root)
            emit(CloudUiState.Error(root.message ?: "Failed to load messages"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val cloudAnnouncements: StateFlow<CloudUiState<List<CloudAnnouncement>>> = isCloudAdmin
        .flatMapLatest { admin ->
            repo.observeAnnouncements(currentUserId, admin)
        }
        .map<List<CloudAnnouncement>, CloudUiState<List<CloudAnnouncement>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing announcements", root)
            emit(CloudUiState.Error(root.message ?: "Failed to load announcements"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val cloudUpgradeRequests: StateFlow<CloudUiState<List<CloudUpgradeRequest>>> = isCloudAdmin
        .flatMapLatest { admin ->
            repo.observeUpgradeRequests(currentUserId, admin)
        }
        .map<List<CloudUpgradeRequest>, CloudUiState<List<CloudUpgradeRequest>>> { CloudUiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing upgrade requests", root)
            emit(CloudUiState.Error(root.message ?: "Failed to load upgrade requests"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    init {
        viewModelScope.launch {
            repo.ensureUserProfile()
            repo.ensureDefaultCommunityRoom()
        }
    }

    fun selectCloudRoom(roomId: String) {
        _selectedCloudRoomId.value = roomId
    }

    fun clearCloudMessage() {
        _cloudMessage.value = null
    }

    fun syncSnapshotToCloud(
        buildingsCount: Int,
        residentsCount: Int,
        contributionsCount: Int,
        payloadJson: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = repo.uploadBackupSnapshot(
                buildingsCount = buildingsCount.toLong(),
                residentsCount = residentsCount.toLong(),
                contributionsCount = contributionsCount.toLong(),
                payloadJson = payloadJson
            )
            _isSyncing.value = false
            res.onSuccess {
                _cloudMessage.value = "تمت مزامنة البيانات مع السحابة"
                onComplete(true)
            }.onFailure { err ->
                _cloudMessage.value = err.localizedMessage ?: "تعذرت المزامنة مع السحابة"
                onComplete(false)
            }
        }
    }

    fun createCloudRoom(
        nameAr: String,
        nameEn: String,
        roomType: String,
        buildingNumber: Int? = null,
        floorNumber: Int? = null
    ) {
        viewModelScope.launch {
            val res = repo.createChatRoom(
                nameAr = nameAr,
                nameEn = nameEn,
                roomType = roomType,
                buildingNumber = buildingNumber,
                floorNumber = floorNumber,
                includeCommunityAll = isCloudAdmin.value
            )
            res.onSuccess { newId ->
                _selectedCloudRoomId.value = newId
            }.onFailure { err ->
                _cloudMessage.value = err.localizedMessage ?: "تعذر إنشاء غرفة النقاش السحابية"
            }
        }
    }

    fun sendCloudMessage(roomId: String, senderName: String, content: String, roomMembers: List<String>) {
        viewModelScope.launch {
            val res = repo.sendMessage(roomId, senderName, content, roomMembers)
            res.onFailure { err ->
                _cloudMessage.value = err.localizedMessage ?: "تعذر إرسال الرسالة"
            }
        }
    }

    fun togglePinCloudMessage(roomId: String, msgId: String, nextPinned: Boolean) {
        viewModelScope.launch {
            repo.togglePinMessage(roomId, msgId, nextPinned)
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    fun reportCloudMessage(roomId: String, msgId: String) {
        viewModelScope.launch {
            repo.reportMessage(roomId, msgId)
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    fun deleteCloudMessage(roomId: String, msgId: String) {
        viewModelScope.launch {
            repo.deleteMessage(roomId, msgId)
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    fun publishCloudAnnouncement(
        authorName: String,
        targetType: String,
        title: String,
        content: String,
        publishDate: String
    ) {
        viewModelScope.launch {
            repo.publishAnnouncement(
                authorName = authorName,
                targetType = targetType,
                title = title,
                content = content,
                publishDate = publishDate,
                broadcastToAll = isCloudAdmin.value
            ).onFailure { err ->
                _cloudMessage.value = err.localizedMessage ?: "تعذر نشر الإعلان السحابي"
            }
        }
    }

    fun deleteCloudAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repo.deleteAnnouncement(announcementId)
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    fun submitCloudUpgradeRequest(residentName: String, phone: String, reason: String) {
        viewModelScope.launch {
            repo.submitUpgradeRequest(residentName, phone, reason)
                .onFailure { err ->
                    _cloudMessage.value = err.localizedMessage ?: "تعذر إرسال الطلب السحابي"
                }
        }
    }

    fun reviewCloudUpgradeRequest(requestId: String, targetUserId: String, approve: Boolean) {
        viewModelScope.launch {
            repo.reviewUpgradeRequest(requestId, targetUserId, if (approve) "approved" else "rejected")
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    fun revokeCloudUpgradeRequest(requestId: String, targetUserId: String) {
        viewModelScope.launch {
            repo.reviewUpgradeRequest(requestId, targetUserId, "revoked")
                .onFailure { err -> _cloudMessage.value = err.localizedMessage }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }
}
