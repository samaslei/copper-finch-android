package com.akadi.studenthub.data.sync

import kotlin.time.Duration
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.AuthException
import com.akadi.studenthub.data.auth.Http
import com.akadi.studenthub.data.local.AkadiDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant

/** A sync failure; [message] is shown on Profile as is. */
/** Emits once the value has stayed put for [quiet], skipping the first value (the records as loaded). */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.settledChanges(quiet: Duration): Flow<T> = distinctUntilChanged().drop(1).debounce(quiet)

class SyncException(message: String) : Exception(message)

/** The Copper Finch API, called with the signed-in student's token. */
class AkadiApi(private val url: String, private val account: Account, private val http: Http) {
    val configured get() = url.isNotEmpty()

    suspend fun get(path: String): JsonObject = call("GET", path, null).second

    /** Returns the status too: a push answers 207-style partial results with 200. */
    suspend fun post(path: String, body: JsonObject): Pair<Int, JsonObject> = call("POST", path, body)

    private suspend fun call(method: String, path: String, body: JsonObject?): Pair<Int, JsonObject> {
        if (!configured) throw SyncException("Sync isn't set up in this build.")
        val token = try {
            account.accessToken()
        } catch (e: AuthException) {
            throw SyncException(e.message ?: "Sign in again to sync.")
        } ?: throw SyncException("Sign in to sync.")
        val (status, text) = try {
            withContext(Dispatchers.IO) {
                http.send(method, "$url$path", mapOf("Authorization" to "Bearer $token", "Content-Type" to "application/json"), body?.toString())
            }
        } catch (e: IOException) {
            throw SyncException("Couldn't reach Akadi. Your records are safe on this phone; sync will try again.")
        }
        val envelope = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        val data = envelope?.get("data") as? JsonObject ?: JsonObject(emptyMap())
        return when {
            status in 200..299 -> status to data
            status == 422 -> status to data
            status == 401 -> throw SyncException("Your sign-in has expired. Sign in again to sync.")
            status == 404 -> status to data
            status >= 500 -> throw SyncException("Akadi's server is having trouble. Sync will try again later.")
            else -> throw SyncException("Sync failed (${status}). Try again later.")
        }
    }
}

/**
 * Pushes local changes, then pulls the server's, table by table in parent-first order.
 * It works on the signed-in account's own space ([daoOf], [prefsOf], read at the start of each
 * run). State kept between runs (in that space's prefs): whose records these are, the last push
 * time per table, and the server's pull cursor per table.
 */
class Sync(private val api: AkadiApi, private val account: Account, private val daoOf: () -> AkadiDao, private val prefsOf: () -> SharedPreferences) {
    var running by mutableStateOf(false)
        private set
    // per user, so switching account or signing out shows that space's own status
    private val stamps = mutableStateMapOf<String?, String?>()
    private val errors = mutableStateMapOf<String?, String?>()
    val lastSynced: String? get() = account.session?.userId.let { u -> if (u in stamps) stamps[u] else prefsOf().getString(LAST, null) }
    val error: String? get() = errors[account.session?.userId]
    private lateinit var dao: AkadiDao
    private lateinit var prefs: SharedPreferences
    val configured get() = api.configured
    private val lock = Mutex()

    /** Runs one sync unless one is already running. Never throws; the outcome is in [error]. */
    suspend fun run() {
        if (!lock.tryLock()) return
        running = true
        val user = account.session?.userId
        try {
            dao = daoOf()
            prefs = prefsOf()
            syncAll()
            errors[user] = null
            stamps[user] = Instant.now().toString().also { prefs.edit { putString(LAST, it) } }
        } catch (e: SyncException) {
            errors[user] = e.message
        } finally {
            running = false
            lock.unlock()
        }
    }

    /** Forgets the shown status (after Clear all data; the spaces clear their own sync state). */
    fun reset() {
        stamps.clear()
        errors.clear()
    }

    private suspend fun syncAll() {
        val user = account.session?.userId ?: throw SyncException("Sign in to sync.")
        val owner = prefs.getString(OWNER, null)
        if (owner != null && owner != user) {
            throw SyncException("This phone has another account's records. Clear all data, then sync.")
        }
        prefs.edit { putString(OWNER, user) } // this space is this account's
        val skipped = mutableListOf<String>()
        skipped += push(TERMS, dao.allTerms())
        skipped += push(SUBJECTS, dao.allSubjects())
        skipped += push(GRADES, dao.allGrades())
        skipped += push(WORK_ITEMS, dao.allWorkItems())
        skipped += push(FOCUS_SESSIONS, dao.allFocusSessions())
        skipped += push(CLASS_TIMES, dao.allClassTimes())
        pull(TERMS, dao.allTerms(), dao::upsertTerm)
        pull(SUBJECTS, dao.allSubjects(), dao::upsertSubject)
        pull(GRADES, dao.allGrades(), dao::upsertGrade)
        pull(WORK_ITEMS, dao.allWorkItems(), dao::upsertWorkItem)
        pull(FOCUS_SESSIONS, dao.allFocusSessions(), dao::upsertFocusSession)
        pull(CLASS_TIMES, dao.allClassTimes(), dao::upsertClassTime)
        if (skipped.isNotEmpty()) {
            throw SyncException("${skipped.size} record(s) couldn't be backed up. The rest synced.")
        }
    }

