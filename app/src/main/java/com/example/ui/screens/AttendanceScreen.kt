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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.local.AttendanceEntity
import com.example.data.local.StudentWithParent
import com.example.ui.i18n.AppStrings
import com.example.ui.viewmodel.SchoolViewModel

@Composable
fun AttendanceScreen(
    strings: AppStrings,
    todayDate: String,
    students: List<StudentWithParent>,
    classes: List<String>,
    todayAttendance: List<AttendanceEntity>,
    isBusy: Boolean,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    var selectedClass by remember { mutableStateOf("ALL") }
    val attendanceByStudent = remember(todayAttendance) {
        todayAttendance.associateBy { it.studentId }
    }

    val filteredStudents = remember(students, selectedClass) {
        if (selectedClass == "ALL") students else students.filter { it.student.className == selectedClass }
    }

    val presentCount = filteredStudents.count { attendanceByStudent[it.student.id]?.status == "PRESENT" }
    val absentCount = filteredStudents.count { attendanceByStudent[it.student.id]?.status == "ABSENT" }
    val unmarkedCount = filteredStudents.size - presentCount - absentCount

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${strings.dailyAttendanceSummary} ($todayDate)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AttendanceStatBlock(strings.totalStudents, filteredStudents.size.toString())
                        AttendanceStatBlock(strings.present, presentCount.toString())
                        AttendanceStatBlock(strings.absent, absentCount.toString())
                        AttendanceStatBlock(strings.notMarked, unmarkedCount.toString())
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            enabled = filteredStudents.isNotEmpty() && !isBusy,
                            onClick = { viewModel.markClassAllPresent(filteredStudents) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("mark_all_present_button")
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.markAllPresent, maxLines = 1)
                        }
                    }

                    Button(
                        enabled = !isBusy,
                        onClick = { viewModel.runDailyAttendanceAlertsNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("send_10am_alerts_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.send10AmAlertsNow, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (classes.isNotEmpty()) {
            item {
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
            }
        }

        if (filteredStudents.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Text(strings.noDataYet, style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(
                            onClick = { viewModel.loadSampleSchoolData() },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.loadSampleDataButton)
                        }
                    }
                }
            }
        } else {
            items(filteredStudents, key = { it.student.id }) { item ->
                val record = attendanceByStudent[item.student.id]
                val currentStatus = record?.status
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("attendance_student_card_${item.student.rollNumber}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.student.rollNumber} • ${item.student.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${item.student.className} • Parent: ${item.parent.name} (${item.parent.mobile})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (record?.alertSent == true) {
                                StatusPill(label = "SMS Sent", isPositive = true)
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val isPresent = currentStatus == "PRESENT"
                            val isAbsent = currentStatus == "ABSENT"
                            Button(
                                onClick = { viewModel.markStudentAttendance(item.student, "PRESENT") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPresent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isPresent) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("mark_present_${item.student.rollNumber}")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.present, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { viewModel.markStudentAttendance(item.student, "ABSENT") },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAbsent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isAbsent) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("mark_absent_${item.student.rollNumber}")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.absent, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceStatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
