package com.akadi.studenthub.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Guest data on this device. Version 1 is the first shipped schema; every later
 * change needs a Migration and a migration test against `app/schemas/`.
 */
@Database(
    entities = [TermEntity::class, SubjectEntity::class, SubjectGradeEntity::class, WorkItemEntity::class, FocusSessionEntity::class, SubjectScoresEntity::class, ClassTimeEntity::class],
    version = 8,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 7, to = 8)],
)
abstract class AkadiDatabase : RoomDatabase() {
    abstract fun dao(): AkadiDao

    companion object {
        const val NAME = "akadi.db"

        fun create(context: Context, name: String = NAME): AkadiDatabase =
            Room.databaseBuilder(context.applicationContext, AkadiDatabase::class.java, name).build()
    }
}
