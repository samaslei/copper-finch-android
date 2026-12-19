package com.akadi.studenthub.data.sync

import java.time.Instant
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.runBlocking
import com.akadi.studenthub.grading.TermKey
import com.akadi.studenthub.grading.Semester
import com.akadi.studenthub.data.ClassInput
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.akadi.studenthub.data.RoomAkadiRepository
import com.akadi.studenthub.data.WorkInput
import com.akadi.studenthub.data.WorkType
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.AuthSession
import com.akadi.studenthub.data.auth.Http
import com.akadi.studenthub.data.auth.SessionStore
import com.akadi.studenthub.data.auth.SupabaseAuth
import com.akadi.studenthub.data.local.AkadiDatabase
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URLDecoder
import java.time.LocalDate

/** A small stand-in for /api/sync: last-write-wins push and a keyset-cursor pull, as the API documents. */
private class FakeApi : Http {
    val tables = mutableMapOf<String, MutableMap<String, JsonObject>>()
    val keys = mapOf("terms" to "term_uuid", "subjects" to "subject_uuid", "subject_grades" to "grade_uuid",
        "work_items" to "work_uuid", "focus_sessions" to "session_uuid", "class_times" to "class_uuid")
    var rejectUuid: String? = null
    /** Acts like the server before schema v1.0.3: no class_times table, no work_items end_date or length_minutes. */
    var oldServer = false
    /** Like the server's unique index: one live current semester. */
    var oneCurrentTerm = false
    /** Runs as a pull of this table is answered, such as an edit made while it is on its way. */
    var whilePulling: Pair<String, () -> Unit>? = null
    var pushes = 0
    /** Answers instead of the server: a dead connection, a timeout, an error page. */
    var answer: (() -> Pair<Int, String>)? = null

    fun rows(table: String) = tables[table].orEmpty().values

    override fun send(method: String, url: String, headers: Map<String, String>, body: String?): Pair<Int, String> {
        assertEquals("Bearer access", headers["Authorization"])
        answer?.let { return it() }
        val path = url.removePrefix("https://api.test")
        val table = path.removePrefix("/api/sync/").substringBefore("?")
        if (oldServer && table == "class_times") return 404 to """{"data":null}"""
        val store = tables.getOrPut(table) { mutableMapOf() }
        val key = keys.getValue(table)
        if (method == "POST") {
            pushes++
            val rows = Json.parseToJsonElement(body!!).jsonObject.getValue("rows").jsonArray.map { it.jsonObject }
            if (rows.any { it[key]?.jsonPrimitive?.content == rejectUuid }) return 422 to """{"data":null}"""
            if (oneCurrentTerm && table == "terms") {
                val inserts = rows.filter { it.str(key) !in store && it.str("is_current") == "true" }
                if (inserts.isNotEmpty() && store.values.any { it.str("is_current") == "true" }) return 422 to """{"data":null}"""
            }
            val results = rows.map { row ->
                val id = row.getValue(key).jsonPrimitive.content
                val unknown = if (oldServer && table == "work_items") row.keys.filter { it == "end_date" || it == "length_minutes" } else emptyList()
                if (unknown.isNotEmpty()) return@map buildJsonObject {
                    put("uuid", id); put("status", "invalid")
                    put("message", "The record contains columns that cannot be written: ${unknown.sorted().joinToString(", ")}.")
                }
                val old = store[id]
                val newer = old == null || instant(row.str("updated_at")) > instant(old.str("updated_at"))
                if (newer) store[id] = row
                buildJsonObject { put("uuid", id); put("status", if (newer) "applied" else "unchanged") }
            }
            return 200 to """{"data":{"results":${JsonArray(results)}}}"""
        }
        val query = path.substringAfter("?").split("&").associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        val since = query["since"]?.let(::instant)
        val after = query["after"]
        val ordered = store.values.sortedWith(compareBy({ instant(it.str("updated_at")) }, { it.str(key) }))
            .filter { since == null || instant(it.str("updated_at")) > since ||
                (instant(it.str("updated_at")) == since && (after == null || it.str(key) > after)) }
        val page = ordered.take(query.getValue("limit").toInt())
        val last = page.lastOrNull()
        val next = last?.let { """{"since":"${it.str("updated_at")}","after":"${it.str(key)}"}""" } ?: "null"
        whilePulling?.takeIf { it.first == table }?.let { whilePulling = null; it.second() }
        return 200 to """{"data":{"items":${JsonArray(page)},"page":{"hasMore":${ordered.size > page.size},"next":$next}}}"""
    }

