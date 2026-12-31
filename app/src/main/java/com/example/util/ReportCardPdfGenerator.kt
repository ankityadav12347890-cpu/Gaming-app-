package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.ResultEntity
import com.example.data.model.SubjectMark
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GeneratedPdfResult(
    val file: File,
    val contentUri: Uri
)

object ReportCardPdfGenerator {

    fun generateReportCardPdf(
        context: Context,
        schoolName: String,
        result: ResultEntity
    ): GeneratedPdfResult {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 @ 72dpi
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val headerBgPaint = Paint().apply { color = Color.rgb(29, 61, 99) }
        val accentPaint = Paint().apply { color = Color.rgb(217, 119, 6) }
        val borderPaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val rowAltPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(254, 243, 199)
            textSize = 12f
        }
        val sectionTitlePaint = Paint().apply {
            color = Color.rgb(29, 61, 99)
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val labelPaint = Paint().apply {
            color = Color.rgb(71, 85, 105)
            textSize = 11.5f
        }
        val valuePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Top Banner
        canvas.drawRect(0f, 0f, 595f, 110f, headerBgPaint)
        canvas.drawRect(0f, 110f, 595f, 116f, accentPaint)
        canvas.drawText(schoolName.uppercase(Locale.getDefault()), 36f, 48f, titlePaint)
        canvas.drawText("OFFICIAL PROGRESS REPORT CARD  •  ${result.examName}", 36f, 76f, subtitlePaint)

        // Student Info Box
        canvas.drawRect(36f, 140f, 559f, 235f, borderPaint)
        canvas.drawText("STUDENT DETAILS / विद्यार्थी विवरण", 50f, 162f, sectionTitlePaint)
        canvas.drawText("Student Name:", 50f, 186f, labelPaint)
        canvas.drawText(result.studentName, 155f, 186f, valuePaint)
        canvas.drawText("Roll Number:", 340f, 186f, labelPaint)
        canvas.drawText(result.rollNumber, 430f, 186f, valuePaint)

        canvas.drawText("Class:", 50f, 212f, labelPaint)
        canvas.drawText(result.className, 155f, 212f, valuePaint)
        canvas.drawText("Date of Birth:", 340f, 212f, labelPaint)
        canvas.drawText(result.dob, 430f, 212f, valuePaint)

        // Marks Table Header
        var y = 270f
        canvas.drawRect(36f, y, 559f, y + 30f, headerBgPaint)
        val tableHeaderPaint = Paint(titlePaint).apply { textSize = 12f }
        canvas.drawText("SUBJECT", 50f, y + 20f, tableHeaderPaint)
        canvas.drawText("MAX MARKS", 290f, y + 20f, tableHeaderPaint)
        canvas.drawText("OBTAINED", 400f, y + 20f, tableHeaderPaint)
        canvas.drawText("STATUS", 490f, y + 20f, tableHeaderPaint)
        y += 30f

        val subjects = SubjectMark.listFromJson(result.subjectMarksJson)
        subjects.forEachIndexed { index, subject ->
            if (index % 2 == 1) {
                canvas.drawRect(36f, y, 559f, y + 28f, rowAltPaint)
            }
            canvas.drawRect(36f, y, 559f, y + 28f, borderPaint)
            canvas.drawText(subject.subject, 50f, y + 18f, valuePaint)
            canvas.drawText(subject.maxMarks.toString(), 310f, y + 18f, labelPaint)
            canvas.drawText(subject.marks.toString(), 420f, y + 18f, valuePaint)
            val pass = if (subject.marks >= (subject.maxMarks * 0.33)) "PASS" else "FAIL"
            canvas.drawText(pass, 492f, y + 18f, labelPaint)
            y += 28f
        }

        // Summary Box
        y += 24f
        canvas.drawRect(36f, y, 559f, y + 72f, borderPaint)
        canvas.drawText("Total Marks:", 50f, y + 26f, labelPaint)
        canvas.drawText("${result.totalMarks} / ${result.maxTotalMarks}", 150f, y + 26f, valuePaint)
        canvas.drawText("Percentage:", 280f, y + 26f, labelPaint)
        canvas.drawText(String.format(Locale.getDefault(), "%.1f%%", result.percentage), 365f, y + 26f, valuePaint)
        canvas.drawText("Grade:", 445f, y + 26f, labelPaint)
        canvas.drawText(result.grade, 495f, y + 26f, valuePaint)

        val overallStatus = if (result.percentage >= 33.0) "PROMOTED / PASSED" else "NEEDS IMPROVEMENT"
        canvas.drawText("Result Status:", 50f, y + 54f, labelPaint)
        canvas.drawText(overallStatus, 150f, y + 54f, sectionTitlePaint)

        // Footer & Signatures
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date())
        canvas.drawText("Generated on $dateStr", 36f, 780f, labelPaint)
        canvas.drawText("Class Teacher Signature", 240f, 780f, labelPaint)
        canvas.drawText("Principal Signature", 435f, 780f, labelPaint)

        pdfDocument.finishPage(page)

        val dir = File(context.cacheDir, "report_cards").apply { mkdirs() }
        val safeRoll = result.rollNumber.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(dir, "ReportCard_${safeRoll}.pdf")
        FileOutputStream(outFile).use { fos ->
            pdfDocument.writeTo(fos)
        }
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        return GeneratedPdfResult(file = outFile, contentUri = uri)
    }
}
