package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        GroupEntity::class,
        BuildingEntity::class,
        FloorEntity::class,
        ApartmentEntity::class,
        ResidentEntity::class,
        ContributionEntity::class,
        AnnouncementEntity::class,
        ChatRoomEntity::class,
        ChatMessageEntity::class,
        AdminUpgradeRequestEntity::class,
        SyncQueueEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun residentialDao(): ResidentialDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "residential_manager_v4.db"
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                seedInitialData(getInstance(context).residentialDao())
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private suspend fun seedInitialData(dao: ResidentialDao) {
            dao.insertGroups(
                listOf(
                    GroupEntity(
                        id = 1L,
                        code = "7",
                        nameAr = "المجموعة 7",
                        nameEn = "Group 7",
                        colorHex = "#1267D5"
                    ),
                    GroupEntity(
                        id = 2L,
                        code = "8",
                        nameAr = "المجموعة 8",
                        nameEn = "Group 8",
                        colorHex = "#E53945"
                    ),
                    GroupEntity(
                        id = 3L,
                        code = "7+8",
                        nameAr = "المجموعتان 7+8",
                        nameEn = "Groups 7 & 8",
                        colorHex = "#102D49"
                    )
                )
            )
            dao.insertChatRoom(
                ChatRoomEntity(
                    nameAr = "النقاش العام - المجموعتان 7 و 8",
                    nameEn = "General Chat - Groups 7 & 8",
                    type = "general",
                    groupId = 3L
                )
            )
        }
    }
}
