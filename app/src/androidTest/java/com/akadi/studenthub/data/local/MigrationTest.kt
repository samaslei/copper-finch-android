package com.akadi.studenthub.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AkadiDatabase::class.java)

    @Test
    fun version1TermsSurviveLaterVersions() {
        helper.createDatabase("m.db", 1).use {
            it.execSQL(
                "INSERT INTO terms (term_uuid, setup_uuid, name, state, is_current, created_at, updated_at) " +
                    "VALUES ('t1', 's', '1st Sem 2026–27', 'active', 1, 'x', 'x')",
            )
        }
        helper.runMigrationsAndValidate("m.db", 3, true).use { db ->
            db.query("SELECT COUNT(*) FROM terms").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM work_items").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM focus_sessions").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }

    @Test
    fun version4AddsAnEmptyScoresTable() {
        helper.createDatabase("m4.db", 3).use {
            it.execSQL(
                "INSERT INTO terms (term_uuid, setup_uuid, name, state, is_current, created_at, updated_at) " +
                    "VALUES ('t1', 's', '1st Sem 2026–27', 'active', 1, 'x', 'x')",
            )
        }
        helper.runMigrationsAndValidate("m4.db", 4, true).use { db ->
            db.query("SELECT COUNT(*) FROM terms").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM subject_scores").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }

    @Test
    fun version5AddsAnEmptyClassTimesTable() {
        helper.createDatabase("m5.db", 4).use {
            it.execSQL(
                "INSERT INTO terms (term_uuid, setup_uuid, name, state, is_current, created_at, updated_at) " +
                    "VALUES ('t1', 's', '1st Sem 2026–27', 'active', 1, 'x', 'x')",
            )
        }
        helper.runMigrationsAndValidate("m5.db", 5, true).use { db ->
            db.query("SELECT COUNT(*) FROM terms").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
            db.query("SELECT COUNT(*) FROM class_times").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        }
    }

    @Test
    fun version6GivesWorkItemsAnEmptyEndDate() {
        helper.createDatabase("m6.db", 5).use {
            it.execSQL(
                "INSERT INTO work_items (work_uuid, item_type, title, due_date, status, created_at, updated_at) " +
                    "VALUES ('w1', 'task', 'Read chapter 5', '2026-12-21', 'pending', 'x', 'x')",
            )
        }
        helper.runMigrationsAndValidate("m6.db", 6, true).use { db ->
            db.query("SELECT title, end_date FROM work_items").use { c ->
                c.moveToFirst(); assertEquals("Read chapter 5", c.getString(0)); assertEquals(true, c.isNull(1))
            }
        }
    }

    @Test
    fun version7GivesWorkItemsNoEndTime() {
        helper.createDatabase("m7.db", 6).use {
            it.execSQL(
                "INSERT INTO work_items (work_uuid, item_type, title, due_at, status, created_at, updated_at, end_date) " +
                    "VALUES ('w1', 'task', 'Study', '2026-12-21T07:00:00Z', 'pending', 'x', 'x', '2026-12-22')",
            )
        }
        helper.runMigrationsAndValidate("m7.db", 7, true).use { db ->
            db.query("SELECT end_date, length_minutes FROM work_items").use { c ->
                c.moveToFirst(); assertEquals("2026-12-22", c.getString(0)); assertEquals(true, c.isNull(1))
            }
        }
    }

    @Test
    fun version8KeepsClassTimesLive() {
        helper.createDatabase("m8.db", 7).use {
            it.execSQL(
                "INSERT INTO terms (term_uuid, setup_uuid, name, state, is_current, created_at, updated_at) " +
                    "VALUES ('t1', 's', '1st Sem 2026–27', 'active', 1, 'x', 'x')",
            )
            it.execSQL(
                "INSERT INTO subjects (subject_uuid, term_uuid, name, units, position, shape, created_at, updated_at) " +
                    "VALUES ('s1', 't1', 'Calc', '3.00', 0, 'Clover', 'x', 'x')",
            )
            it.execSQL(
                "INSERT INTO class_times (class_uuid, subject_uuid, days, start_minute, length_minutes, remind_minutes, created_at, updated_at) " +
                    "VALUES ('c1', 's1', '1,3', 540, 90, 10, 'x', 'x')",
            )
        }
        helper.runMigrationsAndValidate("m8.db", 8, true).use { db ->
            db.query("SELECT days, archived_at FROM class_times").use { c ->
                c.moveToFirst(); assertEquals("1,3", c.getString(0)); assertEquals(true, c.isNull(1))
            }
        }
    }
}
