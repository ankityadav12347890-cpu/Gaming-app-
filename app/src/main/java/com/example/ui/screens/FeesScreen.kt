package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.FeeWithStudentAndParent
import com.example.data.local.StudentWithParent
import com.example.data.repository.SchoolRepository
import com.example.ui.i18n.AppStrings
import com.example.ui.viewmodel.SchoolViewModel
import java.util.Locale

@Composable
fun FeesScreen(
    strings: AppStrings,
    todayDate: String,
    students: List<StudentWithParent>,
    classes: List<String>,
    fees: List<FeeWithStudentAndParent>,
    isBusy: Boolean,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var feeTitle by remember { mutableStateOf("Term 2 Tuition Fee") }
    var feeAmount by remember { mutableStateOf("4500") }
    var dueDate by remember { mutableStateOf(SchoolRepository.addDaysToIsoDate(todayDate, 3)) }
    var targetMode by remember { mutableStateOf("CLASS") } // CLASS or STUDENT
    var selectedClass by remember { mutableStateOf("ALL") }
    var selectedStudentId by remember { mutableStateOf<Long?>(null) }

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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.assignFeeTitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = targetMode == "CLASS",
                            onClick = { targetMode = "CLASS" },
                            label = { Text("Per Class") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = targetMode == "STUDENT",
                            onClick = {
                                targetMode = "STUDENT"
                                if (selectedStudentId == null) selectedStudentId = students.firstOrNull()?.student?.id
                            },
                            label = { Text("Per Student") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    if (targetMode == "CLASS") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedClass == "ALL",
                                    onClick = { selectedClass = "ALL" },
                                    label = { Text(strings.allClasses) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                            items(classes) { cls ->
                                FilterChip(
                                    selected = selectedClass == cls,
                                    onClick = { selectedClass = cls },
                                    label = { Text(cls) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    } else if (students.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(students, key = { it.student.id }) { item ->
                                FilterChip(
                                    selected = selectedStudentId == item.student.id,
                                    onClick = { selectedStudentId = item.student.id },
                                    label = { Text("${item.student.rollNumber} ${item.student.name}") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = feeTitle,
                        onValueChange = { feeTitle = it },
                        label = { Text(strings.feeTitleLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fee_title_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = feeAmount,
                            onValueChange = { feeAmount = it },
                            label = { Text(strings.feeAmountLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fee_amount_input")
                        )

                        OutlinedTextField(
                            value = dueDate,
                            onValueChange = { dueDate = it },
                            label = { Text(strings.dueDateLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("fee_due_date_input")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { dueDate = todayDate },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Due Today")
                        }
                        OutlinedButton(
                            onClick = { dueDate = SchoolRepository.addDaysToIsoDate(todayDate, 3) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Due +3 Days")
                        }
                    }

                    Button(
                        enabled = !isBusy && students.isNotEmpty(),
                        onClick = {
                            viewModel.assignFee(
                                title = feeTitle,
                                amountText = feeAmount,
                                dueDate = dueDate,
                                targetClassName = if (targetMode == "CLASS") selectedClass else null,
                                targetStudentId = if (targetMode == "STUDENT") selectedStudentId else null
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("assign_fee_button")
                    ) {
                        Icon(Icons.Default.QrCode2, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.assignFeeButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        item {
            Button(
                enabled = !isBusy && fees.isNotEmpty(),
                onClick = { viewModel.runFeeRemindersNow() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("run_fee_reminders_button")
            ) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.runFeeRemindersNow, style = MaterialTheme.typography.labelLarge)
            }
        }

        if (fees.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.noDataYet,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(fees, key = { it.fee.id }) { entry ->
                val isPaid = entry.fee.status == "PAID"
                val daysLeft = SchoolRepository.daysBetweenIso(todayDate, entry.fee.dueDate)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fee_card_${entry.fee.id}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.studentWithParent.student.name} (${entry.fee.className})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${entry.fee.title} • Due: ${entry.fee.dueDate}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                label = if (isPaid) strings.paidStatus else strings.pendingStatus,
                                isPositive = isPaid,
                                isWarning = !isPaid && (daysLeft == 3L || daysLeft == 0L)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "₹${String.format(Locale.US, "%.0f", entry.fee.amountInr)}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (!isPaid && daysLeft == 0L) {
                                StatusPill(label = strings.dueTodayBadge, isPositive = false, isWarning = true)
                            } else if (!isPaid && daysLeft == 3L) {
                                StatusPill(label = strings.dueIn3DaysBadge, isPositive = false, isWarning = true)
                            }
                        }

                        if (!entry.fee.paymentLinkUrl.isNullOrBlank()) {
                            Text(
                                text = "UPI / Pay Link: ${entry.fee.paymentLinkUrl}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (!isPaid) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (!entry.fee.paymentLinkUrl.isNullOrBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(entry.fee.paymentLinkUrl))
                                                context.startActivity(intent)
                                            } catch (_: Exception) {
                                                Toast.makeText(
                                                    context,
                                                    "No UPI app installed in emulator. Use 'Mark Paid (Webhook)' to test receipt flow.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("open_upi_link_${entry.fee.id}")
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.payViaUpi)
                                    }
                                }

                                Button(
                                    enabled = !isBusy,
                                    onClick = { viewModel.simulatePaymentWebhook(entry.fee.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("webhook_mark_paid_${entry.fee.id}")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.simulateWebhookPaid)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
