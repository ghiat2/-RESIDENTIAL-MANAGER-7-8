package com.example.data.repository

import com.example.data.local.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

class ResidentialRepository(private val dao: ResidentialDao) {

    val groups: Flow<List<GroupEntity>> = dao.observeGroups()
    val buildings: Flow<List<BuildingEntity>> = dao.observeAllBuildings()
    val floors: Flow<List<FloorEntity>> = dao.observeAllFloors()
    val apartments: Flow<List<ApartmentEntity>> = dao.observeAllApartments()
    val residents: Flow<List<ResidentEntity>> = dao.observeAllResidents()
    val contributions: Flow<List<ContributionEntity>> = dao.observeAllContributions()
    val announcements: Flow<List<AnnouncementEntity>> = dao.observeAnnouncements()
    val chatRooms: Flow<List<ChatRoomEntity>> = dao.observeChatRooms()
    val messages: Flow<List<ChatMessageEntity>> = dao.observeAllMessages()
    val upgradeRequests: Flow<List<AdminUpgradeRequestEntity>> = dao.observeUpgradeRequests()
    val syncQueue: Flow<List<SyncQueueEntity>> = dao.observeSyncQueue()

    private suspend fun logSync(op: String, type: String, id: Long) {
        dao.insertSyncItem(
            SyncQueueEntity(
                operation = op,
                entityType = type,
                entityId = id.toString(),
                syncStatus = "pending"
            )
        )
    }

    suspend fun addBuilding(groupId: Long, customNumber: Int?, name: String, floorsCount: Int): Long {
        val number = customNumber ?: dao.nextBuildingNumber(groupId)
        val finalName = name.ifBlank { "العمارة $number" }
        val buildingId = dao.insertBuilding(
            BuildingEntity(groupId = groupId, number = number, name = finalName, floorsCount = floorsCount.coerceAtLeast(1))
        )
        val initialFloors = (0 until floorsCount.coerceAtLeast(1)).map { idx ->
            FloorEntity(
                buildingId = buildingId,
                number = idx,
                name = if (idx == 0) "الطابق الأرضي 0" else "الطابق $idx",
                apartmentsCount = 0,
                editLog = "تم الإنشاء تلقائياً"
            )
        }
        dao.insertFloors(initialFloors)
        logSync("create", "building", buildingId)
        return buildingId
    }

    suspend fun updateBuilding(building: BuildingEntity) {
        dao.updateBuilding(building)
        logSync("update", "building", building.id)
    }

    suspend fun deleteBuilding(building: BuildingEntity) {
        dao.deleteBuilding(building)
        logSync("delete", "building", building.id)
    }

    suspend fun addFloor(
        buildingId: Long,
        number: Int,
        name: String,
        apartmentsCount: Int,
        issuesNote: String,
        contributionTarget: Double,
        repairStatus: String
    ): Long {
        val floorName = name.ifBlank { if (number == 0) "الطابق الأرضي 0" else "الطابق $number" }
        val floorId = dao.insertFloor(
            FloorEntity(
                buildingId = buildingId,
                number = number,
                name = floorName,
                apartmentsCount = apartmentsCount,
                issuesNote = issuesNote,
                contributionTarget = contributionTarget,
                repairStatus = repairStatus,
                editLog = "تمت إضافة الطابق"
            )
        )
        for (i in 1..apartmentsCount.coerceAtLeast(0)) {
            dao.insertApartment(ApartmentEntity(floorId = floorId, number = i.toString(), status = "vacant"))
        }
        logSync("create", "floor", floorId)
        return floorId
    }

    suspend fun updateFloor(floor: FloorEntity) {
        dao.updateFloor(floor)
        logSync("update", "floor", floor.id)
    }

    suspend fun addApartment(floor: FloorEntity, number: String, status: String): Long {
        val aptId = dao.insertApartment(ApartmentEntity(floorId = floor.id, number = number, status = status))
        val currentApts = dao.observeAllApartments().first().count { it.floorId == floor.id }
        dao.updateFloor(floor.copy(apartmentsCount = currentApts))
        logSync("create", "apartment", aptId)
        return aptId
    }

