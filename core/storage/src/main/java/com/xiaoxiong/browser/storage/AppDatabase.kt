package com.xiaoxiong.browser.storage

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScriptEntity::class,
        ScriptVersionEntity::class,
        WindowEntity::class,
        ScheduledTaskEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
    abstract fun windowDao(): WindowDao
    abstract fun scheduledTaskDao(): ScheduledTaskDao
}
