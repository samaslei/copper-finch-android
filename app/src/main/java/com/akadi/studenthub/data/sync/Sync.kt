package com.akadi.studenthub.data.sync

import kotlinx.coroutines.CancellationException
import androidx.room.withTransaction
import android.database.SQLException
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
import com.akadi.studenthub.data.local.AkadiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.JsonNull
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

/** Emits once the value has stayed put for [quiet], skipping the first value (the records as loaded). */
@OptIn(FlowPreview::class)
fun <T> Flow<T>.settledChanges(quiet: Duration): Flow<T> = distinctUntilChanged().drop(1).debounce(quiet)

/** A sync failure; [message] is shown on Profile as is. */
class SyncException(message: String) : Exception(message)

private const val UNREADABLE = "Akadi's server sent a reply the app can't read. Try again later."

/** The Copper Finch API, called with the signed-in student's token. */
class AkadiApi(private val url: String, private val account: Account, private val http: Http) {
    val configured get() = url.isNotEmpty()

    /** Null when the server has no such path: it may be older than the app. */
    suspend fun get(path: String): JsonObject? = call("GET", path, null).let { (status, data) -> data.takeIf { status in 200..299 } }

    /** Returns the status too: a push answers 207-style partial results with 200. */
    suspend fun post(path: String, body: JsonObject): Pair<Int, JsonObject> = call("POST", path, body)

    private suspend fun call(method: String, path: String, body: JsonObject?): Pair<Int, JsonObject> {
        if (!configured) throw SyncException("Sync isn't set up in this build.")
        val token = token()
        var reply = send(method, path, body, token)
        // The token looked fine here but not to the server (a wrong clock, say): get a new one, once.
        if (reply.first == 401) reply = send(method, path, body, token(rejected = token))
        val (status, text) = reply
        val envelope = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
        val data = envelope?.get("data") as? JsonObject
        return when {
            // Not Akadi's answer, such as a host's own page: taking it as one would count records as backed up.
            status in 200..299 && data == null || (status == 422 || status == 404) && envelope == null -> throw SyncException(UNREADABLE)
            status in 200..299 -> status to data!!
            status == 422 -> status to (data ?: JsonObject(emptyMap()))
            status == 401 -> throw SyncException("Your sign-in has expired. Sign in again to sync.")
            status == 404 -> status to (data ?: JsonObject(emptyMap()))
            status >= 500 -> throw SyncException("Akadi's server is having trouble. Sync will try again later.")
            else -> throw SyncException("Sync failed (${status}). Try again later.")
        }
    }

    private suspend fun token(rejected: String? = null): String = try {
        account.accessToken(rejected)
    } catch (e: AuthException) {
        throw SyncException(e.message ?: "Sign in again to sync.")
    } ?: throw SyncException("Sign in to sync.")

    private suspend fun send(method: String, path: String, body: JsonObject?, token: String): Pair<Int, String> = try {
        withContext(Dispatchers.IO) {
            http.send(method, "$url$path", mapOf("Authorization" to "Bearer $token", "Content-Type" to "application/json"), body?.toString())
        }
    } catch (e: IOException) {
        throw SyncException("Couldn't reach Akadi. Your records are safe on this phone; sync will try again.")
    }
}

/**
 * Pushes local changes, then pulls the server's, table by table in parent-first order.
 * It works on the signed-in account's own space ([dbOf], [prefsOf], read at the start of each
 * run). State kept between runs (in that space's prefs): whose records these are, the last push
 * time per table, and the server's pull cursor per table.
 */
