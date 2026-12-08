package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: Long,
    val code: String, // "7", "8", "7+8"
    val nameAr: String,
    val nameEn: String,
    val colorHex: String
)

@Entity(
    tableName = "buildings",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("groupId")]
)
data class BuildingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val number: Int,
    val name: String,
    val floorsCount: Int
)

@Entity(
    tableName = "floors",
    foreignKeys = [
        ForeignKey(
            entity = BuildingEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildingId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("buildingId")]
)
data class FloorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingId: Long,
    val number: Int, // 0 = Ground Floor
    val name: String,
    val apartmentsCount: Int = 0,
    val issuesNote: String = "",
    val contributionTarget: Double = 0.0,
    val repairStatus: String = "none", // none, pending, in_progress, completed
    val editLog: String = ""
)

@Entity(
    tableName = "apartments",
    foreignKeys = [
        ForeignKey(
            entity = FloorEntity::class,
            parentColumns = ["id"],
            childColumns = ["floorId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("floorId")]
)
data class ApartmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val floorId: Long,
    val number: String,
    val status: String = "vacant" // occupied, vacant, owner_occupied, rented
)

@Entity(
    tableName = "residents",
    foreignKeys = [
        ForeignKey(
            entity = ApartmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["apartmentId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("apartmentId")]
)
data class ResidentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val apartmentId: Long?,
    val fullName: String,
    val phone: String,
    val photoUri: String? = null,
    val allowCardShare: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contributions",
    foreignKeys = [
        ForeignKey(
            entity = ResidentEntity::class,
            parentColumns = ["id"],
            childColumns = ["residentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("residentId")]
)
data class ContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val residentId: Long,
    val amountDue: Double,
    val amountPaid: Double,
    val paymentDate: String, // YYYY-MM-DD
    val status: String, // paid, remaining, overdue, partial
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "announcements")
data class AnnouncementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val authorName: String,
    val targetType: String, // all, group, building, floor
    val targetId: Long? = null,
    val title: String,
    val content: String,
    val imageUri: String? = null,
    val publishDate: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_rooms")
data class ChatRoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nameAr: String,
    val nameEn: String,
    val type: String, // general, building, floor
    val groupId: Long? = null,
    val buildingId: Long? = null,
    val floorId: Long? = null
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatRoomEntity::class,
            parentColumns = ["id"],
            childColumns = ["roomId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("roomId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: Long,
    val senderName: String,
    val senderResidentId: Long? = null,
    val content: String,
    val attachmentUri: String? = null,
    val attachmentType: String? = null,
    val isPinned: Boolean = false,
    val isReported: Boolean = false,
    val isRead: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "local"
)

@Entity(tableName = "admin_upgrade_requests")
data class AdminUpgradeRequestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val residentName: String,
    val phone: String,
    val reason: String,
    val status: String = "pending", // pending, approved, rejected, revoked
    val createdAt: Long = System.currentTimeMillis(),
    val reviewedAt: Long? = null
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operation: String,
    val entityType: String,
    val entityId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "pending"
)
