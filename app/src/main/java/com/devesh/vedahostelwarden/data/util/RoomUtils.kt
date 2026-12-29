package com.devesh.vedahostelwarden.data.util

object RoomUtils {

    /**
     * Normalizes room number string for consistent comparisons.
     * Removes all whitespace and converts to uppercase.
     * Examples: "g 26" -> "G26", "G 26" -> "G26", "g26" -> "G26"
     */
    fun normalizeRoomNumber(raw: String): String {
        return raw.uppercase().replace("\\s+".toRegex(), "")
    }

    /**
     * Formats room number cleanly for user display.
     * "G26" or "g 26" -> "G 26"
     * "101" -> "101"
     */
    fun formatRoomNumber(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val match = "^([A-Za-z]+)\\s*(\\d+)$".toRegex().find(trimmed)
        return if (match != null) {
            val (prefix, number) = match.destructured
            "${prefix.uppercase()} $number"
        } else {
            trimmed
        }
    }

    /**
     * Derives floor name based on room number prefix or first digit.
     * G -> Ground Floor
     * F -> First Floor
     * S -> Second Floor
     * T -> Third Floor
     * 101 -> Floor 1
     */
    fun deriveFloorFromPrefix(roomNumber: String): String? {
        val normalized = normalizeRoomNumber(roomNumber)
        if (normalized.isBlank()) return null

        return when {
            normalized.startsWith("G") -> "Ground Floor"
            normalized.startsWith("F") -> "First Floor"
            normalized.startsWith("S") -> "Second Floor"
            normalized.startsWith("T") -> "Third Floor"
            normalized.first().isDigit() -> {
                val digit = normalized.first()
                "Floor $digit"
            }
            else -> null
        }
    }

    /**
     * Validates consistency between room number prefix and selected floor name.
     * Returns error message if inconsistent, or null if valid.
     */
    fun validateRoomAndFloor(roomNumber: String, selectedFloor: String): String? {
        val trimmedRoom = roomNumber.trim()
        val trimmedFloor = selectedFloor.trim()

        if (trimmedRoom.isBlank()) return "Room number cannot be empty."
        if (trimmedFloor.isBlank()) return "Floor selection cannot be empty."

        val normalized = normalizeRoomNumber(trimmedRoom)

        if (normalized.startsWith("G") && !trimmedFloor.equals("Ground Floor", ignoreCase = true)) {
            return "Room prefix 'G' corresponds to 'Ground Floor'."
        }
        if (normalized.startsWith("F") && !trimmedFloor.equals("First Floor", ignoreCase = true)) {
            return "Room prefix 'F' corresponds to 'First Floor'."
        }
        if (normalized.startsWith("S") && !trimmedFloor.equals("Second Floor", ignoreCase = true)) {
            return "Room prefix 'S' corresponds to 'Second Floor'."
        }
        if (normalized.startsWith("T") && !trimmedFloor.equals("Third Floor", ignoreCase = true)) {
            return "Room prefix 'T' corresponds to 'Third Floor'."
        }

        return null
    }

    /**
     * Sorts floor names logically:
     * Ground Floor, First Floor, Second Floor, Third Floor, Floor 1, Floor 2...
     */
    fun compareFloors(f1: String, f2: String): Int {
        val floorOrder = mapOf(
            "ground floor" to 0,
            "first floor" to 1,
            "second floor" to 2,
            "third floor" to 3,
            "fourth floor" to 4,
            "fifth floor" to 5
        )

        val o1 = floorOrder[f1.lowercase()] ?: 100
        val o2 = floorOrder[f2.lowercase()] ?: 100

        return if (o1 != o2) {
            o1.compareTo(o2)
        } else {
            f1.compareTo(f2, ignoreCase = true)
        }
    }
}
