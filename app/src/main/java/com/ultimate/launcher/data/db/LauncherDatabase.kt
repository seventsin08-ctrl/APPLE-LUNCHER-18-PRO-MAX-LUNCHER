package com.ultimate.launcher.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PageEntity::class, ItemEntity::class, AppMetaEntity::class, NoteEntity::class,
        SearchHistoryEntity::class, NotificationLogEntity::class, ProfileEntity::class,
        AutomationRuleEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun layoutDao(): LayoutDao
    abstract fun appMetaDao(): AppMetaDao
    abstract fun noteDao(): NoteDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun profileDao(): ProfileDao
    abstract fun automationDao(): AutomationDao

    companion object {
        fun create(context: Context): LauncherDatabase =
            Room.databaseBuilder(context, LauncherDatabase::class.java, "launcher.db").build()
    }
}
