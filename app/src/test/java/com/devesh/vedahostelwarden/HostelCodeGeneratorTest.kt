package com.devesh.vedahostelwarden

import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.util.HostelCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class HostelCodeGeneratorTest {

    @Test
    fun generatedCodesAlwaysMatchContractRegex() {
        val sampleNames = listOf(
            "Charak Bhawan",
            "A",
            "AB",
            "",
            "!!! ---",
            "Very Long Hostel Name With Numbers 12345",
            "Block-A_Hostel 2"
        )

        repeat(25) {
            for (name in sampleNames) {
                val code = HostelCodeGenerator.generate(name)
                assertTrue("Expected valid code for '$name', got '$code'", HostelCodeGenerator.isValid(code))
                assertEquals(code.uppercase(), code)
                assertTrue(code.length in 4..32)
            }
        }
    }

    @Test
    fun buildPrefixNormalizesAndCapsAtSixChars() {
        assertEquals("CHARAK", HostelCodeGenerator.buildPrefix("Charak Bhawan"))
        assertEquals("AB", HostelCodeGenerator.buildPrefix("a-b"))
        assertEquals("VEDA", HostelCodeGenerator.buildPrefix(""))
        assertEquals("VEDA", HostelCodeGenerator.buildPrefix("   ---  "))
        assertEquals("NEWBLO", HostelCodeGenerator.buildPrefix("New Block 9"))
    }

    @Test
    fun randomSuffixExcludesAmbiguousCharacters() {
        val ambiguous = setOf('0', 'O', '1', 'I')
        val rng = Random(42L)
        repeat(100) {
            val code = HostelCodeGenerator.generate("Sardar", rng)
            val suffix = code.substring(6)
            assertEquals(4, suffix.length)
            assertTrue("Suffix '$suffix' contains ambiguous char", suffix.none { it in ambiguous })
        }
    }

    @Test
    fun normalizeAndIsValidHandleEdgeCases() {
        assertEquals("CHARAK4829", HostelCodeGenerator.normalize("  charak4829  "))
        assertTrue(HostelCodeGenerator.isValid("CHARAK4829"))
        assertTrue(HostelCodeGenerator.isValid("AB-23"))
        assertTrue(HostelCodeGenerator.isValid("A_B9"))
        assertFalse(HostelCodeGenerator.isValid("AB"))
        assertFalse(HostelCodeGenerator.isValid("BAD CODE"))
        assertFalse(HostelCodeGenerator.isValid("CODE@123"))
        assertFalse(HostelCodeGenerator.isValid("A".repeat(33)))
    }

    @Test
    fun selfJoinedStudentSortingHandlesBlankRollNumbers() {
        val students = listOf(
            Student(studentId = "3", fullName = "Zoya Khan", rollNumber = ""),
            Student(studentId = "1", fullName = "Aarav Verma", rollNumber = "CS002"),
            Student(studentId = "4", fullName = "Ananya Singh", rollNumber = ""),
            Student(studentId = "2", fullName = "Rohan Das", rollNumber = "CS001")
        )

        val sorted = students.sortedWith(
            compareBy<Student>(
                { if (it.rollNumber.isBlank()) 1 else 0 },
                { it.rollNumber.uppercase() },
                { it.fullName.lowercase() }
            )
        )

        assertEquals(listOf("2", "1", "4", "3"), sorted.map { it.studentId })
    }
}
