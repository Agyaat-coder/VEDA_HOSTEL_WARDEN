package com.devesh.vedahostelwarden

import com.devesh.vedahostelwarden.data.datasource.LocalMockDataSource
import com.devesh.vedahostelwarden.data.util.RoomUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class RoomManagementTest {

    @Test
    fun testRoomNumberNormalization() {
        assertEquals("G26", RoomUtils.normalizeRoomNumber("g 26"))
        assertEquals("G26", RoomUtils.normalizeRoomNumber("G 26"))
        assertEquals("G26", RoomUtils.normalizeRoomNumber("G26"))
        assertEquals("F23", RoomUtils.normalizeRoomNumber(" f 23 "))
    }

    @Test
    fun testRoomNumberFormatting() {
        assertEquals("G 26", RoomUtils.formatRoomNumber("g26"))
        assertEquals("G 26", RoomUtils.formatRoomNumber("G 26"))
        assertEquals("F 23", RoomUtils.formatRoomNumber("f23"))
        assertEquals("101", RoomUtils.formatRoomNumber("101"))
    }

    @Test
    fun testFloorPrefixMapping() {
        assertEquals("Ground Floor", RoomUtils.deriveFloorFromPrefix("G 26"))
        assertEquals("First Floor", RoomUtils.deriveFloorFromPrefix("F 23"))
        assertEquals("Second Floor", RoomUtils.deriveFloorFromPrefix("S 15"))
        assertEquals("Third Floor", RoomUtils.deriveFloorFromPrefix("T 01"))
        assertEquals("Floor 1", RoomUtils.deriveFloorFromPrefix("101"))
    }

    @Test
    fun testRoomAndFloorValidation() {
        assertNull(RoomUtils.validateRoomAndFloor("G 26", "Ground Floor"))
        assertNull(RoomUtils.validateRoomAndFloor("F 23", "First Floor"))
        assertNotNull(RoomUtils.validateRoomAndFloor("F 23", "Ground Floor"))
        assertNotNull(RoomUtils.validateRoomAndFloor("", "Ground Floor"))
    }

    @Test
    fun testAddAndDuplicateRoomPrevention() = runBlocking {
        val dataSource = LocalMockDataSource
        val res1 = dataSource.addRoom("G 26", "Ground Floor", 4)
        assertTrue(res1.isSuccess)

        val res2 = dataSource.addRoom("g 26", "Ground Floor", 4)
        assertTrue(res2.isFailure)
        assertTrue(res2.exceptionOrNull()?.message?.contains("already exists") == true)
    }

    @Test
    fun testAssignAndMoveStudent() = runBlocking {
        val dataSource = LocalMockDataSource
        dataSource.addRoom("G 26", "Ground Floor", 2)
        dataSource.addRoom("F 23", "First Floor", 2)

        val assignRes = dataSource.assignStudentToRoom("S101", "G 26", "Ground Floor")
        assertTrue(assignRes.isSuccess)

        val student = dataSource.getStudentById("S101")
        assertNotNull(student)
        assertEquals("G 26", student!!.roomNumber)

        val moveRes = dataSource.moveStudent("S101", "F 23", "First Floor")
        assertTrue(moveRes.isSuccess)

        val movedStudent = dataSource.getStudentById("S101")
        assertEquals("F 23", movedStudent!!.roomNumber)
    }

    @Test
    fun testRemoveStudentFromRoom() = runBlocking {
        val dataSource = LocalMockDataSource
        dataSource.assignStudentToRoom("S102", "G 26", "Ground Floor")

        val removeRes = dataSource.removeStudentFromRoom("S102")
        assertTrue(removeRes.isSuccess)

        val student = dataSource.getStudentById("S102")
        assertNotNull(student)
        assertEquals("", student!!.roomNumber)
    }
}
