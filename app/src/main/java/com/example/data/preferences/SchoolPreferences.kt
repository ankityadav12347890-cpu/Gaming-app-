package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vidyasetu_prefs")

data class SchoolSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val schoolName: String = "Vidya Bharti Public School",
    val activeRole: UserRole = UserRole.PARENT,
    val staffName: String = "",
    val admissionSmsTemplate: String = "Your admission application for [student] has been received.",
    val feeReminderTemplate: String = "Fee reminder: Rs.[amount] for [student] is due on [dueDate]. Pay via UPI: [link]",
    val paymentReceiptTemplate: String = "Payment of Rs.[amount] received for [student]. Receipt: [paymentId]. Thank you!",
    val attendanceSmsTemplate: String = "[Student] is [Status] today."
)

class SchoolPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SCHOOL_NAME = stringPreferencesKey("school_name")
        val ACTIVE_ROLE = stringPreferencesKey("active_role")
        val STAFF_NAME = stringPreferencesKey("staff_name")
        val ADMISSION_TEMPLATE = stringPreferencesKey("admission_template")
        val FEE_REMINDER_TEMPLATE = stringPreferencesKey("fee_reminder_template")
        val PAYMENT_RECEIPT_TEMPLATE = stringPreferencesKey("payment_receipt_template")
        val ATTENDANCE_TEMPLATE = stringPreferencesKey("attendance_template")
    }

    val settings: Flow<SchoolSettings> = context.dataStore.data.map { prefs ->
        SchoolSettings(
            language = if (prefs[Keys.LANGUAGE] == AppLanguage.HINDI.code) AppLanguage.HINDI else AppLanguage.ENGLISH,
            schoolName = prefs[Keys.SCHOOL_NAME] ?: "Vidya Bharti Public School",
            activeRole = UserRole.entries.firstOrNull { it.key == prefs[Keys.ACTIVE_ROLE] } ?: UserRole.PARENT,
            staffName = prefs[Keys.STAFF_NAME] ?: "",
            admissionSmsTemplate = prefs[Keys.ADMISSION_TEMPLATE]
                ?: "Your admission application for [student] has been received.",
            feeReminderTemplate = prefs[Keys.FEE_REMINDER_TEMPLATE]
                ?: "Fee reminder: Rs.[amount] for [student] is due on [dueDate]. Pay via UPI: [link]",
            paymentReceiptTemplate = prefs[Keys.PAYMENT_RECEIPT_TEMPLATE]
                ?: "Payment of Rs.[amount] received for [student]. Receipt: [paymentId]. Thank you!",
            attendanceSmsTemplate = prefs[Keys.ATTENDANCE_TEMPLATE]
                ?: "[Student] is [Status] today."
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setStaffSession(role: UserRole, staffName: String) {
        context.dataStore.edit {
            it[Keys.ACTIVE_ROLE] = role.key
            it[Keys.STAFF_NAME] = staffName
        }
    }

    suspend fun logoutToParent() {
        context.dataStore.edit {
            it[Keys.ACTIVE_ROLE] = UserRole.PARENT.key
            it[Keys.STAFF_NAME] = ""
        }
    }

    suspend fun updateTemplates(
        schoolName: String,
        admissionTemplate: String,
        feeReminderTemplate: String,
        paymentReceiptTemplate: String,
        attendanceTemplate: String
    ) {
        context.dataStore.edit {
            it[Keys.SCHOOL_NAME] = schoolName.ifBlank { "Vidya Bharti Public School" }
            it[Keys.ADMISSION_TEMPLATE] = admissionTemplate.ifBlank {
                "Your admission application for [student] has been received."
            }
            it[Keys.FEE_REMINDER_TEMPLATE] = feeReminderTemplate.ifBlank {
                "Fee reminder: Rs.[amount] for [student] is due on [dueDate]. Pay via UPI: [link]"
            }
            it[Keys.PAYMENT_RECEIPT_TEMPLATE] = paymentReceiptTemplate.ifBlank {
                "Payment of Rs.[amount] received for [student]. Receipt: [paymentId]. Thank you!"
            }
            it[Keys.ATTENDANCE_TEMPLATE] = attendanceTemplate.ifBlank {
                "[Student] is [Status] today."
            }
        }
    }
}