    suspend fun updateApartment(apartment: ApartmentEntity) {
        dao.updateApartment(apartment)
        logSync("update", "apartment", apartment.id)
    }

    suspend fun deleteApartment(apartment: ApartmentEntity, floor: FloorEntity?) {
        dao.deleteApartment(apartment)
        if (floor != null) {
            val currentApts = dao.observeAllApartments().first().count { it.floorId == floor.id }
            dao.updateFloor(floor.copy(apartmentsCount = currentApts))
        }
        logSync("delete", "apartment", apartment.id)
    }

    suspend fun upsertResident(
        existingId: Long?,
        apartmentId: Long?,
        fullName: String,
        phone: String,
        photoUri: String?,
        allowCardShare: Boolean
    ): Long {
        val resId = if (existingId != null && existingId > 0L) {
            val updated = ResidentEntity(
                id = existingId,
                apartmentId = apartmentId,
                fullName = fullName,
                phone = phone,
                photoUri = photoUri,
                allowCardShare = allowCardShare
            )
            dao.updateResident(updated)
            existingId
        } else {
            dao.insertResident(
                ResidentEntity(
                    apartmentId = apartmentId,
                    fullName = fullName,
                    phone = phone,
                    photoUri = photoUri,
                    allowCardShare = allowCardShare
                )
            )
        }
        if (apartmentId != null) {
            val apt = dao.observeAllApartments().first().firstOrNull { it.id == apartmentId }
            if (apt != null && apt.status == "vacant") {
                dao.updateApartment(apt.copy(status = "occupied"))
            }
        }
        logSync("upsert", "resident", resId)
        return resId
    }

    suspend fun deleteResident(resident: ResidentEntity) {
        dao.deleteResident(resident)
        logSync("delete", "resident", resident.id)
    }

    suspend fun upsertContribution(
        existingId: Long?,
        residentId: Long,
        amountDue: Double,
        amountPaid: Double,
        paymentDate: String,
        requestedStatus: String,
        note: String
    ) {
        val computedStatus = when {
            requestedStatus == "overdue" && amountPaid < amountDue -> "overdue"
            amountDue > 0 && amountPaid >= amountDue -> "paid"
            amountPaid > 0 && amountPaid < amountDue -> "partial"
            else -> requestedStatus
        }
        if (existingId != null && existingId > 0L) {
            dao.updateContribution(
                ContributionEntity(
                    id = existingId,
                    residentId = residentId,
                    amountDue = amountDue,
                    amountPaid = amountPaid,
                    paymentDate = paymentDate,
                    status = computedStatus,
                    note = note
                )
            )
            logSync("update", "contribution", existingId)
        } else {
            val id = dao.insertContribution(
                ContributionEntity(
                    residentId = residentId,
                    amountDue = amountDue,
                    amountPaid = amountPaid,
                    paymentDate = paymentDate,
                    status = computedStatus,
                    note = note
                )
            )
            logSync("create", "contribution", id)
        }
    }

    suspend fun deleteContribution(contribution: ContributionEntity) {
        dao.deleteContribution(contribution)
        logSync("delete", "contribution", contribution.id)
    }

    suspend fun upsertAnnouncement(
        existingId: Long?,
        authorName: String,
        targetType: String,
        targetId: Long?,
        title: String,
        content: String,
        imageUri: String?,
        publishDate: String
    ) {
        if (existingId != null && existingId > 0L) {
            dao.updateAnnouncement(
                AnnouncementEntity(
                    id = existingId,
                    authorName = authorName,
                    targetType = targetType,
                    targetId = targetId,
                    title = title,
                    content = content,
                    imageUri = imageUri,
                    publishDate = publishDate
                )
            )
            logSync("update", "announcement", existingId)
        } else {
            val id = dao.insertAnnouncement(
                AnnouncementEntity(
                    authorName = authorName,
                    targetType = targetType,
                    targetId = targetId,
                    title = title,
                    content = content,
                    imageUri = imageUri,
                    publishDate = publishDate
                )
            )
            logSync("create", "announcement", id)
        }
    }

