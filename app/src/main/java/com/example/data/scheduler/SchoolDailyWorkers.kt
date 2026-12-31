package com.example.data.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.VidyaSetuApplication
import java.util.Calendar
import java.util.concurrent.TimeUnit

class FeeReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as VidyaSetuApplication).repository
        repo.runFeeReminderJob(forceSendDueSoon = false)
        return Result.success()
    }
}

class AttendanceAlertWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as VidyaSetuApplication).repository
        repo.runDailyAttendanceAlertJob()
        return Result.success()
    }
}

object SchoolWorkScheduler {
    private const val FEE_WORK_NAME = "daily_fee_reminder_work"
    private const val ATTENDANCE_WORK_NAME = "daily_10am_attendance_alert_work"

    fun scheduleDailyJobs(context: Context) {
        val workManager = WorkManager.getInstance(context)

        // Daily Fee Reminder check (runs daily around 9:00 AM)
        val feeDelayMinutes = minutesUntilHour(9, 0)
        val feeRequest = PeriodicWorkRequestBuilder<FeeReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(feeDelayMinutes, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(
            FEE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            feeRequest
        )

        // Daily 10:00 AM Attendance Alert SMS job
        val attendanceDelayMinutes = minutesUntilHour(10, 0)
        val attendanceRequest = PeriodicWorkRequestBuilder<AttendanceAlertWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(attendanceDelayMinutes, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(
            ATTENDANCE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            attendanceRequest
        )
    }

    private fun minutesUntilHour(targetHour: Int, targetMinute: Int): Long {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, targetHour)
            set(Calendar.MINUTE, targetMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val diffMillis = next.timeInMillis - now.timeInMillis
        return TimeUnit.MILLISECONDS.toMinutes(diffMillis).coerceAtLeast(1L)
    }
}
