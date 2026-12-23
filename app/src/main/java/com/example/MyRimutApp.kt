package com.example

import android.app.Application
import com.example.data.cloud.CloudRepository
import com.example.data.local.MyRimutDatabase
import com.example.data.local.PrayerPrefsManager
import com.example.data.repository.MyRimutRepository
import com.example.receiver.AdzanAlarmReceiver

class MyRimutApp : Application() {
    lateinit var database: MyRimutDatabase
        private set
    lateinit var repository: MyRimutRepository
        private set
    lateinit var cloudRepository: CloudRepository
        private set
    lateinit var prefsManager: PrayerPrefsManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = MyRimutDatabase.getInstance(this)
        repository = MyRimutRepository(database)
        cloudRepository = CloudRepository(this)
        prefsManager = PrayerPrefsManager(this)
        AdzanAlarmReceiver.ensureChannel(this)
    }
}
