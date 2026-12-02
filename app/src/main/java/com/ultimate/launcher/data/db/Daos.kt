package com.ultimate.launcher.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LayoutDao {
    @Query("SELECT * FROM pages ORDER BY position")
    fun observePages(): Flow<List<PageEntity>>

    @Query("SELECT * FROM pages ORDER BY position")
    suspend fun pages(): List<PageEntity>

    @Query("SELECT * FROM items")
    fun observeItems(): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items")
    suspend fun items(): List<ItemEntity>

    @Query("SELECT * FROM items WHERE id = :id")
    suspend fun item(id: Long): ItemEntity?

    @Query("SELECT * FROM items WHERE container = :container ORDER BY rank")
    suspend fun itemsIn(container: Long): List<ItemEntity>

    @Query("SELECT * FROM items WHERE container = :container AND pageId = :pageId")
    suspend fun itemsOnPage(container: Long, pageId: Long): List<ItemEntity>

    @Insert
    suspend fun insertPage(page: PageEntity): Long

    @Update
    suspend fun updatePages(pages: List<PageEntity>)

    @Delete
    suspend fun deletePage(page: PageEntity)

    @Insert
    suspend fun insertItem(item: ItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<ItemEntity>)

    @Update
    suspend fun updateItems(items: List<ItemEntity>)

    @Query("DELETE FROM items WHERE id IN (:ids)")
    suspend fun deleteItems(ids: List<Long>)

    @Query("DELETE FROM items WHERE packageName = :pkg AND userSerial = :user AND type IN (0, 4)")
    suspend fun deletePackageItems(pkg: String, user: Long)

    @Query("DELETE FROM items")
    suspend fun clearItems()

    @Query("DELETE FROM pages")
    suspend fun clearPages()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPages(pages: List<PageEntity>)

    @Transaction
    suspend fun replaceAll(pages: List<PageEntity>, items: List<ItemEntity>) {
        clearItems()
        clearPages()
        insertPages(pages)
        insertItems(items)
    }
}

@Dao
interface AppMetaDao {
    @Query("SELECT * FROM app_meta")
    fun observe(): Flow<List<AppMetaEntity>>

    @Query("SELECT * FROM app_meta")
    suspend fun all(): List<AppMetaEntity>

    @Query("SELECT * FROM app_meta WHERE `key` = :key")
    suspend fun get(key: String): AppMetaEntity?

    @Upsert
    suspend fun upsert(meta: AppMetaEntity)

    @Upsert
    suspend fun upsertAll(meta: List<AppMetaEntity>)

    @Query("DELETE FROM app_meta")
    suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY done, createdAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE kind = :kind ORDER BY done, createdAt DESC")
    fun observeKind(kind: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Upsert
    suspend fun upsert(note: NoteEntity): Long

    @Upsert
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Delete
    suspend fun delete(note: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY ts DESC LIMIT 20")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert
    suspend fun insert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE `query` = :query")
    suspend fun deleteQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clear()
}

@Dao
interface NotificationLogDao {
    @Query("SELECT * FROM notification_log ORDER BY postTime DESC LIMIT 500")
    fun observe(): Flow<List<NotificationLogEntity>>

    @Insert
    suspend fun insert(entry: NotificationLogEntity)

    @Query("DELETE FROM notification_log WHERE postTime < :before")
    suspend fun prune(before: Long)

    @Query("DELETE FROM notification_log")
    suspend fun clear()
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY id")
    fun observe(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY id")
    suspend fun all(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun get(id: Long): ProfileEntity?

    @Upsert
    suspend fun upsert(profile: ProfileEntity): Long

    @Upsert
    suspend fun upsertAll(profiles: List<ProfileEntity>)

    @Delete
    suspend fun delete(profile: ProfileEntity)

    @Query("DELETE FROM profiles")
    suspend fun clear()
}

@Dao
interface AutomationDao {
    @Query("SELECT * FROM automation_rules ORDER BY id")
    fun observe(): Flow<List<AutomationRuleEntity>>

    @Query("SELECT * FROM automation_rules ORDER BY id")
    suspend fun all(): List<AutomationRuleEntity>

    @Upsert
    suspend fun upsert(rule: AutomationRuleEntity): Long

    @Upsert
    suspend fun upsertAll(rules: List<AutomationRuleEntity>)

    @Delete
    suspend fun delete(rule: AutomationRuleEntity)

    @Query("DELETE FROM automation_rules")
    suspend fun clear()
}
