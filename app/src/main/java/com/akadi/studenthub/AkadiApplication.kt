package com.akadi.studenthub

import android.app.Application
import android.content.Context
import com.akadi.studenthub.data.AkadiRepository
import com.akadi.studenthub.data.RoomAkadiRepository
import com.akadi.studenthub.data.Settings
import com.akadi.studenthub.data.local.AkadiDatabase

/** Objects shared by the whole app, created once and lazily. */
class AppContainer(context: Context) {
    val database: AkadiDatabase by lazy { AkadiDatabase.create(context) }
    val repository: AkadiRepository by lazy { RoomAkadiRepository(database) }
    val settings: Settings by lazy { Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE)) }
}

class AkadiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
