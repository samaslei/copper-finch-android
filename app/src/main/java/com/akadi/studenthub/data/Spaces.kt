package com.akadi.studenthub.data

import android.content.Context
import android.content.SharedPreferences
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.local.AkadiDatabase
import java.io.File

/**
 * One database per user of this phone: `akadi.db` for the guest and `akadi-<user id>.db` for
 * each account, each with its own sync state. Guest records never go into an account.
 */
class Spaces(private val context: Context, private val account: Account) {
    class Space(val db: AkadiDatabase, val repo: AkadiRepository, val syncPrefs: SharedPreferences)

    private val open = mutableMapOf<String, Space>()

    init { adoptOldDatabase() }

    @Synchronized
    fun of(userId: String?): Space = open.getOrPut(userId ?: GUEST) {
        val db = AkadiDatabase.create(context, dbName(userId))
        Space(db, RoomAkadiRepository(db), context.getSharedPreferences(prefsName(userId), Context.MODE_PRIVATE))
    }

    fun current(): Space = of(account.session?.userId)

    /** Closes and deletes a space's database and sync state, such as the guide's sample. */
    @Synchronized
    fun drop(key: String) {
        open.remove(key)?.db?.close()
        context.deleteDatabase(dbName(key))
        context.getSharedPreferences(prefsName(key), Context.MODE_PRIVATE).edit().clear().commit()
    }

    /** Empties one space: its records and its sync state. */
    suspend fun clear(userId: String?) {
        val space = of(userId)
        space.repo.clearAll()
        space.syncPrefs.edit().clear().commit()
    }

    /** Empties the guest's space and every account's space on this phone. */
    suspend fun clearAll() {
        val users = context.databaseList().mapNotNull { name ->
            when {
                name == AkadiDatabase.NAME -> GUEST
                name.startsWith(ACCOUNT_PREFIX) && name.endsWith(".db") -> name.removePrefix(ACCOUNT_PREFIX).removeSuffix(".db")
                else -> null
            }
        }
        (users + open.keys).distinct().forEach { clear(it.takeIf { it != GUEST }) }
    }

    /**
     * Before spaces, one `akadi.db` held everything and became the account's once it synced. If
     * someone is (or was) signed in, that file is theirs: it moves to their space with its sync
     * state, and the guest starts empty.
     */
    private fun adoptOldDatabase() {
        val oldPrefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
        val owner = oldPrefs.getString("owner", null) ?: account.session?.userId ?: return
        val old = context.getDatabasePath(AkadiDatabase.NAME)
        val target = context.getDatabasePath(dbName(owner))
        if (!old.exists() || target.exists()) return
        listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
            File(old.path + suffix).takeIf { it.exists() }?.renameTo(File(target.path + suffix))
        }
        val moved = context.getSharedPreferences(prefsName(owner), Context.MODE_PRIVATE).edit()
        oldPrefs.all.forEach { (key, value) -> if (value is String) moved.putString(key, value) }
        moved.commit()
        oldPrefs.edit().clear().commit()
    }

    companion object {
        /** The guide's sample semester: its own space, deleted when the guide ends. Account ids are UUIDs, so it never clashes. */
        const val SAMPLE = "sample"
        private const val GUEST = ""
        private const val ACCOUNT_PREFIX = "akadi-"
        private fun dbName(userId: String?) = if (userId == null) AkadiDatabase.NAME else "$ACCOUNT_PREFIX$userId.db"
        private fun prefsName(userId: String?) = if (userId == null) "sync-guest" else "sync-$userId"
    }
}