    suspend fun deleteAnnouncement(ann: AnnouncementEntity) {
        dao.deleteAnnouncement(ann)
        logSync("delete", "announcement", ann.id)
    }

    suspend fun createChatRoom(
        nameAr: String,
        nameEn: String,
        type: String,
        groupId: Long? = null,
        buildingId: Long? = null,
        floorId: Long? = null
    ): Long {
        val id = dao.insertChatRoom(
            ChatRoomEntity(
                nameAr = nameAr,
                nameEn = nameEn,
                type = type,
                groupId = groupId,
                buildingId = buildingId,
                floorId = floorId
            )
        )
        logSync("create", "chat_room", id)
        return id
    }

    suspend fun sendMessage(
        roomId: Long,
        senderName: String,
        senderResidentId: Long?,
        content: String,
        attachmentUri: String?,
        attachmentType: String?
    ) {
        val id = dao.insertMessage(
            ChatMessageEntity(
                roomId = roomId,
                senderName = senderName,
                senderResidentId = senderResidentId,
                content = content,
                attachmentUri = attachmentUri,
                attachmentType = attachmentType
            )
        )
        logSync("create", "message", id)
    }

    suspend fun togglePinMessage(msg: ChatMessageEntity) {
        dao.updateMessage(msg.copy(isPinned = !msg.isPinned))
    }

    suspend fun reportMessage(msg: ChatMessageEntity) {
        dao.updateMessage(msg.copy(isReported = true))
    }

    suspend fun deleteMessage(msg: ChatMessageEntity) {
        dao.deleteMessage(msg)
    }

    suspend fun submitUpgradeRequest(residentName: String, phone: String, reason: String) {
        dao.insertUpgradeRequest(
            AdminUpgradeRequestEntity(
                residentName = residentName,
                phone = phone,
                reason = reason,
                status = "pending"
            )
        )
    }

    suspend fun reviewUpgradeRequest(req: AdminUpgradeRequestEntity, status: String) {
        dao.updateUpgradeRequest(req.copy(status = status, reviewedAt = System.currentTimeMillis()))
    }

    suspend fun clearSyncQueue() {
        dao.clearSyncQueue()
    }

    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", "RESIDENTIAL MANAGER V4")
        root.put("developer", "ABDELLATIF ghiat")
        root.put("exportedAt", System.currentTimeMillis())