class Sync(private val api: AkadiApi, private val account: Account, private val dbOf: () -> AkadiDatabase, private val prefsOf: () -> SharedPreferences) {
    var running by mutableStateOf(false)
        private set
    // per user, so switching account or signing out shows that space's own status
    private val stamps = mutableStateMapOf<String?, String?>()
    private val errors = mutableStateMapOf<String?, String?>()
    val lastSynced: String? get() = account.session?.userId.let { u -> if (u in stamps) stamps[u] else prefsOf().getString(LAST, null) }
    val error: String? get() = errors[account.session?.userId]
    private val waits = mutableStateMapOf<String?, Int>()
    /** Records the server can't take yet (it's older than the app); they stay on the phone and retry. */
    val waiting: Int get() = waits[account.session?.userId] ?: 0
    private lateinit var db: AkadiDatabase
    private val dao get() = db.dao()
    /** Whose records this run is syncing. */
    private var user: String? = null
    /** Sync once more when this run ends: something changed, or was asked for, while it ran. */
    private var again = false
    private var catchUp = false
    private var startedAt: Instant = Instant.EPOCH
    private lateinit var prefs: SharedPreferences
    val configured get() = api.configured
    private val lock = Mutex()

    /**
     * Syncs, or if a sync is already running, has it go once more. Never throws; the outcome is in
     * [error]. With [catchUp] it looks back over the last weeks too, for edits another phone made
     * offline and sent late.
     */
    suspend fun run(catchUp: Boolean = false) {
        if (!lock.tryLock()) {
            again = true
            return
        }
        running = true
        this.catchUp = catchUp
        try {
            do {
                again = false
                once()
            } while (again)
        } finally {
            running = false
            lock.unlock()
        }
    }

