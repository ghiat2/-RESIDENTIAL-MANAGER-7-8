package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ResidentialDao {
    // Groups
    @Query("SELECT * FROM groups ORDER BY id ASC")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>)

    // Buildings
    @Query("SELECT * FROM buildings ORDER BY groupId ASC, number ASC")
    fun observeAllBuildings(): Flow<List<BuildingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuilding(building: BuildingEntity): Long

    @Update
    suspend fun updateBuilding(building: BuildingEntity)

    @Delete
    suspend fun deleteBuilding(building: BuildingEntity)

    @Query("SELECT COALESCE(MAX(number), 0) + 1 FROM buildings WHERE groupId = :groupId")
    suspend fun nextBuildingNumber(groupId: Long): Int

    // Floors
    @Query("SELECT * FROM floors ORDER BY buildingId ASC, number ASC")
    fun observeAllFloors(): Flow<List<FloorEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloor(floor: FloorEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFloors(floors: List<FloorEntity>)

    @Update
    suspend fun updateFloor(floor: FloorEntity)

    @Delete
    suspend fun deleteFloor(floor: FloorEntity)

    // Apartments
    @Query("SELECT * FROM apartments ORDER BY floorId ASC, number ASC")
    fun observeAllApartments(): Flow<List<ApartmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApartment(apartment: ApartmentEntity): Long

    @Update
    suspend fun updateApartment(apartment: ApartmentEntity)

    @Delete
    suspend fun deleteApartment(apartment: ApartmentEntity)

    // Residents
    @Query("SELECT * FROM residents ORDER BY fullName ASC")
    fun observeAllResidents(): Flow<List<ResidentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResident(resident: ResidentEntity): Long

    @Update
    suspend fun updateResident(resident: ResidentEntity)

    @Delete
    suspend fun deleteResident(resident: ResidentEntity)

    // Contributions
    @Query("SELECT * FROM contributions ORDER BY paymentDate DESC, createdAt DESC")
    fun observeAllContributions(): Flow<List<ContributionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContribution(contribution: ContributionEntity): Long

    @Update
    suspend fun updateContribution(contribution: ContributionEntity)

    @Delete
    suspend fun deleteContribution(contribution: ContributionEntity)

    // Announcements
    @Query("SELECT * FROM announcements ORDER BY publishDate DESC, createdAt DESC")
    fun observeAnnouncements(): Flow<List<AnnouncementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnouncement(announcement: AnnouncementEntity): Long

    @Update
    suspend fun updateAnnouncement(announcement: AnnouncementEntity)

    @Delete
    suspend fun deleteAnnouncement(announcement: AnnouncementEntity)

    // Chat Rooms & Messages
    @Query("SELECT * FROM chat_rooms ORDER BY id ASC")
    fun observeChatRooms(): Flow<List<ChatRoomEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatRoom(room: ChatRoomEntity): Long

    @Delete
    suspend fun deleteChatRoom(room: ChatRoomEntity)

    @Query("SELECT * FROM chat_messages ORDER BY createdAt ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Delete
    suspend fun deleteMessage(message: ChatMessageEntity)

    // Admin Upgrade Requests
    @Query("SELECT * FROM admin_upgrade_requests ORDER BY createdAt DESC")
    fun observeUpgradeRequests(): Flow<List<AdminUpgradeRequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUpgradeRequest(req: AdminUpgradeRequestEntity): Long

    @Update
    suspend fun updateUpgradeRequest(req: AdminUpgradeRequestEntity)

    // Sync Queue
    @Query("SELECT * FROM sync_queue ORDER BY createdAt DESC")
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncItem(item: SyncQueueEntity): Long

    @Query("DELETE FROM sync_queue")
    suspend fun clearSyncQueue()

    // Backup/Restore clear helpers
    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("DELETE FROM chat_rooms")
    suspend fun clearChatRooms()

    @Query("DELETE FROM announcements")
    suspend fun clearAnnouncements()

    @Query("DELETE FROM contributions")
    suspend fun clearContributions()

    @Query("DELETE FROM residents")
    suspend fun clearResidents()

    @Query("DELETE FROM apartments")
    suspend fun clearApartments()

    @Query("DELETE FROM floors")
    suspend fun clearFloors()

    @Query("DELETE FROM buildings")
    suspend fun clearBuildings()
}