    private fun JsonObject.str(k: String) = getValue(k).jsonPrimitive.content
}

private class Phone(context: Context, name: String, api: FakeApi, user: String = "user-1") {
    val db = Room.inMemoryDatabaseBuilder(context, AkadiDatabase::class.java).build()
    val repo = RoomAkadiRepository(db)
    val prefs = context.getSharedPreferences("sync-test-$name", Context.MODE_PRIVATE).also { it.edit().clear().commit() }
    val account = Account(
        SupabaseAuth("https://auth.test", "key", { _, _, _, _ -> error("no auth calls") }),
        object : SessionStore {
            override fun load() = AuthSession("access", "refresh", Long.MAX_VALUE / 2, user, "e@x.co")
            override fun save(session: AuthSession?) = Unit
        },
    )
    val sync = Sync(AkadiApi("https://api.test", account, api), account, { db }, { prefs })
}

@RunWith(AndroidJUnit4::class)
class SyncTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val api = FakeApi()
    private val phones = mutableListOf<Phone>()
    private fun phone(name: String, user: String = "user-1") = Phone(context, name, api, user).also { phones += it }

    @After fun close() = phones.forEach { it.db.close() }

    @Test
    fun anOlderServerBacksUpWhatItCanAndTheRestWaitsForIt() = runTest {
        api.oldServer = true
        val a = phone("old")
        a.repo.loadSample()
        val subject = a.db.dao().allSubjects().first().subjectUuid
        val today = java.time.LocalDate.now()
        a.repo.saveClassTime(null, ClassInput(subject, setOf(java.time.DayOfWeek.MONDAY), 480, 90))
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "Read", null, today, endDate = today.plusDays(2)))
        a.repo.saveWorkItem(null, WorkInput(WorkType.Deadline, "Essay", null, today))
        a.sync.run()
        assertNull(a.sync.error) // nothing failed
        // the old server took the plain assignment; the class and the multi-day to-do wait whole
        assertEquals(listOf("Essay"), api.rows("work_items").map { it["title"]?.jsonPrimitive?.content })
        assertEquals(2, a.sync.waiting)
        assertEquals(today.plusDays(2).toString(), a.db.dao().allWorkItems().first { it.title == "Read" }.endDate)

        api.oldServer = false // the server is updated
        a.sync.run()
        assertNull(a.sync.error)
        assertEquals(0, a.sync.waiting)
        assertEquals(1, api.rows("class_times").size)
        assertEquals(today.plusDays(2).toString(), api.rows("work_items").first { it["title"]?.jsonPrimitive?.content == "Read" }["end_date"]?.jsonPrimitive?.content)
    }

    @Test
    fun firstSyncBacksUpGuestRecordsAndRepeatsSendNothing() = runTest {
        val a = phone("a")
        a.repo.loadSample()
        a.sync.run()
        assertNull(a.sync.error)
        assertEquals(a.db.dao().allTerms().size, api.rows("terms").size)
        assertEquals(a.db.dao().allSubjects().size, api.rows("subjects").size)
        assertEquals(a.db.dao().allGrades().size, api.rows("subject_grades").size)
        val pushes = api.pushes
        a.sync.run()
        assertEquals("nothing changed, so nothing is pushed", pushes, api.pushes)
    }

    @Test
    fun aNewPhoneRestoresTheSameRecords() = runTest {
        val a = phone("a")
        a.repo.loadSample()
        a.sync.run()
        val b = phone("b")
        b.sync.run()
        assertNull(b.sync.error)
        val termsA = a.db.dao().allTerms().sortedBy { it.termUuid }
        val termsB = b.db.dao().allTerms().sortedBy { it.termUuid }
        assertEquals(termsA.map { it.copy(createdAt = "", updatedAt = "") }, termsB.map { it.copy(createdAt = "", updatedAt = "") })
        val gradesA = a.db.dao().allGrades().sortedBy { it.gradeUuid }
        val gradesB = b.db.dao().allGrades().sortedBy { it.gradeUuid }
        // Same grades, and the INC period derived from the missing grade matches.
        assertEquals(gradesA.map { it.copy(createdAt = "", updatedAt = "") }, gradesB.map { it.copy(createdAt = "", updatedAt = "") })
        assertEquals(a.db.dao().allSubjects().size, b.db.dao().allSubjects().size)
    }

    @Test
    fun aPulledTermChangeKeepsItsSubjects() = runTest {
        val a = phone("a")
        a.repo.loadSample()
        a.sync.run()
        val b = phone("b")
        b.sync.run()
        val subjects = a.db.dao().allSubjects().size
        val term = b.db.dao().allTerms().first()
        b.db.dao().upsertTerm(term.copy(endsOn = "2027-05-31", updatedAt = java.time.Instant.now().plusSeconds(5).toString()))
        b.sync.run()
        a.sync.run()
        assertEquals("2027-05-31", a.db.dao().term(term.termUuid)?.endsOn)
        assertEquals(subjects, a.db.dao().allSubjects().size)
    }

    @Test
    fun theNewerEditWinsOnBothPhones() = runTest {
        val a = phone("a")
        val id = a.repo.saveWorkItem(null, WorkInput(WorkType.Deadline, "Essay", null, LocalDate.now().plusDays(3)))
        a.sync.run()
        val b = phone("b")
        b.sync.run()
        val later = java.time.Instant.now().plusSeconds(60).toString()
        val earlier = java.time.Instant.now().plusSeconds(30).toString()
        b.db.dao().upsertWorkItem(b.db.dao().workItem(id)!!.copy(title = "Essay v2", updatedAt = later))
        a.db.dao().upsertWorkItem(a.db.dao().workItem(id)!!.copy(title = "Essay (old edit)", updatedAt = earlier))
        b.sync.run()
        a.sync.run()
        assertEquals("Essay v2", a.db.dao().workItem(id)?.title)
    }

    @Test
    fun anEditMadeWhileSyncingIsKept() = runTest {
        val a = phone("a")
        val id = a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "First", null, LocalDate.now()))
        api.whilePulling = "work_items" to {
            runBlocking { a.repo.saveWorkItem(id, WorkInput(WorkType.Task, "Second", null, LocalDate.now())) }
        }
        a.sync.run()
        assertEquals("Second", a.db.dao().workItem(id)?.title)
        a.sync.run()
        assertEquals("Second", api.rows("work_items").single().getValue("title").jsonPrimitive.content)
    }

    @Test
    fun anEditSentLateStillReachesTheOtherPhone() = runTest {
        val a = phone("a")
        val b = phone("b")
        val id = a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "First", null, LocalDate.now()))
        a.sync.run()
        b.sync.run()
        b.repo.saveWorkItem(id, WorkInput(WorkType.Task, "Edited offline", null, LocalDate.now())) // b hasn't synced yet
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "Later", null, LocalDate.now()))
        a.sync.run()
        b.sync.run()
        a.sync.run(catchUp = true)
        assertEquals("Edited offline", a.db.dao().workItem(id)?.title)
    }

    @Test
    fun twoCurrentSemestersSettleOnTheNewest() = runTest {
        api.oneCurrentTerm = true
        val a = phone("a")
        a.repo.createTerm(TermKey(2026, Semester.FIRST))
        a.sync.run()
        val b = phone("b")
        val newest = b.repo.createTerm(TermKey(2026, Semester.SECOND))
        b.sync.run()
        assertNull(b.sync.error)
        a.sync.run()
        listOf(a, b).forEach { p -> assertEquals(listOf(newest), p.db.dao().allTerms().filter { it.isCurrent }.map { it.termUuid }) }
        assertEquals(2, api.rows("terms").size)
    }

    @Test
    fun aMarkFromAFastClockDoesNotHideNewEdits() = runTest {
        val a = phone("a")
        a.prefs.edit().putString("pushed_until.work_items", java.time.Instant.now().plusSeconds(86_400).toString()).commit()
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "New", null, LocalDate.now()))
        a.sync.run()
        assertEquals(1, api.rows("work_items").size)
    }

    @Test
    fun anotherAccountsRecordsAreNeverPushed() = runTest {
        val a = phone("a", user = "user-1")
        a.repo.loadSample()
        a.prefs.edit().putString("owner", "user-0").commit()
        a.sync.run()
        assertTrue(a.sync.error!!.startsWith("This phone has another account's records"))
        assertEquals(0, api.pushes)
    }

    /** Whatever goes wrong, the record stays, the app says so, and the next good sync backs it up. */
    private suspend fun failsThenRecovers(name: String, message: String, answer: () -> Pair<Int, String>) {
        val a = phone(name)
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, name, null, LocalDate.now()))
        api.answer = answer
        a.sync.run()
        assertEquals(name, message, a.sync.error)
        assertNull(name, a.sync.lastSynced)
        assertEquals(name, 1, a.db.dao().allWorkItems().size)
        api.answer = null
        a.sync.run()
        assertNull(name, a.sync.error)
        assertTrue("$name was never backed up", api.rows("work_items").any { it.getValue("title").jsonPrimitive.content == name })
    }

    @Test
    fun offlineSlowOrRefusedKeepsTheRecordAndBacksItUpLater() = runTest {
        val unreachable = "Couldn't reach Akadi. Your records are safe on this phone; sync will try again."
        failsThenRecovers("offline", unreachable) { throw UnknownHostException("api.test") }
        failsThenRecovers("slow", unreachable) { throw SocketTimeoutException("Read timed out") }
        failsThenRecovers("server error", "Akadi's server is having trouble. Sync will try again later.") { 503 to "<html>" }
    }

    @Test
    fun aReplyInTheWrongFormatIsNeverTakenAsABackup() = runTest {
        val odd = "Akadi's server sent a reply the app can't read. Try again later."
        failsThenRecovers("page", odd) { 200 to "<html>Service unavailable</html>" }
        failsThenRecovers("empty", odd) { 200 to "" }
        failsThenRecovers("other shape", odd) { 200 to """{"data":{}}""" }
    }

    /** 1.0.8 and older could mark a record as backed up when it wasn't; updating sends it. */
    @Test
    fun updatingResendsARecordWronglyMarkedAsBackedUp() = runTest {
        val a = phone("a")
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "Missed", null, LocalDate.now()))
        a.prefs.edit().putString("owner", "user-1").putString("pushed_until.work_items", Instant.now().toString()).commit()
        a.sync.run()
        assertNull(a.sync.error)
        assertEquals(1, api.rows("work_items").size)
        val sent = api.pushes
        a.sync.run() // only once
        assertEquals(sent, api.pushes)
    }

    @Test
    fun oneBadRowDoesNotBlockTheRest() = runTest {
        val a = phone("a")
        val bad = a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "Bad", null, LocalDate.now()))
        a.repo.saveWorkItem(null, WorkInput(WorkType.Task, "Good", null, LocalDate.now()))
        api.rejectUuid = bad
        a.sync.run()
        assertEquals("1 record(s) couldn't be backed up. The rest synced.", a.sync.error)
        assertEquals(listOf("Good"), api.rows("work_items").map { it.getValue("title").jsonPrimitive.content })
        api.rejectUuid = null
        a.sync.run() // not marked as pushed, so it goes next time
        assertNull(a.sync.error)
        assertEquals(2, api.rows("work_items").size)
    }
}