    private suspend fun once() {
        user = account.session?.userId
        try {
            db = dbOf()
            prefs = prefsOf()
            startedAt = Instant.now()
            waits[user] = syncAll()
            errors[user] = null
            stamps[user] = Instant.now().toString().also { prefs.edit { putString(LAST, it) } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Signing out stops a sync; that isn't a failure to show at the next sign-in.
            if (account.session?.userId == user) errors[user] = (e as? SyncException)?.message ?: "Sync failed. Your records are safe on this phone."
        }
    }

    /** Stops when the account changed while a request was out, so no account's records reach another's. */
    private fun checkUser() {
        if (account.session?.userId != user) throw SyncException("Sign in to sync.")
    }

    /** Forgets the shown status (after Clear all data; the spaces clear their own sync state). */
    fun reset() {
        stamps.clear()
        errors.clear()
        waits.clear()
    }

    /** Returns how many records wait for a newer server. */
    private suspend fun syncAll(): Int {
        val user = user ?: throw SyncException("Sign in to sync.")
        val owner = prefs.getString(OWNER, null)
        if (owner != null && owner != user) {
            throw SyncException("This phone has another account's records. Clear all data, then sync.")
        }
        prefs.edit { putString(OWNER, user) } // this space is this account's
        // Up to 1.0.8 an unreadable reply could mark records as backed up, so send everything once more.
        if (!prefs.getBoolean(RESENT, false)) prefs.edit {
            prefs.all.keys.filter { it.startsWith(PUSHED) }.forEach(::remove)
            putBoolean(RESENT, true)
        }
        val pushed = listOf(
            push(TERMS, dao.allTerms()),
            push(SUBJECTS, dao.allSubjects()),
            push(GRADES, dao.allGrades()),
            push(WORK_ITEMS, dao.allWorkItems()),
            push(FOCUS_SESSIONS, dao.allFocusSessions()),
            push(CLASS_TIMES, dao.allClassTimes()),
        )
        val skipped = pushed.flatMap { it.skipped }
        pull(TERMS, dao::term, dao::upsertTerm)
        pull(SUBJECTS, dao::anySubject, dao::upsertSubject)
        pull(GRADES, dao::anyGrade, dao::upsertGrade)
        pull(WORK_ITEMS, dao::anyWorkItem, dao::upsertWorkItem)
        pull(FOCUS_SESSIONS, dao::focusSession, dao::upsertFocusSession)
        pull(CLASS_TIMES, dao::anyClassTime, dao::upsertClassTime)
        catchUp = false
        settleDoubles()
        if (skipped.isNotEmpty()) {
            throw SyncException("${skipped.size} record(s) couldn't be backed up. The rest synced.")
        }
        return pushed.sumOf { it.waiting }
    }

    /**
     * Two phones can each start a semester, or grade the same subject, before they meet. The server
     * allows one current semester and one grade per subject, so it would refuse the second for good:
     * keep the newest, and send the one that gives way first.
     */
    private suspend fun settleDoubles() = db.withTransaction {
        val current = dao.allTerms().filter { it.isCurrent && it.archivedAt == null }
        if (current.size > 1) {
            val keep = current.maxBy { instant(it.createdAt) }
            val now = stampAfter(current.map { it.updatedAt })
            (current - keep).forEach { dao.upsertTerm(it.copy(isCurrent = false, updatedAt = now.toString())) }
            dao.upsertTerm(keep.copy(updatedAt = now.plusMillis(1).toString()))
            again = true
        }
        dao.allGrades().filter { it.archivedAt == null }.groupBy { it.subjectUuid }.values.filter { it.size > 1 }.forEach { rows ->
            val keep = rows.maxBy { instant(it.updatedAt) }
            val now = stampAfter(rows.map { it.updatedAt })
            (rows - keep).forEach { dao.upsertGrade(it.copy(archivedAt = now.toString(), updatedAt = now.toString())) }
            dao.upsertGrade(keep.copy(updatedAt = now.plusMillis(1).toString()))
            again = true
        }
    }

    /** Now, or just after the latest of [times] when a phone's clock was ahead. */
    private fun stampAfter(times: List<String>): Instant = maxOf(Instant.now(), times.maxOf(::instant).plusMillis(1))

    /** Pushes rows changed since the last push; returns the uuids the server didn't take. */
    private class Pushed(val skipped: List<String> = emptyList(), val waiting: Int = 0)

    private class Refusal(val uuid: String, val message: String?)

    private suspend fun <E : Any> push(table: SyncTable<E>, rows: List<E>): Pushed {
        // A mark ahead of the clock would hide new edits until the clock caught up, so it doesn't count.
        val since = prefs.getString(PUSHED + table.name, null)?.let(::instant)?.takeIf { it <= startedAt }
        val changed = rows.filter { since == null || instant(table.updatedAt(it)) > since }
            .sortedBy { instant(table.updatedAt(it)) }
        if (changed.isEmpty()) return Pushed()
        val skipped = mutableListOf<String>()
        var waiting = 0
        for (batch in changed.chunked(BATCH)) {
            val (status, data) = post(table, batch.map(table.toJson))
            // a server without this table yet; they wait, and push in full once it has one
            if (status == 404) return Pushed(waiting = changed.size)
            val refused = if (status == 422) {
                // One row broke a database rule and took the batch down; send them singly.
                batch.flatMap { one ->
                    val (s, d) = post(table, listOf(table.toJson(one)))
                    if (s == 422) listOf(Refusal(table.id(one), null)) else refusals(d)
                }
            } else {
                refusals(data)
            }
            // An older server refuses columns it doesn't know yet. A row that only has them empty goes
            // again without them. A row that uses them waits whole: sent without them, the server
            // would keep that copy and refuse the full one later, as it has the same updated_at.
            val tooNew = refused.filter { unwritableColumns(it.message).isNotEmpty() }
            skipped += (refused - tooNew.toSet()).map { it.uuid }
            if (tooNew.isNotEmpty()) {
                val columns = tooNew.flatMap { unwritableColumns(it.message) }.toSet()
                val ids = tooNew.map { it.uuid }.toSet()
                val (uses, empty) = batch.filter { table.id(it) in ids }
                    .partition { row -> columns.any { c -> table.toJson(row)[c].let { it != null && it !is JsonNull } } }
                waiting += uses.size
                if (empty.isNotEmpty()) {
                    val (s, d) = post(table, empty.map { JsonObject(table.toJson(it) - columns) })
                    skipped += if (s in 200..299) refusals(d).map { it.uuid } else empty.map(table.id)
                }
            }
        }
        // anything waiting is sent again next time, in full
        if (skipped.isEmpty() && waiting == 0) prefs.edit { putString(PUSHED + table.name, minOf(instant(table.updatedAt(changed.last())), startedAt).toString()) }
        return Pushed(skipped, waiting)
    }

    private suspend fun <E : Any> post(table: SyncTable<E>, rows: List<JsonObject>): Pair<Int, JsonObject> {
        checkUser()
        return api.post("/api/sync/${table.name}", buildJsonObject { put("rows", JsonArray(rows)) }).also { (status, data) ->
            checkUser()
            // one result per row, or some would pass as backed up
            if (status in 200..299 && (data["results"] as? JsonArray)?.size != rows.size) throw SyncException(UNREADABLE)
        }
    }

    /** Rows the server skipped (orphan, forbidden, invalid). "unchanged" rows are pulled back later. */
    private fun refusals(data: JsonObject): List<Refusal> =
        (data["results"] as? JsonArray).orEmpty().map { it.jsonObject }
            .filter { it["status"]?.jsonPrimitive?.content !in setOf("applied", "unchanged") }
            .map { Refusal(it["uuid"]?.jsonPrimitive?.content.orEmpty(), it["message"]?.jsonPrimitive?.contentOrNull) }

    private suspend fun <E : Any> pull(table: SyncTable<E>, find: suspend (String) -> E?, save: suspend (E) -> Unit) {
        var since = prefs.getString(SINCE + table.name, null)
        var after = prefs.getString(AFTER + table.name, null)
        // The cursor is when a row was edited, not when it arrived, so a late one sits behind it.
        if (catchUp && since != null) {
            since = instant(since).minus(LOOK_BACK).toString()
            after = null
        }
        var missed = false
        repeat(MAX_PAGES) {
            val query = buildString {
                append("?limit=$BATCH")
                since?.let { append("&since=").append(URLEncoder.encode(it, "UTF-8")) }
                after?.let { append("&after=").append(it) }
            }
            checkUser()
            val data = api.get("/api/sync/${table.name}$query") ?: return
            checkUser()
            for (item in data["items"] as? JsonArray ?: throw SyncException(UNREADABLE)) {
                val remote = item.jsonObject
                val id = remote[table.key]?.jsonPrimitive?.content ?: continue
                try {
                    // Read again here, not before the request: the student may have edited it meanwhile.
                    db.withTransaction {
                        val existing = find(id)
                        val incoming = runCatching { table.fromJson(remote, existing) }.getOrNull()
                        // Local wins only when strictly newer; it will be pushed next time.
                        if (incoming != null && (existing == null || instant(table.updatedAt(existing)) <= instant(table.updatedAt(incoming)))) save(incoming)
                    }
                } catch (_: SQLException) {
                    missed = true // its parent isn't here yet; the cursor stays, so it comes again
                }
            }
            val page = data["page"] as? JsonObject
            val next = page?.get("next") as? JsonObject
            if (next != null) {
                since = next["since"]?.jsonPrimitive?.content
                after = next["after"]?.jsonPrimitive?.content
                if (!missed) prefs.edit { putString(SINCE + table.name, since); putString(AFTER + table.name, after) }
            }
            if ((page?.get("hasMore") as? JsonPrimitive)?.booleanOrNull != true) return
        }
    }

    private companion object {
        const val BATCH = 100
        const val MAX_PAGES = 50
        val LOOK_BACK: java.time.Duration = java.time.Duration.ofDays(30)
        const val OWNER = "owner"
        const val LAST = "last_synced"
        const val PUSHED = "pushed_until."
        const val RESENT = "resent_after_008"
        const val SINCE = "since."
        const val AFTER = "after."
    }
}

/** Deletes the account on the server; the caller then clears the phone and signs out. */
suspend fun AkadiApi.deleteAccount() {
    val (status, _) = post("/api/account/delete", buildJsonObject { put("confirm", true) })
    if (status !in 200..299 && status != 404) throw SyncException("The account couldn't be deleted. Try again.")
}

/** Columns an older server said it can't write, from its "invalid" message; empty for any other refusal. */
internal fun unwritableColumns(message: String?): Set<String> =
    message?.substringAfter("columns that cannot be written: ", "")?.trimEnd('.')
        ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet().orEmpty()
