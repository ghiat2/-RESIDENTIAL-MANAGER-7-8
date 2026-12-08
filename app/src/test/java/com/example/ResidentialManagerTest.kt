package com.example

import com.example.data.local.ApartmentEntity
import com.example.data.local.ChatRoomEntity
import com.example.data.local.ContributionEntity
import com.example.utils.AdminCodeHasher
import com.example.utils.ContributionCalculator
import com.example.utils.HierarchyFilter
import org.junit.Assert.*
import org.junit.Test

class ResidentialManagerTest {

    @Test
    fun hierarchy_filters_apartments_strictly_by_floor_and_allows_varying_counts() {
        val apartments = listOf(
            ApartmentEntity(id = 1, floorId = 10, number = "1", status = "occupied"),
            ApartmentEntity(id = 2, floorId = 10, number = "2", status = "vacant"),
            ApartmentEntity(id = 3, floorId = 20, number = "1", status = "occupied"),
            ApartmentEntity(id = 4, floorId = 20, number = "2", status = "occupied"),
            ApartmentEntity(id = 5, floorId = 20, number = "3", status = "vacant"),
            ApartmentEntity(id = 6, floorId = 20, number = "4", status = "rented")
        )

        val floor10 = HierarchyFilter.apartmentsForFloor(apartments, 10)
        val floor20 = HierarchyFilter.apartmentsForFloor(apartments, 20)

        assertEquals(2, floor10.size)
        assertEquals(4, floor20.size)
        assertTrue(floor20.all { it.floorId == 20L })
    }

    @Test
    fun contributions_compute_partial_paid_remaining_and_totals() {
        val s1 = ContributionCalculator.computeStatus(500.0, 200.0, "remaining")
        val s2 = ContributionCalculator.computeStatus(300.0, 300.0, "remaining")
        val s3 = ContributionCalculator.computeStatus(400.0, 0.0, "overdue")

        assertEquals("partial", s1)
        assertEquals("paid", s2)
        assertEquals("overdue", s3)

        val items = listOf(
            ContributionEntity(1, 1, 500.0, 200.0, "2026-12-01", s1),
            ContributionEntity(2, 1, 300.0, 300.0, "2026-12-05", s2),
            ContributionEntity(3, 2, 400.0, 0.0, "2026-12-06", s3)
        )

        val (due, paid, remaining) = ContributionCalculator.summarize(items)
        assertEquals(1200.0, due, 0.01)
        assertEquals(500.0, paid, 0.01)
        assertEquals(700.0, remaining, 0.01)
    }

    @Test
    fun admin_access_code_defaults_to_1977_and_supports_rotation() {
        val initialHash = AdminCodeHasher.defaultInitialCodeHash()
        assertFalse(AdminCodeHasher.verifyHash(initialHash, "0000"))
        assertTrue(AdminCodeHasher.verifyHash(initialHash, "1977"))

        val updatedHash = AdminCodeHasher.hashNewCode("4826")
        assertFalse(AdminCodeHasher.verifyHash(updatedHash, "1977"))
        assertTrue(AdminCodeHasher.verifyHash(updatedHash, "4826"))
    }

    @Test
    fun chat_rooms_restrict_building_and_floor_rooms_for_residents() {
        val rooms = listOf(
            ChatRoomEntity(id = 1, nameAr = "عام", nameEn = "General", type = "general"),
            ChatRoomEntity(id = 2, nameAr = "عمارة 1", nameEn = "B1", type = "building", buildingId = 1L),
            ChatRoomEntity(id = 3, nameAr = "عمارة 2", nameEn = "B2", type = "building", buildingId = 2L),
            ChatRoomEntity(id = 4, nameAr = "عمارة 1 - ط2", nameEn = "B1 F2", type = "floor", buildingId = 1L, floorId = 12L)
        )

        val residentInB1F1 = HierarchyFilter.accessibleChatRooms(rooms, isAdmin = false, buildingId = 1L, floorId = 11L)
        assertEquals(listOf(1L, 2L), residentInB1F1.map { it.id })

        val adminRooms = HierarchyFilter.accessibleChatRooms(rooms, isAdmin = true, buildingId = null, floorId = null)
        assertEquals(4, adminRooms.size)
    }
}
