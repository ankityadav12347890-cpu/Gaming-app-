package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dataset
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AttendanceEntity
import com.example.data.local.FeeWithStudentAndParent
import com.example.data.local.PaymentEntity
import com.example.data.local.SmsLogEntity
import com.example.data.local.StudentWithParent
import com.example.data.preferences.SchoolSettings
import com.example.ui.i18n.AppStrings
import com.example.ui.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminDashboardScreen(
    strings: AppStrings,
    todayDate: String,
    settings: SchoolSettings,
    students: List<StudentWithParent>,
    fees: List<FeeWithStudentAndParent>,
    payments: List<PaymentEntity>,
    todayAttendance: List<AttendanceEntity>,
    isBusy: Boolean,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    val presentCount = todayAttendance.count { it.status == "PRESENT" }
    val absentCount = todayAttendance.count { it.status == "ABSENT" }
    val pendingFeesTotal = fees.filter { it.fee.status != "PAID" }.sumOf { it.fee.amountInr }
    val collectedTotal = payments.sumOf { it.amountInr }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
    ) {
        item {
            SchoolHeroBanner(
                schoolName = settings.schoolName,
                subtitle = "${strings.adminOverviewHeading} • ${settings.staffName}",
                roleLabel = strings.roleAdmin
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryMetricCard(
                    title = strings.totalStudents,
                    value = students.size.toString(),
                    subtitle = "Enrolled",
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Collected ₹",
                    value = "₹${String.format(Locale.US, "%.0f", collectedTotal)}",
                    subtitle = "${payments.size} receipts",
                    modifier = Modifier.weight(1f)
                )
                SummaryMetricCard(
                    title = "Pending ₹",
                    value = "₹${String.format(Locale.US, "%.0f", pendingFeesTotal)}",
                    subtitle = "${fees.count { it.fee.status != "PAID" }} due",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "${strings.dailyAttendanceSummary} ($todayDate)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        StatusPill(label = "${strings.present}: $presentCount", isPositive = true)
                        StatusPill(label = "${strings.absent}: $absentCount", isPositive = false)
                        StatusPill(
                            label = "${strings.notMarked}: ${(students.size - presentCount - absentCount).coerceAtLeast(0)}",
                            isPositive = false,
                            isWarning = true
                        )
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = { viewModel.runDailyAttendanceAlertsNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("admin_run_attendance_alerts_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.send10AmAlertsNow)
                    }
                }
            }
        }

        if (students.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "No students enrolled yet. Load realistic sample Indian school records to test admissions, fees, attendance, and report cards.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            enabled = !isBusy,
                            onClick = { viewModel.loadSampleSchoolData() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("admin_load_sample_data_button")
                        ) {
                            Icon(Icons.Default.Dataset, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.loadSampleDataButton)
                        }
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "Students & Parents Directory (${students.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(students, key = { it.student.id }) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.student.rollNumber} • ${item.student.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${item.student.className} • DOB: ${item.student.dob}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${item.parent.name} • +91 ${item.parent.mobile}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = item.student.admissionStatus, isPositive = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable
fun SmsAndSettingsScreen(
    strings: AppStrings,
    settings: SchoolSettings,
    smsLogs: List<SmsLogEntity>,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    var schoolName by remember(settings.schoolName) { mutableStateOf(settings.schoolName) }
    var admissionTpl by remember(settings.admissionSmsTemplate) { mutableStateOf(settings.admissionSmsTemplate) }
    var feeTpl by remember(settings.feeReminderTemplate) { mutableStateOf(settings.feeReminderTemplate) }
    var receiptTpl by remember(settings.paymentReceiptTemplate) { mutableStateOf(settings.paymentReceiptTemplate) }
    var attendanceTpl by remember(settings.attendanceSmsTemplate) { mutableStateOf(settings.attendanceSmsTemplate) }

    val timeFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Gateway Environment Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(
                            label = "SMS (${BuildConfig.SMS_PROVIDER}): " + if (viewModel.isSmsConfigured()) "Active" else "Secrets Required",
                            isPositive = viewModel.isSmsConfigured(),
                            isWarning = !viewModel.isSmsConfigured()
                        )
                        StatusPill(
                            label = "Pay (${BuildConfig.PAYMENT_PROVIDER}): " + if (viewModel.isPaymentConfigured()) "Active" else "UPI Fallback",
                            isPositive = viewModel.isPaymentConfigured(),
                            isWarning = !viewModel.isPaymentConfigured()
                        )
                    }
                    Text(
                        text = "Configure MSG91/Fast2SMS and Razorpay/Paytm keys in AI Studio Secrets (.env) — see README.md for DLT setup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(strings.smsSettingsHeading, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

                    OutlinedTextField(
                        value = schoolName,
                        onValueChange = { schoolName = it },
                        label = { Text(strings.schoolNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = admissionTpl,
                        onValueChange = { admissionTpl = it },
                        label = { Text("Admission Confirmation SMS Template") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = feeTpl,
                        onValueChange = { feeTpl = it },
                        label = { Text("Fee Reminder SMS Template") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = receiptTpl,
                        onValueChange = { receiptTpl = it },
                        label = { Text("Payment Receipt SMS Template") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = attendanceTpl,
                        onValueChange = { attendanceTpl = it },
                        label = { Text("Attendance Alert SMS Template") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            viewModel.updateTemplatesAndSchool(
                                schoolName = schoolName,
                                admissionTemplate = admissionTpl,
                                feeReminderTemplate = feeTpl,
                                paymentReceiptTemplate = receiptTpl,
                                attendanceTemplate = attendanceTpl
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("save_sms_templates_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.saveSettingsButton)
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("${strings.smsLogsHeading} (${smsLogs.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        if (smsLogs.isEmpty()) {
            item {
                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                    Text(strings.noDataYet)
                }
            }
        } else {
            items(smsLogs, key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${log.category} • ${log.recipientName} (${log.mobile})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            StatusPill(
                                label = log.status,
                                isPositive = log.status == "SENT",
                                isWarning = log.status.startsWith("QUEUED")
                            )
                        }
                        Text(log.message, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "${log.provider} • ${timeFormatter.format(Date(log.sentAt))} • ${log.details}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
