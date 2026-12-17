package com.akadi.studenthub

import android.app.Application
import android.content.Context
import com.akadi.studenthub.data.AkadiRepository
import com.akadi.studenthub.data.SpaceRepository
import com.akadi.studenthub.data.Spaces
import com.akadi.studenthub.data.Settings
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.KeystoreSessionStore
import com.akadi.studenthub.data.auth.SupabaseAuth
import com.akadi.studenthub.data.auth.UrlHttp
import com.akadi.studenthub.data.sync.AkadiApi
import com.akadi.studenthub.data.sync.Sync
import com.akadi.studenthub.data.AkadiState
import com.akadi.studenthub.reminders.ClassReminders
import com.akadi.studenthub.reminders.ReminderPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Objects shared by the whole app, created once and lazily. */
class AppContainer(context: Context) {
    val spaces: Spaces by lazy { Spaces(context, account) }
    val repository: AkadiRepository by lazy { SpaceRepository(account.userId, { spaces.of(it).repo }, spaces::clearAll) }
    val settings: Settings by lazy { Settings(context.getSharedPreferences("settings", Context.MODE_PRIVATE)) }
    val account: Account by lazy {
        Account(
            SupabaseAuth(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY),
            KeystoreSessionStore(context.getSharedPreferences("session", Context.MODE_PRIVATE)),
        )
    }
    val api: AkadiApi by lazy { AkadiApi(BuildConfig.API_URL, account, UrlHttp) }
    val sync: Sync by lazy { Sync(api, account, { spaces.current().db.dao() }, { spaces.current().syncPrefs }) }
}

class AkadiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ClassReminders.createChannel(this)
        // Any change to classes, subjects or term dates, from a screen or a sync, sets the next reminder again.
        val repo = container.repository
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(repo.terms, repo.classTimes) { terms, classes -> ReminderPlan.of(AkadiState(terms, classTimes = classes)) }
                .distinctUntilChanged()
                .catch { }
                .collect { ClassReminders.schedule(this@AkadiApplication, it) }
        }
    }
}
