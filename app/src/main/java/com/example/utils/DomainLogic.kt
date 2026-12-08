package com.example.utils

import com.example.data.local.*
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

object AdminCodeHasher {
    private const val INITIAL_SALT = "rm78v4"

    fun defaultInitialCodeHash(): String {
        val defaultCode = intArrayOf(49, 57, 55, 55).map { it.toChar() }.joinToString("")
        return hashWithSalt(INITIAL_SALT, defaultCode)
    }

    fun hashNewCode(newCode: String): String {
        val saltBytes = ByteArray(8)
        SecureRandom().nextBytes(saltBytes)
        val newSalt = saltBytes.joinToString("") { "%02x".format(it) }
        return hashWithSalt(newSalt, newCode.trim())
    }

    fun hashWithSalt(salt: String, code: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$code".toByteArray(Charsets.UTF_8))
        return "$salt:" + digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyHash(storedHash: String, candidate: String): Boolean {
        val parts = storedHash.split(":", limit = 2)
        if (parts.size != 2) return false
        val expected = hashWithSalt(parts[0], candidate.trim())
        return MessageDigest.isEqual(
            storedHash.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8)
        )
    }
}

object ContributionCalculator {
    fun computeStatus(amountDue: Double, amountPaid: Double, requestedStatus: String): String {
        return when {
            requestedStatus == "overdue" && amountPaid < amountDue -> "overdue"
            amountDue > 0 && amountPaid >= amountDue -> "paid"
            amountPaid > 0 && amountPaid < amountDue -> "partial"
            else -> requestedStatus
        }
    }

    fun summarize(contributions: List<ContributionEntity>): Triple<Double, Double, Double> {
        val due = contributions.sumOf { it.amountDue }
        val paid = contributions.sumOf { it.amountPaid }
        val remaining = (due - paid).coerceAtLeast(0.0)
        return Triple(due, paid, remaining)
    }
}

object HierarchyFilter {
    fun apartmentsForFloor(apartments: List<ApartmentEntity>, floorId: Long): List<ApartmentEntity> {
        return apartments.filter { it.floorId == floorId }
            .sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }
    }

    fun accessibleChatRooms(
        rooms: List<ChatRoomEntity>,
        isAdmin: Boolean,
        buildingId: Long?,
        floorId: Long?
    ): List<ChatRoomEntity> {
        if (isAdmin) return rooms
        return rooms.filter { room ->
            room.type == "general" ||
                (room.type == "building" && buildingId != null && room.buildingId == buildingId) ||
                (room.type == "floor" && floorId != null && room.floorId == floorId)
        }
    }
}

object BackupValidator {
    fun isValidBackupJson(jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            val data = root.optJSONObject("data") ?: return false
            data.has("buildings") &&
                data.has("floors") &&
                data.has("apartments") &&
                data.has("residents") &&
                data.has("contributions")
        } catch (_: Exception) {
            false
        }
    }
}
