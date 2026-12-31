package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AdmissionFormScreen
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.FeedbackBanner
import com.example.ui.screens.FeesScreen
import com.example.ui.screens.LanguageToggleChip
import com.example.ui.screens.ParentResultScreen
import com.example.ui.screens.ResultsUploadScreen
import com.example.ui.screens.SmsAndSettingsScreen
import com.example.ui.screens.StaffLoginDialog
import com.example.ui.theme.VidyaSetuTheme
import com.example.ui.viewmodel.SchoolViewModel

private enum class AppTab(
    val route: String,
    val icon: ImageVector
) {
    RESULT("result", Icons.Default.Assessment),
    ADMISSION("admission", Icons.Default.HowToReg),
    ATTENDANCE("attendance", Icons.Default.Checklist),
    UPLOAD_RESULTS("upload_results", Icons.Default.UploadFile),
    DASHBOARD("dashboard", Icons.Default.Dashboard),
    FEES("fees", Icons.Default.AccountBalanceWallet),
    SMS_LOGS("sms_logs", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VidyaSetuTheme {
                VidyaSetuApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VidyaSetuApp(
    viewModel: SchoolViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val fees by viewModel.fees.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val smsLogs by viewModel.smsLogs.collectAsStateWithLifecycle()
    val todayAttendance by viewModel.todayAttendance.collectAsStateWithLifecycle()
    val publicResult by viewModel.publicResult.collectAsStateWithLifecycle()
    val resultNotFound by viewModel.resultNotFound.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val strings = remember(settings.language) { stringsFor(settings.language) }
    var showLoginDialog by remember { mutableStateOf(false) }

    val availableTabs = remember(settings.activeRole) {
        when (settings.activeRole) {
            UserRole.PARENT -> listOf(AppTab.RESULT, AppTab.ADMISSION)
            UserRole.TEACHER -> listOf(AppTab.ATTENDANCE, AppTab.UPLOAD_RESULTS, AppTab.RESULT)
            UserRole.ADMIN -> listOf(
                AppTab.DASHBOARD,
                AppTab.FEES,
                AppTab.ATTENDANCE,
                AppTab.UPLOAD_RESULTS,
                AppTab.SMS_LOGS
            )
        }
    }

    var currentTab by remember { mutableStateOf(availableTabs.first()) }
    LaunchedEffect(availableTabs) {
        if (currentTab !in availableTabs) {
            currentTab = availableTabs.first()
        }
    }

    if (currentTab != availableTabs.first()) {
        BackHandler {
            currentTab = availableTabs.first()
        }
    }

    if (showLoginDialog) {
        StaffLoginDialog(
            strings = strings,
            onDismiss = { showLoginDialog = false },
            onLoginAttempt = { role, name, pin ->
                viewModel.signInStaff(role, name, pin)
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = strings.appTitle,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    ),
                    actions = {
                        LanguageToggleChip(
                            language = settings.language,
                            onToggle = { viewModel.toggleLanguage() }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (settings.activeRole == UserRole.PARENT) {
                            TextButton(
                                onClick = { showLoginDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("staff_login_button")
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.staffLogin)
                            }
                        } else {
                            IconButton(
                                onClick = { viewModel.signOut() },
                                modifier = Modifier.testTag("staff_logout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = strings.logout,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        availableTabs.forEach { tab ->
                            val label = tabLabel(tab, strings)
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        availableTabs.forEach { tab ->
                            val label = tabLabel(tab, strings)
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(tab.icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        FeedbackBanner(
                            feedback = feedback,
                            onDismiss = { viewModel.clearFeedback() },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )

                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            when (currentTab) {
                                AppTab.RESULT -> ParentResultScreen(
                                    strings = strings,
                                    schoolName = settings.schoolName,
                                    result = publicResult,
                                    notFound = resultNotFound,
                                    hasAnyStudents = students.isNotEmpty(),
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.ADMISSION -> AdmissionFormScreen(
                                    strings = strings,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.ATTENDANCE -> AttendanceScreen(
                                    strings = strings,
                                    todayDate = viewModel.todayDate,
                                    students = students,
                                    classes = classes,
                                    todayAttendance = todayAttendance,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.UPLOAD_RESULTS -> ResultsUploadScreen(
                                    strings = strings,
                                    students = students,
                                    results = results,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.DASHBOARD -> AdminDashboardScreen(
                                    strings = strings,
                                    todayDate = viewModel.todayDate,
                                    settings = settings,
                                    students = students,
                                    fees = fees,
                                    payments = payments,
                                    todayAttendance = todayAttendance,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.FEES -> FeesScreen(
                                    strings = strings,
                                    todayDate = viewModel.todayDate,
                                    students = students,
                                    classes = classes,
                                    fees = fees,
                                    isBusy = isBusy,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                AppTab.SMS_LOGS -> SmsAndSettingsScreen(
                                    strings = strings,
                                    settings = settings,
                                    smsLogs = smsLogs,
                                    viewModel = viewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun tabLabel(tab: AppTab, strings: AppStrings): String {
    return when (tab) {
        AppTab.RESULT -> strings.navResult
        AppTab.ADMISSION -> strings.navAdmission
        AppTab.ATTENDANCE -> strings.navAttendance
        AppTab.UPLOAD_RESULTS -> strings.navUploadResults
        AppTab.DASHBOARD -> strings.navDashboard
        AppTab.FEES -> strings.navFees
        AppTab.SMS_LOGS -> strings.navSmsLogs
    }
}
