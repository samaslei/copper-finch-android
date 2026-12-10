package com.akadi.studenthub

import android.app.Application
import android.content.Context
import com.akadi.studenthub.data.AkadiRepository
import com.akadi.studenthub.data.RoomAkadiRepository
import com.akadi.studenthub.data.Settings
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.KeystoreSessionStore
import com.akadi.studenthub.data.auth.SupabaseAuth
import com.akadi.studenthub.data.auth.UrlHttp
import com.akadi.studenthub.data.sync.AkadiApi
import com.akadi.studenthub.data.sync.Sync
import com.akadi.studenthub.data.local.AkadiDatabase

/** Objects shared by the whole app, created once and lazily. */
class AppContainer(context: Context) {
    val database: AkadiDatabase by lazy { AkadiDatabase.create(context) }
    val repository: AkadiRepository by lazy { RoomAkadiRepository(database) }
    val settings: Settings by lazy { Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE)) }
    val account: Account by lazy {
        Account(
            SupabaseAuth(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY),
            KeystoreSessionStore(context.getSharedPreferences("session", Context.MODE_PRIVATE)),
        )
    }
    val api: AkadiApi by lazy { AkadiApi(BuildConfig.API_URL, account, UrlHttp) }
    val sync: Sync by lazy { Sync(api, account, database.dao(), context.getSharedPreferences("sync", Context.MODE_PRIVATE)) }
}

class AkadiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
