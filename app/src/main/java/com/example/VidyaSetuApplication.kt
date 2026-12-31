package com.example

import android.app.Application
import com.example.data.local.SchoolDatabase
import com.example.data.preferences.SchoolPreferences
import com.example.data.repository.SchoolRepository
import com.example.data.scheduler.SchoolWorkScheduler

class VidyaSetuApplication : Application() {

    val database: SchoolDatabase by lazy { SchoolDatabase.getInstance(this) }
    val preferences: SchoolPreferences by lazy { SchoolPreferences(this) }
    val repository: SchoolRepository by lazy {
        SchoolRepository(
            dao = database.schoolDao(),
            preferences = preferences
        )
    }

    override fun onCreate() {
        super.onCreate()
        SchoolWorkScheduler.scheduleDailyJobs(this)
    }
}
