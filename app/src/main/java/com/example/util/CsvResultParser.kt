package com.example.util

import com.example.data.model.GradeCalculator
import com.example.data.model.SubjectMark

data class ParsedResultRow(
    val rollNumber: String,
    val examName: String,
    val subjects: List<SubjectMark>,
    val totalMarks: Int,
    val maxTotalMarks: Int,
    val percentage: Double,
    val grade: String
)

data class CsvParseOutput(
    val rows: List<ParsedResultRow>,
    val errors: List<String>
)

object CsvResultParser {

    /**
     * Supports wide CSV format:
     * roll_number,exam_name,Hindi,English,Maths,Science,Social
     * 101,Annual Exam 2026,88,92,95,89,84
     *
     * Also supports 6-column minimal format without exam_name:
     * roll_number,Hindi,English,Maths,Science,Social
     */
    fun parse(csvContent: String, defaultExamName: String = "Annual Exam 2026"): CsvParseOutput {
        val lines = csvContent
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (lines.size < 2) {
            return CsvParseOutput(emptyList(), listOf("CSV must contain a header row and at least one student row."))
        }

        val headers = lines.first().split(",").map { it.trim() }
        if (headers.size < 3) {
            return CsvParseOutput(emptyList(), listOf("Header must include roll_number and at least one subject column."))
        }

        val hasExamColumn = headers.getOrNull(1)?.equals("exam_name", ignoreCase = true) == true ||
            headers.getOrNull(1)?.equals("exam", ignoreCase = true) == true
        val subjectStartIndex = if (hasExamColumn) 2 else 1
        val subjectNames = headers.drop(subjectStartIndex)

        val parsed = mutableListOf<ParsedResultRow>()
        val errors = mutableListOf<String>()

        lines.drop(1).forEachIndexed { rowIdx, line ->
            val cols = line.split(",").map { it.trim() }
            val rollNumber = cols.getOrNull(0).orEmpty()
            if (rollNumber.isBlank()) {
                errors.add("Row ${rowIdx + 2}: missing roll number.")
                return@forEachIndexed
            }

            val examName = if (hasExamColumn) {
                cols.getOrNull(1)?.takeIf { it.isNotBlank() } ?: defaultExamName
            } else {
                defaultExamName
            }

            val marksList = mutableListOf<SubjectMark>()
            subjectNames.forEachIndexed { sIdx, subject ->
                val rawMark = cols.getOrNull(subjectStartIndex + sIdx)?.toIntOrNull()
                if (rawMark == null) {
                    errors.add("Row ${rowIdx + 2} ($rollNumber): invalid mark for $subject.")
                } else {
                    marksList.add(SubjectMark(subject = subject, marks = rawMark.coerceIn(0, 100), maxMarks = 100))
                }
            }

            if (marksList.isNotEmpty()) {
                val total = marksList.sumOf { it.marks }
                val maxTotal = marksList.sumOf { it.maxMarks }
                val percentage = if (maxTotal > 0) (total * 100.0) / maxTotal else 0.0
                val grade = GradeCalculator.computeGrade(percentage)
                parsed.add(
                    ParsedResultRow(
                        rollNumber = rollNumber,
                        examName = examName,
                        subjects = marksList,
                        totalMarks = total,
                        maxTotalMarks = maxTotal,
                        percentage = percentage,
                        grade = grade
                    )
                )
            }
        }

        return CsvParseOutput(parsed, errors)
    }
}
