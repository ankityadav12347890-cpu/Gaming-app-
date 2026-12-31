package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VidyaSetuApplication
import com.example.data.local.AttendanceEntity
import com.example.data.local.FeeWithStudentAndParent
import com.example.data.local.PaymentEntity
import com.example.data.local.ResultEntity
import com.example.data.local.SmsLogEntity
import com.example.data.local.StudentEntity
import com.example.data.local.StudentWithParent
import com.example.data.model.AppLanguage
import com.example.data.model.SubjectMark
import com.example.data.model.UserRole
import com.example.data.preferences.SchoolSettings
import com.example.data.repository.SchoolRepository
import com.example.util.GeneratedPdfResult
import com.example.util.ReportCardPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BannerFeedback(
    val message: String,
    val isError: Boolean = false
)

class SchoolViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VidyaSetuApplication
    private val repository: SchoolRepository = app.repository
    private val preferences = app.preferences

    val todayDate: String = SchoolRepository.todayIsoDate()

    val settings: StateFlow<SchoolSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SchoolSettings())

    val students: StateFlow<List<StudentWithParent>> = repository.studentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val classes: StateFlow<List<String>> = repository.classesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val fees: StateFlow<List<FeeWithStudentAndParent>> = repository.feesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repository.paymentsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val results: StateFlow<List<ResultEntity>> = repository.resultsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val smsLogs: StateFlow<List<SmsLogEntity>> = repository.smsLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayAttendance: StateFlow<List<AttendanceEntity>> = repository.observeAttendanceForDate(todayDate)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _publicResult = MutableStateFlow<ResultEntity?>(null)
    val publicResult: StateFlow<ResultEntity?> = _publicResult.asStateFlow()

    private val _resultNotFound = MutableStateFlow(false)
    val resultNotFound: StateFlow<Boolean> = _resultNotFound.asStateFlow()

    private val _feedback = MutableStateFlow<BannerFeedback?>(null)
    val feedback: StateFlow<BannerFeedback?> = _feedback.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun isSmsConfigured(): Boolean = repository.isSmsConfigured()
    fun isPaymentConfigured(): Boolean = repository.isPaymentConfigured()

    fun clearFeedback() {
        _feedback.value = null
    }

    fun toggleLanguage() {
        viewModelScope.launch {
            val next = if (settings.value.language == AppLanguage.ENGLISH) {
                AppLanguage.HINDI
            } else {
                AppLanguage.ENGLISH
            }
            preferences.setLanguage(next)
        }
    }

    fun signInStaff(role: UserRole, name: String, pin: String): Boolean {
        val valid = when (role) {
            UserRole.TEACHER -> pin.trim() == "1234"
            UserRole.ADMIN -> pin.trim() == "9999"
            UserRole.PARENT -> true
        }
        if (!valid) return false

        viewModelScope.launch {
            val resolvedName = name.trim().ifBlank {
                if (role == UserRole.ADMIN) "Principal / Admin" else "Class Teacher"
            }
            preferences.setStaffSession(role, resolvedName)
        }
        return true
    }

    fun signOut() {
        viewModelScope.launch {
            preferences.logoutToParent()
        }
    }

    fun submitAdmission(
        studentName: String,
        dob: String,
        className: String,
        parentName: String,
        parentMobile: String,
        address: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitAdmission(
                studentName = studentName,
                dob = dob,
                className = className,
                parentName = parentName,
                parentMobile = parentMobile,
                address = address
            )
            _isBusy.value = false
            res.onSuccess { info ->
                _feedback.value = BannerFeedback(
                    "Admission saved (Roll No: ${info.rollNumber}). SMS status: ${info.smsStatus} — ${info.smsDetails}",
                    isError = false
                )
                onSuccess()
            }.onFailure { err ->
                _feedback.value = BannerFeedback(
                    err.localizedMessage ?: "Failed to submit admission.",
                    isError = true
                )
            }
        }
    }

    fun assignFee(
        title: String,
        amountText: String,
        dueDate: String,
        targetClassName: String?,
        targetStudentId: Long?
    ) {
        val amount = amountText.toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _feedback.value = BannerFeedback("Enter a valid fee amount in INR.", isError = true)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.assignFee(
                title = title,
                amountInr = amount,
                dueDate = dueDate,
                targetClassName = targetClassName,
                targetStudentId = targetStudentId
            )
            _isBusy.value = false
            res.onSuccess { count ->
                _feedback.value = BannerFeedback(
                    "Assigned fee with UPI payment link to $count student(s).",
                    isError = false
                )
            }.onFailure { err ->
                _feedback.value = BannerFeedback(
                    err.localizedMessage ?: "Failed to assign fee.",
                    isError = true
                )
            }
        }
    }

    fun runFeeRemindersNow() {
        viewModelScope.launch {
            _isBusy.value = true
            val summary = repository.runFeeReminderJob(forceSendDueSoon = true)
            _isBusy.value = false
            _feedback.value = BannerFeedback(summary.details, isError = false)
        }
    }

    fun simulatePaymentWebhook(feeId: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.handlePaymentWebhook(feeId = feeId)
            _isBusy.value = false
            res.onSuccess { payment ->
                _feedback.value = BannerFeedback(
                    "Webhook processed (${payment.gatewayPaymentId}). Fee marked PAID & receipt SMS sent.",
                    isError = false
                )
            }.onFailure { err ->
                _feedback.value = BannerFeedback(
                    err.localizedMessage ?: "Webhook handling failed.",
                    isError = true
                )
            }
        }
    }

    fun markStudentAttendance(student: StudentEntity, status: String) {
        viewModelScope.launch {
            repository.markAttendance(
                student = student,
                date = todayDate,
                status = status,
                markedBy = settings.value.staffName
            )
        }
    }

    fun markClassAllPresent(classStudents: List<StudentWithParent>) {
        viewModelScope.launch {
            classStudents.forEach { item ->
                repository.markAttendance(
                    student = item.student,
                    date = todayDate,
                    status = "PRESENT",
                    markedBy = settings.value.staffName
                )
            }
            _feedback.value = BannerFeedback("Marked ${classStudents.size} students Present for $todayDate.")
        }
    }

    fun runDailyAttendanceAlertsNow() {
        viewModelScope.launch {
            _isBusy.value = true
            val summary = repository.runDailyAttendanceAlertJob(todayDate)
            _isBusy.value = false
            _feedback.value = BannerFeedback(summary.details, isError = false)
        }
    }

    fun saveManualResult(rollNumber: String, examName: String, subjects: List<SubjectMark>, onSuccess: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveManualResult(rollNumber, examName, subjects)
            _isBusy.value = false
            res.onSuccess { saved ->
                _feedback.value = BannerFeedback(
                    "Saved report card for ${saved.studentName} (${saved.grade}, ${String.format("%.1f", saved.percentage)}%)."
                )
                onSuccess()
            }.onFailure { err ->
                _feedback.value = BannerFeedback(err.localizedMessage ?: "Failed to save result.", isError = true)
            }
        }
    }

    fun uploadCsvText(csvContent: String, examName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.uploadResultsCsv(csvContent, examName)
            _isBusy.value = false
            res.onSuccess { summary ->
                val warningSuffix = if (summary.skippedWarnings.isNotEmpty()) {
                    " Warnings: " + summary.skippedWarnings.take(2).joinToString("; ")
                } else ""
                _feedback.value = BannerFeedback(
                    "Imported ${summary.savedCount} report card(s).$warningSuffix",
                    isError = summary.savedCount == 0
                )
            }.onFailure { err ->
                _feedback.value = BannerFeedback(err.localizedMessage ?: "CSV import failed.", isError = true)
            }
        }
    }

    fun importCsvFromUri(context: Context, uri: Uri, examName: String) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (content.isNullOrBlank()) {
                _feedback.value = BannerFeedback("Selected CSV file is empty or unreadable.", isError = true)
            } else {
                uploadCsvText(content, examName)
            }
        }
    }

    fun lookupPublicResult(rollNumber: String, dob: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val found = repository.lookupPublicReportCard(rollNumber, dob)
            _isBusy.value = false
            _publicResult.value = found
            _resultNotFound.value = (found == null)
        }
    }

    suspend fun generatePdfForResult(context: Context, result: ResultEntity): GeneratedPdfResult {
        return withContext(Dispatchers.IO) {
            ReportCardPdfGenerator.generateReportCardPdf(
                context = context,
                schoolName = settings.value.schoolName,
                result = result
            )
        }
    }

    fun updateTemplatesAndSchool(
        schoolName: String,
        admissionTemplate: String,
        feeReminderTemplate: String,
        paymentReceiptTemplate: String,
        attendanceTemplate: String
    ) {
        viewModelScope.launch {
            preferences.updateTemplates(
                schoolName = schoolName,
                admissionTemplate = admissionTemplate,
                feeReminderTemplate = feeReminderTemplate,
                paymentReceiptTemplate = paymentReceiptTemplate,
                attendanceTemplate = attendanceTemplate
            )
            _feedback.value = BannerFeedback("School & SMS templates saved.")
        }
    }

    fun loadSampleSchoolData() {
        viewModelScope.launch {
            _isBusy.value = true
            val added = repository.loadSampleSchoolRecords()
            _isBusy.value = false
            _feedback.value = if (added > 0) {
                BannerFeedback("Loaded $added sample students, fees due today/+3 days, and report cards.")
            } else {
                BannerFeedback("School already has student records.")
            }
        }
    }
}
