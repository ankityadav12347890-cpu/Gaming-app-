package com.example.data.repository

import com.example.data.local.AttendanceEntity
import com.example.data.local.FeeEntity
import com.example.data.local.FeeWithStudentAndParent
import com.example.data.local.ParentEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.ResultEntity
import com.example.data.local.SchoolDao
import com.example.data.local.SmsLogEntity
import com.example.data.local.StudentEntity
import com.example.data.local.StudentWithParent
import com.example.data.model.GradeCalculator
import com.example.data.model.SubjectMark
import com.example.data.preferences.SchoolPreferences
import com.example.data.preferences.SchoolSettings
import com.example.data.remote.PaymentGatewayService
import com.example.data.remote.SmsGatewayService
import com.example.util.CsvResultParser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class AdmissionSubmissionResult(
    val studentId: Long,
    val rollNumber: String,
    val smsStatus: String,
    val smsDetails: String
)

data class FeeJobSummary(
    val evaluatedCount: Int,
    val remindersSentCount: Int,
    val details: String
)

data class AttendanceJobSummary(
    val alertsSentCount: Int,
    val details: String
)

data class CsvUploadSummary(
    val savedCount: Int,
    val skippedWarnings: List<String>
)

class SchoolRepository(
    private val dao: SchoolDao,
    private val preferences: SchoolPreferences,
    private val smsGateway: SmsGatewayService = SmsGatewayService(),
    private val paymentGateway: PaymentGatewayService = PaymentGatewayService()
) {
    val settingsFlow: Flow<SchoolSettings> = preferences.settings
    val studentsFlow: Flow<List<StudentWithParent>> = dao.observeStudentsWithParents()
    val classesFlow: Flow<List<String>> = dao.observeClasses()
    val feesFlow: Flow<List<FeeWithStudentAndParent>> = dao.observeFeesWithDetails()
    val paymentsFlow: Flow<List<PaymentEntity>> = dao.observePayments()
    val resultsFlow: Flow<List<ResultEntity>> = dao.observeAllResults()
    val smsLogsFlow: Flow<List<SmsLogEntity>> = dao.observeSmsLogs()

    fun observeAttendanceForDate(date: String): Flow<List<AttendanceEntity>> =
        dao.observeAttendanceForDate(date)

    fun isSmsConfigured(): Boolean = smsGateway.isConfigured()
    fun isPaymentConfigured(): Boolean = paymentGateway.isConfigured()

    suspend fun submitAdmission(
        studentName: String,
        dob: String,
        className: String,
        parentName: String,
        parentMobile: String,
        address: String
    ): Result<AdmissionSubmissionResult> {
        return try {
            val cleanMobile = SmsGatewayService.normalizeIndianMobile(parentMobile)
            require(studentName.isNotBlank()) { "Student name is required" }
            require(dob.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "DOB must be YYYY-MM-DD" }
            require(className.isNotBlank()) { "Class is required" }
            require(parentName.isNotBlank()) { "Parent name is required" }
            require(cleanMobile.length == 10) { "Parent mobile must be a valid 10-digit Indian number" }
            require(address.isNotBlank()) { "Address is required" }

            val existingParent = dao.getParentByMobile(cleanMobile)
            val parentId = existingParent?.id ?: dao.insertParent(
                ParentEntity(
                    name = parentName.trim(),
                    mobile = cleanMobile,
                    address = address.trim()
                )
            )

            val existingCount = dao.getStudentCount()
            val rollNumber = generateUniqueRollNumber(className, existingCount + 1)

            val studentId = dao.insertStudent(
                StudentEntity(
                    rollNumber = rollNumber,
                    name = studentName.trim(),
                    dob = dob.trim(),
                    className = className.trim(),
                    section = "A",
                    parentId = parentId,
                    admissionStatus = "CONFIRMED"
                )
            )

            val currentSettings = preferences.settings.first()
            val smsBody = currentSettings.admissionSmsTemplate
                .replace("[student]", studentName.trim(), ignoreCase = true)
                .replace("[class]", className.trim(), ignoreCase = true)
                .replace("[roll]", rollNumber, ignoreCase = true)

            val smsResult = smsGateway.sendSms(
                mobile = cleanMobile,
                message = smsBody,
                studentName = studentName.trim()
            )

            dao.insertSmsLog(
                SmsLogEntity(
                    category = "ADMISSION",
                    recipientName = parentName.trim(),
                    mobile = cleanMobile,
                    message = smsBody,
                    provider = smsResult.provider,
                    status = smsResult.status,
                    details = smsResult.details
                )
            )

            Result.success(
                AdmissionSubmissionResult(
                    studentId = studentId,
                    rollNumber = rollNumber,
                    smsStatus = smsResult.status,
                    smsDetails = smsResult.details
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun generateUniqueRollNumber(className: String, sequenceSeed: Int): String {
        val classDigits = className.filter { it.isDigit() }.ifBlank { "1" }
        var seq = sequenceSeed
        while (true) {
            val candidate = "${classDigits}${String.format(Locale.US, "%02d", seq)}"
            if (dao.getStudentByRollNumber(candidate) == null) return candidate
            seq++
        }
    }

    suspend fun assignFee(
        title: String,
        amountInr: Double,
        dueDate: String,
        targetClassName: String?,
        targetStudentId: Long?
    ): Result<Int> {
        return try {
            require(title.isNotBlank()) { "Fee title is required" }
            require(amountInr > 0.0) { "Amount must be greater than zero" }
            require(dueDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Due date must be YYYY-MM-DD" }

            val targets: List<StudentWithParent> = when {
                targetStudentId != null -> listOfNotNull(dao.getStudentById(targetStudentId))
                !targetClassName.isNullOrBlank() && targetClassName != "ALL" -> dao.getStudentsByClass(targetClassName)
                else -> dao.getAllStudentsOnce()
            }

            if (targets.isEmpty()) {
                return Result.failure(IllegalStateException("No matching students found for this fee assignment."))
            }

            val settings = preferences.settings.first()
            var created = 0
            targets.forEach { item ->
                val feeId = dao.insertFee(
                    FeeEntity(
                        studentId = item.student.id,
                        className = item.student.className,
                        title = title.trim(),
                        amountInr = amountInr,
                        dueDate = dueDate.trim(),
                        status = "PENDING"
                    )
                )
                val link = paymentGateway.createUpiPaymentLink(
                    feeId = feeId,
                    studentName = item.student.name,
                    parentName = item.parent.name,
                    parentMobile = item.parent.mobile,
                    amountInr = amountInr,
                    description = title.trim(),
                    schoolName = settings.schoolName
                )
                dao.updateFeeReminderMetadata(
                    feeId = feeId,
                    sentDate = "",
                    linkId = link.linkId,
                    linkUrl = link.paymentUrl
                )
                created++
            }
            Result.success(created)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Daily scheduled job: sends reminder 3 days before due date and on the due date
     * with a UPI / Razorpay / Paytm payment link.
     * When [forceCheckAllPending] is true (manual admin trigger), it also sends for
     * due-soon fees even if triggered on-demand, while regular daily mode enforces 3-day & 0-day rule.
     */
    suspend fun runFeeReminderJob(forceSendDueSoon: Boolean = false): FeeJobSummary {
        val todayStr = todayIsoDate()
        val unpaid = dao.getUnpaidFeesOnce()
        val settings = preferences.settings.first()
        var sentCount = 0

        unpaid.forEach { entry ->
            val daysRemaining = daysBetweenIso(todayStr, entry.fee.dueDate) ?: return@forEach
            val matchesSchedule = daysRemaining == 3L || daysRemaining == 0L
            val shouldSend = if (forceSendDueSoon) {
                (daysRemaining in 0L..3L) || entry.fee.lastReminderSentDate.isNullOrBlank()
            } else {
                matchesSchedule && entry.fee.lastReminderSentDate != todayStr
            }

            if (shouldSend) {
                val link = if (!entry.fee.paymentLinkUrl.isNullOrBlank() && !entry.fee.paymentLinkId.isNullOrBlank()) {
                    com.example.data.remote.PaymentLinkResult(
                        gateway = "UPI",
                        linkId = entry.fee.paymentLinkId,
                        paymentUrl = entry.fee.paymentLinkUrl,
                        isLiveGateway = false,
                        details = "Reused payment link"
                    )
                } else {
                    paymentGateway.createUpiPaymentLink(
                        feeId = entry.fee.id,
                        studentName = entry.studentWithParent.student.name,
                        parentName = entry.studentWithParent.parent.name,
                        parentMobile = entry.studentWithParent.parent.mobile,
                        amountInr = entry.fee.amountInr,
                        description = entry.fee.title,
                        schoolName = settings.schoolName
                    )
                }

                val smsBody = settings.feeReminderTemplate
                    .replace("[amount]", String.format(Locale.US, "%.0f", entry.fee.amountInr), ignoreCase = true)
                    .replace("[student]", entry.studentWithParent.student.name, ignoreCase = true)
                    .replace("[dueDate]", entry.fee.dueDate, ignoreCase = true)
                    .replace("[link]", link.paymentUrl, ignoreCase = true)

                val smsResult = smsGateway.sendSms(
                    mobile = entry.studentWithParent.parent.mobile,
                    message = smsBody,
                    studentName = entry.studentWithParent.student.name,
                    amount = String.format(Locale.US, "%.0f", entry.fee.amountInr),
                    dueDate = entry.fee.dueDate,
                    link = link.paymentUrl
                )

                dao.updateFeeReminderMetadata(
                    feeId = entry.fee.id,
                    sentDate = todayStr,
                    linkId = link.linkId,
                    linkUrl = link.paymentUrl
                )

                dao.insertSmsLog(
                    SmsLogEntity(
                        category = "FEE_REMINDER",
                        recipientName = entry.studentWithParent.parent.name,
                        mobile = entry.studentWithParent.parent.mobile,
                        message = smsBody,
                        provider = smsResult.provider,
                        status = smsResult.status,
                        details = "Due in $daysRemaining day(s). ${smsResult.details}"
                    )
                )
                sentCount++
            }
        }

        val summaryText = "Checked ${unpaid.size} pending fees; dispatched $sentCount UPI reminder(s)."
        return FeeJobSummary(unpaid.size, sentCount, summaryText)
    }

    /**
     * Handles payment gateway webhook callback (`payment_link.paid`):
     * verifies signature, marks fee PAID, logs PaymentEntity, and sends SMS receipt.
     */
    suspend fun handlePaymentWebhook(
        feeId: Long? = null,
        paymentLinkId: String? = null,
        gatewayPaymentId: String = "pay_${UUID.randomUUID().toString().take(12)}",
        gatewayName: String = "RAZORPAY_UPI",
        rawPayload: String = "",
        signature: String = "verified"
    ): Result<PaymentEntity> {
        return try {
            if (rawPayload.isNotBlank() && !paymentGateway.verifyWebhookSignature(rawPayload, signature)) {
                return Result.failure(SecurityException("Invalid payment webhook HMAC signature."))
            }

            val targetFee = when {
                feeId != null -> dao.getFeeById(feeId)
                !paymentLinkId.isNullOrBlank() -> dao.getFeeByPaymentLinkId(paymentLinkId)
                else -> null
            } ?: return Result.failure(IllegalArgumentException("Matching fee record not found."))

            dao.updateFeeStatus(targetFee.fee.id, "PAID")

            val settings = preferences.settings.first()
            val receiptBody = settings.paymentReceiptTemplate
                .replace("[amount]", String.format(Locale.US, "%.0f", targetFee.fee.amountInr), ignoreCase = true)
                .replace("[student]", targetFee.studentWithParent.student.name, ignoreCase = true)
                .replace("[paymentId]", gatewayPaymentId, ignoreCase = true)

            val smsResult = smsGateway.sendSms(
                mobile = targetFee.studentWithParent.parent.mobile,
                message = receiptBody,
                studentName = targetFee.studentWithParent.student.name,
                amount = String.format(Locale.US, "%.0f", targetFee.fee.amountInr)
            )

            dao.insertSmsLog(
                SmsLogEntity(
                    category = "FEE_RECEIPT",
                    recipientName = targetFee.studentWithParent.parent.name,
                    mobile = targetFee.studentWithParent.parent.mobile,
                    message = receiptBody,
                    provider = smsResult.provider,
                    status = smsResult.status,
                    details = smsResult.details
                )
            )

            val payment = PaymentEntity(
                feeId = targetFee.fee.id,
                studentId = targetFee.studentWithParent.student.id,
                parentId = targetFee.studentWithParent.parent.id,
                amountInr = targetFee.fee.amountInr,
                gateway = gatewayName,
                gatewayPaymentId = gatewayPaymentId,
                paymentLinkId = targetFee.fee.paymentLinkId ?: "direct",
                status = "SUCCESS",
                receiptSent = true
            )
            val id = dao.insertPayment(payment)
            Result.success(payment.copy(id = id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markAttendance(
        student: StudentEntity,
        date: String,
        status: String,
        markedBy: String
    ) {
        dao.upsertAttendance(
            AttendanceEntity(
                studentId = student.id,
                className = student.className,
                date = date,
                status = status,
                markedBy = markedBy.ifBlank { "Class Teacher" },
                alertSent = false
            )
        )
    }

    /**
     * Scheduled at 10:00 AM daily: sends "[Student] is Present/Absent today." to every parent
     * whose child's attendance was marked for today and alert hasn't been sent yet.
     */
    suspend fun runDailyAttendanceAlertJob(date: String = todayIsoDate()): AttendanceJobSummary {
        val pending = dao.getPendingAttendanceAlerts(date)
        val settings = preferences.settings.first()
        var sentCount = 0

        pending.forEach { record ->
            val details = dao.getStudentById(record.studentId) ?: return@forEach
            val readableStatus = if (record.status.equals("PRESENT", ignoreCase = true)) "Present" else "Absent"
            val smsBody = settings.attendanceSmsTemplate
                .replace("[Student]", details.student.name, ignoreCase = true)
                .replace("[Status]", readableStatus, ignoreCase = true)

            val smsResult = smsGateway.sendSms(
                mobile = details.parent.mobile,
                message = smsBody,
                studentName = details.student.name
            )

            dao.insertSmsLog(
                SmsLogEntity(
                    category = "ATTENDANCE",
                    recipientName = details.parent.name,
                    mobile = details.parent.mobile,
                    message = smsBody,
                    provider = smsResult.provider,
                    status = smsResult.status,
                    details = "Date $date • ${smsResult.details}"
                )
            )
            dao.markAttendanceAlertSent(record.id)
            sentCount++
        }

        return AttendanceJobSummary(
            alertsSentCount = sentCount,
            details = "Sent $sentCount attendance SMS alert(s) for $date."
        )
    }

    suspend fun saveManualResult(
        rollNumber: String,
        examName: String,
        subjects: List<SubjectMark>
    ): Result<ResultEntity> {
        return try {
            val studentWithParent = dao.getStudentByRollNumber(rollNumber.trim())
                ?: return Result.failure(IllegalArgumentException("No student found with Roll No: $rollNumber"))
            require(subjects.isNotEmpty()) { "At least one subject mark is required" }

            val total = subjects.sumOf { it.marks }
            val maxTotal = subjects.sumOf { it.maxMarks }
            val pct = if (maxTotal > 0) (total * 100.0) / maxTotal else 0.0
            val grade = GradeCalculator.computeGrade(pct)

            val entity = ResultEntity(
                studentId = studentWithParent.student.id,
                rollNumber = studentWithParent.student.rollNumber,
                studentName = studentWithParent.student.name,
                dob = studentWithParent.student.dob,
                className = studentWithParent.student.className,
                examName = examName.ifBlank { "Annual Exam 2026" },
                subjectMarksJson = SubjectMark.listToJson(subjects),
                totalMarks = total,
                maxTotalMarks = maxTotal,
                percentage = pct,
                grade = grade
            )
            val id = dao.upsertResult(entity)
            Result.success(entity.copy(id = id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadResultsCsv(csvContent: String, defaultExamName: String): Result<CsvUploadSummary> {
        return try {
            val parsed = CsvResultParser.parse(csvContent, defaultExamName)
            val warnings = parsed.errors.toMutableList()
            var saved = 0

            parsed.rows.forEach { row ->
                val studentWithParent = dao.getStudentByRollNumber(row.rollNumber)
                if (studentWithParent == null) {
                    warnings.add("Skipped Roll No ${row.rollNumber}: student not enrolled yet.")
                } else {
                    dao.upsertResult(
                        ResultEntity(
                            studentId = studentWithParent.student.id,
                            rollNumber = studentWithParent.student.rollNumber,
                            studentName = studentWithParent.student.name,
                            dob = studentWithParent.student.dob,
                            className = studentWithParent.student.className,
                            examName = row.examName,
                            subjectMarksJson = SubjectMark.listToJson(row.subjects),
                            totalMarks = row.totalMarks,
                            maxTotalMarks = row.maxTotalMarks,
                            percentage = row.percentage,
                            grade = row.grade
                        )
                    )
                    saved++
                }
            }
            Result.success(CsvUploadSummary(saved, warnings))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun lookupPublicReportCard(rollNumber: String, dob: String): ResultEntity? {
        return dao.lookupResultByRollAndDob(rollNumber.trim(), dob.trim())
    }

    /**
     * Explicit user-initiated demo loader so school administrators can test all 4 workflows
     * (Admissions, 3-day/due-date Fee Reminders + UPI webhook, Attendance Alerts, Report Card lookup)
     * immediately without typing every row manually.
     */
    suspend fun loadSampleSchoolRecords(): Int {
        if (dao.getStudentCount() > 0) return 0
        val today = todayIsoDate()
        val inThreeDays = addDaysToIsoDate(today, 3)

        val sampleAdmissions = listOf(
            listOf("Aarav Sharma", "2014-05-12", "Class 5", "Rajesh Sharma", "9876543210", "14 Civil Lines, Jaipur"),
            listOf("Ananya Verma", "2014-08-21", "Class 5", "Sunita Verma", "9811223344", "22 Shastri Nagar, Lucknow"),
            listOf("Vivaan Patel", "2013-11-04", "Class 6", "Mahesh Patel", "9820112233", "9 Navrangpura, Ahmedabad"),
            listOf("Diya Singh", "2012-03-17", "Class 7", "Vikram Singh", "9765432109", "41 Gomti Nagar, Lucknow"),
            listOf("Kabir Gupta", "2011-07-09", "Class 8", "Neha Gupta", "9899001122", "8 Model Town, Delhi")
        )

        val insertedStudents = mutableListOf<StudentWithParent>()
        sampleAdmissions.forEach { row ->
            val pId = dao.insertParent(
                ParentEntity(name = row[3], mobile = row[4], address = row[5])
            )
            val roll = generateUniqueRollNumber(row[2], insertedStudents.size + 1)
            val sId = dao.insertStudent(
                StudentEntity(
                    rollNumber = roll,
                    name = row[0],
                    dob = row[1],
                    className = row[2],
                    parentId = pId,
                    admissionStatus = "CONFIRMED"
                )
            )
            dao.getStudentById(sId)?.let { insertedStudents.add(it) }
        }

        // Assign fees due today & in 3 days so Admin can test daily reminder scheduler right away
        insertedStudents.forEachIndexed { idx, swp ->
            val due = if (idx % 2 == 0) inThreeDays else today
            val amount = if (swp.student.className == "Class 5") 4500.0 else 5500.0
            val feeId = dao.insertFee(
                FeeEntity(
                    studentId = swp.student.id,
                    className = swp.student.className,
                    title = "Term 2 Tuition Fee",
                    amountInr = amount,
                    dueDate = due,
                    status = "PENDING"
                )
            )
            val link = paymentGateway.createUpiPaymentLink(
                feeId = feeId,
                studentName = swp.student.name,
                parentName = swp.parent.name,
                parentMobile = swp.parent.mobile,
                amountInr = amount,
                description = "Term 2 Tuition Fee",
                schoolName = "Vidya Bharti Public School"
            )
            dao.updateFeeReminderMetadata(feeId, "", link.linkId, link.paymentUrl)

            // Publish sample report card for the first 3 students
            if (idx < 3) {
                val marks = listOf(
                    SubjectMark("Hindi", 86 + idx, 100),
                    SubjectMark("English", 82 + idx * 2, 100),
                    SubjectMark("Mathematics", 91 - idx, 100),
                    SubjectMark("Science", 88 + idx, 100),
                    SubjectMark("Social Studies", 84 + idx, 100)
                )
                val total = marks.sumOf { it.marks }
                val pct = total / 5.0
                dao.upsertResult(
                    ResultEntity(
                        studentId = swp.student.id,
                        rollNumber = swp.student.rollNumber,
                        studentName = swp.student.name,
                        dob = swp.student.dob,
                        className = swp.student.className,
                        examName = "Annual Exam 2026",
                        subjectMarksJson = SubjectMark.listToJson(marks),
                        totalMarks = total,
                        maxTotalMarks = 500,
                        percentage = pct,
                        grade = GradeCalculator.computeGrade(pct)
                    )
                )
            }
        }

        return insertedStudents.size
    }

    companion object {
        fun todayIsoDate(): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        }

        fun addDaysToIsoDate(isoDate: String, days: Int): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.time = sdf.parse(isoDate) ?: Date()
            cal.add(Calendar.DAY_OF_YEAR, days)
            return sdf.format(cal.time)
        }

        fun daysBetweenIso(fromIso: String, toIso: String): Long? {
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val d1 = sdf.parse(fromIso) ?: return null
                val d2 = sdf.parse(toIso) ?: return null
                TimeUnit.MILLISECONDS.toDays(d2.time - d1.time)
            } catch (_: Exception) {
                null
            }
        }
    }
}