    /** Pushes rows changed since the last push; returns the uuids the server didn't take. */
    private suspend fun <E : Any> push(table: SyncTable<E>, rows: List<E>): List<String> {
        val since = prefs.getString(PUSHED + table.name, null)?.let(::instant)
        val changed = rows.filter { since == null || instant(table.updatedAt(it)) > since }
            .sortedBy { instant(table.updatedAt(it)) }
        if (changed.isEmpty()) return emptyList()
        val skipped = mutableListOf<String>()
        for (batch in changed.chunked(BATCH)) {
            val (status, data) = api.post("/api/sync/${table.name}", rowsBody(table, batch))
            if (status == 404) return emptyList() // a server without this table yet; push it all once it has one
            skipped += if (status == 422) {
                // One row broke a database rule and took the batch down; send them singly.
                batch.flatMap { one ->
                    val (s, d) = api.post("/api/sync/${table.name}", rowsBody(table, listOf(one)))
                    if (s == 422) listOf(table.id(one)) else results(d)
                }
            } else {
                results(data)
            }
        }
        if (skipped.isEmpty()) prefs.edit { putString(PUSHED + table.name, table.updatedAt(changed.last())) }
        return skipped
    }

    private fun <E : Any> rowsBody(table: SyncTable<E>, rows: List<E>) =
        buildJsonObject { put("rows", JsonArray(rows.map(table.toJson))) }

    /** Uuids the server skipped (orphan, forbidden, invalid). "unchanged" rows are pulled back later. */
    private fun results(data: JsonObject): List<String> =
        (data["results"] as? JsonArray).orEmpty().map { it.jsonObject }
            .filter { it["status"]?.jsonPrimitive?.content !in setOf("applied", "unchanged") }
            .map { it["uuid"]?.jsonPrimitive?.content.orEmpty() }

    private suspend fun <E : Any> pull(table: SyncTable<E>, local: List<E>, save: suspend (E) -> Unit) {
        val byId = local.associateBy(table.id).toMutableMap()
        var since = prefs.getString(SINCE + table.name, null)
        var after = prefs.getString(AFTER + table.name, null)
        repeat(MAX_PAGES) {
            val query = buildString {
                append("?limit=$BATCH")
                since?.let { append("&since=").append(URLEncoder.encode(it, "UTF-8")) }
                after?.let { append("&after=").append(it) }
            }
            val data = api.get("/api/sync/${table.name}$query")
            for (item in (data["items"] as? JsonArray).orEmpty()) {
                val remote = item.jsonObject
                val existing = byId[remote[table.key]?.jsonPrimitive?.content]
                val incoming = runCatching { table.fromJson(remote, existing) }.getOrNull() ?: continue
                // Local wins only when strictly newer; it will be pushed next time.
                if (existing == null || instant(table.updatedAt(existing)) <= instant(table.updatedAt(incoming))) {
                    runCatching { save(incoming) } // a row whose parent is missing locally is skipped
                    byId[table.id(incoming)] = incoming
                }
            }
            val page = data["page"] as? JsonObject
            val next = page?.get("next") as? JsonObject
            if (next != null) {
                since = next["since"]?.jsonPrimitive?.content
                after = next["after"]?.jsonPrimitive?.content
                prefs.edit { putString(SINCE + table.name, since); putString(AFTER + table.name, after) }
            }
            if ((page?.get("hasMore") as? JsonPrimitive)?.booleanOrNull != true) return
        }
    }

    private companion object {
        const val BATCH = 100
        const val MAX_PAGES = 50
        const val OWNER = "owner"
        const val LAST = "last_synced"
        const val PUSHED = "pushed_until."
        const val SINCE = "since."
        const val AFTER = "after."
    }
}

/** Deletes the account on the server; the caller then clears the phone and signs out. */
suspend fun AkadiApi.deleteAccount() {
    val (status, _) = post("/api/account/delete", buildJsonObject { put("confirm", true) })
    if (status !in 200..299 && status != 404) throw SyncException("The account couldn't be deleted. Try again.")
}
