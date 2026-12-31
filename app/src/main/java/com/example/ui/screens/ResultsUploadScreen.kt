package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.local.ResultEntity
import com.example.data.local.StudentWithParent
import com.example.data.model.SubjectMark
import com.example.ui.i18n.AppStrings
import com.example.ui.viewmodel.SchoolViewModel

private data class EditableSubjectRow(
    val subject: String,
    val marksText: String
)

@Composable
fun ResultsUploadScreen(
    strings: AppStrings,
    students: List<StudentWithParent>,
    results: List<ResultEntity>,
    isBusy: Boolean,
    viewModel: SchoolViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var examName by remember { mutableStateOf("Annual Exam 2026") }

    // Manual entry state
    var rollNumber by remember { mutableStateOf(students.firstOrNull()?.student?.rollNumber ?: "") }
    val subjectRows = remember {
        mutableStateListOf(
            EditableSubjectRow("Hindi", "85"),
            EditableSubjectRow("English", "88"),
            EditableSubjectRow("Mathematics", "92"),
            EditableSubjectRow("Science", "87"),
            EditableSubjectRow("Social Studies", "84")
        )
    }

    // CSV state
    var csvText by remember { mutableStateOf("") }
    val csvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCsvFromUri(context, uri, examName)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = strings.uploadResultsHeading,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )

        OutlinedTextField(
            value = examName,
            onValueChange = { examName = it },
            label = { Text(strings.examLabel) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_exam_name_input")
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.manualEntryTab) },
                modifier = Modifier.testTag("manual_entry_tab")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.csvUploadTab) },
                modifier = Modifier.testTag("csv_upload_tab")
            )
        }

        if (selectedTab == 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    if (students.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(students, key = { it.student.id }) { item ->
                                FilterChip(
                                    selected = rollNumber == item.student.rollNumber,
                                    onClick = { rollNumber = item.student.rollNumber },
                                    label = { Text("${item.student.rollNumber} • ${item.student.name}") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = rollNumber,
                        onValueChange = { rollNumber = it },
                        label = { Text(strings.rollNumberLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_result_roll_input")
                    )

                    subjectRows.forEachIndexed { idx, row ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = row.subject,
                                onValueChange = { subjectRows[idx] = row.copy(subject = it) },
                                label = { Text(strings.subjectLabel) },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = row.marksText,
                                onValueChange = { subjectRows[idx] = row.copy(marksText = it) },
                                label = { Text(strings.marksLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (subjectRows.size > 1) {
                                IconButton(onClick = { subjectRows.removeAt(idx) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove subject")
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { subjectRows.add(EditableSubjectRow("Computer", "90")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.addSubjectButton)
                    }

                    Button(
                        enabled = !isBusy,
                        onClick = {
                            val parsedSubjects = subjectRows.mapNotNull { row ->
                                val marks = row.marksText.toIntOrNull()
                                if (row.subject.isNotBlank() && marks != null) {
                                    SubjectMark(row.subject.trim(), marks.coerceIn(0, 100), 100)
                                } else null
                            }
                            viewModel.saveManualResult(rollNumber, examName, parsedSubjects) {}
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("save_manual_result_button")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.saveResultButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "CSV format: roll_number,exam_name,Hindi,English,Maths,Science,Social",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("pick_csv_file_button")
                        ) {
                            Icon(Icons.Default.FileUpload, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pickCsvFileButton)
                        }
                        OutlinedButton(
                            onClick = {
                                val rolls = students.take(3).map { it.student.rollNumber }
                                val r1 = rolls.getOrElse(0) { "501" }
                                val r2 = rolls.getOrElse(1) { "502" }
                                csvText = buildString {
                                    appendLine("roll_number,exam_name,Hindi,English,Maths,Science,Social")
                                    appendLine("$r1,$examName,89,91,94,88,85")
                                    appendLine("$r2,$examName,78,84,81,79,82")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("insert_sample_csv_button")
                        ) {
                            Text(strings.insertSampleCsvButton)
                        }
                    }

                    OutlinedTextField(
                        value = csvText,
                        onValueChange = { csvText = it },
                        label = { Text("CSV Content") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("csv_text_input")
                    )

                    Button(
                        enabled = !isBusy && csvText.isNotBlank(),
                        onClick = { viewModel.uploadCsvText(csvText, examName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("upload_csv_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.uploadCsvButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (results.isNotEmpty()) {
            Text(
                text = "Published Report Cards (${results.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            results.forEach { res ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column {
                            Text("${res.rollNumber} • ${res.studentName}", fontWeight = FontWeight.Bold)
                            Text("${res.className} • DOB: ${res.dob} • ${res.examName}", style = MaterialTheme.typography.bodyMedium)
                        }
                        StatusPill(label = "${res.grade} (${res.totalMarks}/${res.maxTotalMarks})", isPositive = res.percentage >= 33.0)
                    }
                }
            }
        }
    }
}
