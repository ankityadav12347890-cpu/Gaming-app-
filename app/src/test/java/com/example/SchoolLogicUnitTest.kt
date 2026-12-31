package com.example

import com.example.data.model.GradeCalculator
import com.example.data.remote.SmsGatewayService
import com.example.data.repository.SchoolRepository
import com.example.util.CsvResultParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolLogicUnitTest {

    @Test
    fun csvParserParsesWideFormatCorrectly() {
        val csv = """
            roll_number,exam_name,Hindi,English,Maths,Science,Social
            501,Annual Exam 2026,90,85,95,88,82
            502,Annual Exam 2026,70,75,80,72,73
        """.trimIndent()

        val output = CsvResultParser.parse(csv)
        assertTrue(output.errors.isEmpty())
        assertEquals(2, output.rows.size)
        assertEquals("501", output.rows[0].rollNumber)
        assertEquals(440, output.rows[0].totalMarks)
        assertEquals(88.0, output.rows[0].percentage, 0.01)
        assertEquals("A2", output.rows[0].grade)
    }

    @Test
    fun dateDifferenceCalculatesThreeDayAndDueDateCorrectly() {
        assertEquals(3L, SchoolRepository.daysBetweenIso("2026-12-05", "2026-12-08"))
        assertEquals(0L, SchoolRepository.daysBetweenIso("2026-12-05", "2026-12-05"))
    }

    @Test
    fun mobileNormalizationStripsCountryPrefix() {
        assertEquals("9876543210", SmsGatewayService.normalizeIndianMobile("+91 98765-43210"))
        assertEquals("9876543210", SmsGatewayService.normalizeIndianMobile("09876543210"))
    }

    @Test
    fun gradeCalculatorAssignsExpectedGrades() {
        assertEquals("A1", GradeCalculator.computeGrade(94.0))
        assertEquals("B1", GradeCalculator.computeGrade(74.0))
        assertEquals("D", GradeCalculator.computeGrade(35.0))
    }
}
