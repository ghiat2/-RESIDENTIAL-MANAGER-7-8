package com.example.ui

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.ResidentialRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DashboardMetrics(
    val groupsCount: Int = 2,
    val buildingsCount: Int = 0,
    val floorsCount: Int = 0,
    val apartmentsCount: Int = 0,
    val residentsCount: Int = 0,
    val totalDue: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalRemaining: Double = 0.0,
    val performanceRate: Int = 0
)

data class AppUiState(
    val prefs: UserPreferences = UserPreferences(),
    val isOnline: Boolean = false,
    val groups: List<GroupEntity> = emptyList(),
    val buildings: List<BuildingEntity> = emptyList(),
    val floors: List<FloorEntity> = emptyList(),
    val apartments: List<ApartmentEntity> = emptyList(),
    val residents: List<ResidentEntity> = emptyList(),
    val contributions: List<ContributionEntity> = emptyList(),
    val announcements: List<AnnouncementEntity> = emptyList(),
    val chatRooms: List<ChatRoomEntity> = emptyList(),
    val messages: List<ChatMessageEntity> = emptyList(),
    val upgradeRequests: List<AdminUpgradeRequestEntity> = emptyList(),
    val syncQueue: List<SyncQueueEntity> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val selectedGroupId: Long? = null,
    val selectedBuildingId: Long? = null,
    val selectedFloorId: Long? = null,
    val selectedApartmentId: Long? = null,
    val selectedResidentId: Long? = null,
    val snackbarMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repository = ResidentialRepository(db.residentialDao())
    private val preferencesManager = PreferencesManager(application)

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity(application))
    private val _selectedGroupId = MutableStateFlow<Long?>(null)
    private val _selectedBuildingId = MutableStateFlow<Long?>(null)
    private val _selectedFloorId = MutableStateFlow<Long?>(null)
    private val _selectedApartmentId = MutableStateFlow<Long?>(null)
    private val _selectedResidentId = MutableStateFlow<Long?>(null)
    private val _snackbar = MutableStateFlow<String?>(null)

    private val selectionFlow = combine(
        _selectedGroupId,
        _selectedBuildingId,
        _selectedFloorId,
        _selectedApartmentId,
        _selectedResidentId
    ) { g, b, f, a, r -> listOf(g, b, f, a, r) }

    private val coreDataFlow = combine(
        repository.groups,
        repository.buildings,
        repository.floors,
        repository.apartments,
        repository.residents
    ) { groups, buildings, floors, apartments, residents ->
        CoreTuple(groups, buildings, floors, apartments, residents)
    }

    private val secondaryDataFlow = combine(
        repository.contributions,
        repository.announcements,
        repository.chatRooms,
        repository.messages,
        repository.upgradeRequests
    ) { contributions, announcements, rooms, messages, reqs ->
        SecondaryTuple(contributions, announcements, rooms, messages, reqs)
    }

    val uiState: StateFlow<AppUiState> = combine(
        preferencesManager.preferencesFlow,
        _isOnline,
        coreDataFlow,
        secondaryDataFlow,
        combine(repository.syncQueue, selectionFlow, _snackbar) { q, sel, msg -> Triple(q, sel, msg) }
    ) { prefs, online, core, sec, extra ->
        val isAdmin = prefs.isAdminUnlocked
        val visibleContributions = if (isAdmin) {
            sec.contributions
        } else {
            val activeResId = prefs.activeResidentId
            if (activeResId == null) emptyList() else sec.contributions.filter { it.residentId == activeResId }
        }
        val totalDue = visibleContributions.sumOf { it.amountDue }
        val totalCollected = visibleContributions.sumOf { it.amountPaid }
        val totalRemaining = (totalDue - totalCollected).coerceAtLeast(0.0)
        val perfRate = if (totalDue > 0) ((totalCollected / totalDue) * 100.0).toInt().coerceIn(0, 100) else 0

        val metrics = DashboardMetrics(
            groupsCount = core.groups.count { it.code == "7" || it.code == "8" }.coerceAtLeast(2),
            buildingsCount = core.buildings.size,
            floorsCount = core.floors.size,
            apartmentsCount = core.apartments.size,
            residentsCount = core.residents.size,
            totalDue = totalDue,
            totalCollected = totalCollected,
            totalRemaining = totalRemaining,
            performanceRate = perfRate
        )

        AppUiState(
            prefs = prefs,
            isOnline = online,
            groups = core.groups,
            buildings = core.buildings,
            floors = core.floors,
            apartments = core.apartments,
            residents = core.residents,
            contributions = sec.contributions,
            announcements = sec.announcements,
            chatRooms = sec.rooms,
            messages = sec.messages,
            upgradeRequests = sec.requests,
            syncQueue = extra.first,
            metrics = metrics,
            selectedGroupId = extra.second[0],
            selectedBuildingId = extra.second[1],
            selectedFloorId = extra.second[2],
            selectedApartmentId = extra.second[3],
            selectedResidentId = extra.second[4],
            snackbarMessage = extra.third
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppUiState())

    init {
        registerConnectivityCallback(application)
    }

    private fun checkCurrentConnectivity(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun registerConnectivityCallback(context: Context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        try {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) { _isOnline.value = true }
                override fun onLost(network: Network) { _isOnline.value = false }
            })
        } catch (_: Exception) {}
    }

    fun clearSnackbar() { _snackbar.value = null }
    fun showMessage(msg: String) { _snackbar.value = msg }

    // Hierarchy selection
    fun selectGroup(groupId: Long?) {
        _selectedGroupId.value = groupId
        _selectedBuildingId.value = null
        _selectedFloorId.value = null
        _selectedApartmentId.value = null
        _selectedResidentId.value = null
    }

    fun selectBuilding(buildingId: Long?) {
        _selectedBuildingId.value = buildingId
        _selectedFloorId.value = null
        _selectedApartmentId.value = null
        _selectedResidentId.value = null
    }

    fun selectFloor(floorId: Long?) {
        _selectedFloorId.value = floorId
        _selectedApartmentId.value = null
        _selectedResidentId.value = null
    }

    fun selectApartment(apartmentId: Long?) {
        _selectedApartmentId.value = apartmentId
        val resident = uiState.value.residents.firstOrNull { it.apartmentId == apartmentId }
        _selectedResidentId.value = resident?.id
    }

    fun openResidentCard(residentId: Long) {
        val resident = uiState.value.residents.firstOrNull { it.id == residentId }
        val apt = uiState.value.apartments.firstOrNull { it.id == resident?.apartmentId }
        val floor = uiState.value.floors.firstOrNull { it.id == apt?.floorId }
        val building = uiState.value.buildings.firstOrNull { it.id == floor?.buildingId }
        _selectedGroupId.value = building?.groupId
        _selectedBuildingId.value = building?.id
        _selectedFloorId.value = floor?.id
        _selectedApartmentId.value = apt?.id
        _selectedResidentId.value = residentId
    }

    fun stepBackHierarchy(): Boolean {
        return when {
            _selectedResidentId.value != null -> { _selectedResidentId.value = null; _selectedApartmentId.value = null; true }
            _selectedApartmentId.value != null -> { _selectedApartmentId.value = null; true }
            _selectedFloorId.value != null -> { _selectedFloorId.value = null; true }
            _selectedBuildingId.value != null -> { _selectedBuildingId.value = null; true }
            _selectedGroupId.value != null -> { _selectedGroupId.value = null; true }
            else -> false
        }
    }

    // Admin Code & Resident Request
    fun unlockAdminWithCode(code: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = preferencesManager.verifyAndUnlockAdmin(code)
            onResult(ok)
        }
    }

    fun lockAdminMode() {
        viewModelScope.launch { preferencesManager.lockAdminMode() }
    }

    fun changeAdminCode(currentCode: String, newCode: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = preferencesManager.changeAdminAccessCode(currentCode, newCode)
            onResult(ok)
        }
    }

    fun submitUpgradeRequest(name: String, phone: String, reason: String) {
        viewModelScope.launch {
            repository.submitUpgradeRequest(name, phone, reason)
        }
    }

    fun reviewUpgradeRequest(req: AdminUpgradeRequestEntity, approve: Boolean) {
        viewModelScope.launch {
            repository.reviewUpgradeRequest(req, if (approve) "approved" else "rejected")
        }
    }

    fun revokeUpgradeRequest(req: AdminUpgradeRequestEntity) {
        viewModelScope.launch {
            repository.reviewUpgradeRequest(req, "revoked")
        }
    }

    // Preferences
    fun setLanguage(lang: String) { viewModelScope.launch { preferencesManager.setLanguage(lang) } }
    fun setThemeMode(mode: String) { viewModelScope.launch { preferencesManager.setThemeMode(mode) } }
    fun setAccentPreset(preset: String) { viewModelScope.launch { preferencesManager.setAccentPreset(preset) } }
    fun setActiveResidentId(id: Long?) { viewModelScope.launch { preferencesManager.setActiveResidentId(id) } }
    fun setNotificationsEnabled(enabled: Boolean) { viewModelScope.launch { preferencesManager.setNotificationsEnabled(enabled) } }

    // Building, Floor, Apartment, Resident CRUD
    fun addBuilding(groupId: Long, customNumber: Int?, name: String, floorsCount: Int) {
        viewModelScope.launch { repository.addBuilding(groupId, customNumber, name, floorsCount) }
    }
    fun updateBuilding(building: BuildingEntity) {
        viewModelScope.launch { repository.updateBuilding(building) }
    }
    fun deleteBuilding(building: BuildingEntity) {
        viewModelScope.launch { repository.deleteBuilding(building) }
    }
    fun addFloor(buildingId: Long, number: Int, name: String, apartmentsCount: Int, issuesNote: String, contributionTarget: Double, repairStatus: String) {
        viewModelScope.launch { repository.addFloor(buildingId, number, name, apartmentsCount, issuesNote, contributionTarget, repairStatus) }
    }
    fun updateFloor(floor: FloorEntity) {
        viewModelScope.launch { repository.updateFloor(floor) }
    }
    fun addApartment(floor: FloorEntity, number: String, status: String) {
        viewModelScope.launch { repository.addApartment(floor, number, status) }
    }
    fun updateApartment(apartment: ApartmentEntity) {
        viewModelScope.launch { repository.updateApartment(apartment) }
    }
    fun deleteApartment(apartment: ApartmentEntity, floor: FloorEntity?) {
        viewModelScope.launch { repository.deleteApartment(apartment, floor) }
    }
    fun upsertResident(existingId: Long?, apartmentId: Long?, fullName: String, phone: String, photoUri: String?, allowCardShare: Boolean) {
        viewModelScope.launch {
            val id = repository.upsertResident(existingId, apartmentId, fullName, phone, photoUri, allowCardShare)
            _selectedResidentId.value = id
        }
    }
    fun deleteResident(resident: ResidentEntity) {
        viewModelScope.launch {
            repository.deleteResident(resident)
            _selectedResidentId.value = null
        }
    }

    // Contributions
    fun upsertContribution(existingId: Long?, residentId: Long, amountDue: Double, amountPaid: Double, paymentDate: String, status: String, note: String) {
        viewModelScope.launch {
            repository.upsertContribution(existingId, residentId, amountDue, amountPaid, paymentDate, status, note)
        }
    }
    fun deleteContribution(c: ContributionEntity) {
        viewModelScope.launch { repository.deleteContribution(c) }
    }

    // Announcements
    fun upsertAnnouncement(existingId: Long?, authorName: String, targetType: String, targetId: Long?, title: String, content: String, imageUri: String?, publishDate: String) {
        viewModelScope.launch {
            repository.upsertAnnouncement(existingId, authorName, targetType, targetId, title, content, imageUri, publishDate)
        }
    }
    fun deleteAnnouncement(ann: AnnouncementEntity) {
        viewModelScope.launch { repository.deleteAnnouncement(ann) }
    }

    // Chat
    fun createChatRoom(nameAr: String, nameEn: String, type: String, groupId: Long? = null, buildingId: Long? = null, floorId: Long? = null) {
        viewModelScope.launch { repository.createChatRoom(nameAr, nameEn, type, groupId, buildingId, floorId) }
    }
    fun sendMessage(roomId: Long, senderName: String, senderResidentId: Long?, content: String, attachmentUri: String?, attachmentType: String?) {
        viewModelScope.launch { repository.sendMessage(roomId, senderName, senderResidentId, content, attachmentUri, attachmentType) }
    }
    fun togglePinMessage(msg: ChatMessageEntity) { viewModelScope.launch { repository.togglePinMessage(msg) } }
    fun reportMessage(msg: ChatMessageEntity) { viewModelScope.launch { repository.reportMessage(msg) } }
    fun deleteMessage(msg: ChatMessageEntity) { viewModelScope.launch { repository.deleteMessage(msg) } }

    // Backup & Sync
    suspend fun exportBackupJson(): String = repository.exportBackupJson()
    suspend fun restoreBackupJson(json: String): Boolean = repository.restoreFromBackupJson(json)
    fun markSyncedLocally() { viewModelScope.launch { repository.clearSyncQueue() } }

    private data class CoreTuple(
        val groups: List<GroupEntity>,
        val buildings: List<BuildingEntity>,
        val floors: List<FloorEntity>,
        val apartments: List<ApartmentEntity>,
        val residents: List<ResidentEntity>
    )

    private data class SecondaryTuple(
        val contributions: List<ContributionEntity>,
        val announcements: List<AnnouncementEntity>,
        val rooms: List<ChatRoomEntity>,
        val messages: List<ChatMessageEntity>,
        val requests: List<AdminUpgradeRequestEntity>
    )
}