        val data = JSONObject()
        data.put("buildings", JSONArray().apply {
            dao.observeAllBuildings().first().forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("groupId", b.groupId); put("number", b.number)
                    put("name", b.name); put("floorsCount", b.floorsCount)
                })
            }
        })
        data.put("floors", JSONArray().apply {
            dao.observeAllFloors().first().forEach { f ->
                put(JSONObject().apply {
                    put("id", f.id); put("buildingId", f.buildingId); put("number", f.number)
                    put("name", f.name); put("apartmentsCount", f.apartmentsCount)
                    put("issuesNote", f.issuesNote); put("contributionTarget", f.contributionTarget)
                    put("repairStatus", f.repairStatus); put("editLog", f.editLog)
                })
            }
        })
        data.put("apartments", JSONArray().apply {
            dao.observeAllApartments().first().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("floorId", a.floorId); put("number", a.number); put("status", a.status)
                })
            }
        })
        data.put("residents", JSONArray().apply {
            dao.observeAllResidents().first().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("apartmentId", r.apartmentId ?: JSONObject.NULL)
                    put("fullName", r.fullName); put("phone", r.phone)
                    put("allowCardShare", r.allowCardShare)
                })
            }
        })
        data.put("contributions", JSONArray().apply {
            dao.observeAllContributions().first().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("residentId", c.residentId)
                    put("amountDue", c.amountDue); put("amountPaid", c.amountPaid)
                    put("paymentDate", c.paymentDate); put("status", c.status); put("note", c.note)
                })
            }
        })
        data.put("announcements", JSONArray().apply {
            dao.observeAnnouncements().first().forEach { ann ->
                put(JSONObject().apply {
                    put("id", ann.id); put("authorName", ann.authorName)
                    put("targetType", ann.targetType); put("targetId", ann.targetId ?: JSONObject.NULL)
                    put("title", ann.title); put("content", ann.content); put("publishDate", ann.publishDate)
                })
            }
        })
        root.put("data", data)
        return root.toString(2)
    }

    fun validateBackupJson(jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            val data = root.optJSONObject("data") ?: return false
            data.has("buildings") && data.has("floors") && data.has("apartments") && data.has("residents") && data.has("contributions")
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreFromBackupJson(jsonText: String): Boolean {
        if (!validateBackupJson(jsonText)) return false
        val data = JSONObject(jsonText).getJSONObject("data")

        dao.clearMessages()
        dao.clearAnnouncements()
        dao.clearContributions()
        dao.clearResidents()
        dao.clearApartments()
        dao.clearFloors()
        dao.clearBuildings()

        val buildingsArr = data.getJSONArray("buildings")
        for (i in 0 until buildingsArr.length()) {
            val o = buildingsArr.getJSONObject(i)
            dao.insertBuilding(
                BuildingEntity(
                    id = o.getLong("id"),
                    groupId = o.getLong("groupId"),
                    number = o.getInt("number"),
                    name = o.getString("name"),
                    floorsCount = o.getInt("floorsCount")
                )
            )
        }
        val floorsArr = data.getJSONArray("floors")
        for (i in 0 until floorsArr.length()) {
            val o = floorsArr.getJSONObject(i)
            dao.insertFloor(
                FloorEntity(
                    id = o.getLong("id"),
                    buildingId = o.getLong("buildingId"),
                    number = o.getInt("number"),
                    name = o.getString("name"),
                    apartmentsCount = o.optInt("apartmentsCount", 0),
                    issuesNote = o.optString("issuesNote", ""),
                    contributionTarget = o.optDouble("contributionTarget", 0.0),
                    repairStatus = o.optString("repairStatus", "none"),
                    editLog = o.optString("editLog", "")
                )
            )
        }
        val aptsArr = data.getJSONArray("apartments")
        for (i in 0 until aptsArr.length()) {
            val o = aptsArr.getJSONObject(i)
            dao.insertApartment(
                ApartmentEntity(
                    id = o.getLong("id"),
                    floorId = o.getLong("floorId"),
                    number = o.getString("number"),
                    status = o.optString("status", "vacant")
                )
            )
        }
        val resArr = data.getJSONArray("residents")
        for (i in 0 until resArr.length()) {
            val o = resArr.getJSONObject(i)
            dao.insertResident(
                ResidentEntity(
                    id = o.getLong("id"),
                    apartmentId = if (o.isNull("apartmentId")) null else o.getLong("apartmentId"),
                    fullName = o.getString("fullName"),
                    phone = o.getString("phone"),
                    allowCardShare = o.optBoolean("allowCardShare", true)
                )
            )
        }
        val contribArr = data.getJSONArray("contributions")
        for (i in 0 until contribArr.length()) {
            val o = contribArr.getJSONObject(i)
            dao.insertContribution(
                ContributionEntity(
                    id = o.getLong("id"),
                    residentId = o.getLong("residentId"),
                    amountDue = o.getDouble("amountDue"),
                    amountPaid = o.getDouble("amountPaid"),
                    paymentDate = o.getString("paymentDate"),
                    status = o.getString("status"),
                    note = o.optString("note", "")
                )
            )
        }
        val annArr = data.optJSONArray("announcements")
        if (annArr != null) {
            for (i in 0 until annArr.length()) {
                val o = annArr.getJSONObject(i)
                dao.insertAnnouncement(
                    AnnouncementEntity(
                        id = o.getLong("id"),
                        authorName = o.optString("authorName", "Admin"),
                        targetType = o.optString("targetType", "all"),
                        targetId = if (o.isNull("targetId")) null else o.getLong("targetId"),
                        title = o.getString("title"),
                        content = o.getString("content"),
                        publishDate = o.optString("publishDate", "")
                    )
                )
            }
        }
        return true
    }
}
