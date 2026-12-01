package dev.ultimateapple.launcher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import androidx.core.graphics.createBitmap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherPreferences by preferencesDataStore(name = "launcher_preferences")

@Entity(tableName = "app_placements")
data class AppPlacement(
    @PrimaryKey val componentId: String,
    val ordinal: Int,
    val inDock: Boolean,
)

@Dao
interface PlacementDao {
    @Query("SELECT * FROM app_placements ORDER BY inDock DESC, ordinal ASC")
    fun observeAll(): Flow<List<AppPlacement>>

    @Query("SELECT * FROM app_placements")
    suspend fun getAll(): List<AppPlacement>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(items: List<AppPlacement>)

    @Update
    suspend fun updateAll(items: List<AppPlacement>)
}

@Database(entities = [AppPlacement::class], version = 1, exportSchema = false)
abstract class LauncherDatabase : RoomDatabase() {
    abstract fun placementDao(): PlacementDao

    companion object {
        @Volatile private var instance: LauncherDatabase? = null

        fun get(context: Context): LauncherDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                LauncherDatabase::class.java,
                "launcher.db",
            ).build().also { instance = it }
        }
    }
}

data class LauncherPreferences(val columns: Int = 4, val showLabels: Boolean = true)

class LauncherRepository(context: Context) {
    private val dao = LauncherDatabase.get(context).placementDao()
    private val preferencesStore = context.applicationContext.launcherPreferences

    val placements: Flow<List<AppPlacement>> = dao.observeAll()
    val preferences: Flow<LauncherPreferences> = preferencesStore.data.map { values ->
        LauncherPreferences(
            columns = values[intPreferencesKey("grid_columns")] ?: 4,
            showLabels = values[booleanPreferencesKey("show_labels")] ?: true,
        )
    }

    suspend fun syncInstalledApps(apps: List<LauncherApp>) {
        val existing = dao.getAll()
        val known = existing.mapTo(mutableSetOf()) { it.componentId }
        if (existing.isEmpty()) {
            val sorted = apps.sortedBy { it.label.lowercase() }
            dao.insertIfMissing(sorted.mapIndexed { index, app ->
                AppPlacement(app.id, if (index < 4) index else index - 4, index < 4)
            })
        } else {
            val nextHome = (existing.filterNot { it.inDock }.maxOfOrNull { it.ordinal } ?: -1) + 1
            dao.insertIfMissing(apps.filterNot { it.id in known }.mapIndexed { index, app ->
                AppPlacement(app.id, nextHome + index, false)
            })
        }
    }

    suspend fun moveToHome(componentId: String, targetIndex: Int) {
        val all = dao.getAll()
        val moving = all.firstOrNull { it.componentId == componentId } ?: return
        val home = all.filterNot { it.inDock }.sortedBy { it.ordinal }.toMutableList()
        home.removeAll { it.componentId == componentId }
        home.add(targetIndex.coerceIn(0, home.size), moving.copy(inDock = false))
        val dock = all.filter { it.inDock }.sortedBy { it.ordinal }
        dao.updateAll(home.mapIndexed { i, item -> item.copy(ordinal = i) } + dock)
    }

    suspend fun toggleDock(componentId: String) {
        val all = dao.getAll()
        val moving = all.firstOrNull { it.componentId == componentId } ?: return
        val dock = all.filter { it.inDock }.sortedBy { it.ordinal }.toMutableList()
        val home = all.filterNot { it.inDock }.sortedBy { it.ordinal }.toMutableList()
        if (moving.inDock) {
            dock.removeAll { it.componentId == componentId }
            home.add(moving.copy(inDock = false))
        } else {
            if (dock.size >= 8) return
            home.removeAll { it.componentId == componentId }
            dock.add(moving.copy(inDock = true))
        }
        dao.updateAll(
            home.mapIndexed { i, item -> item.copy(ordinal = i, inDock = false) } +
                dock.mapIndexed { i, item -> item.copy(ordinal = i, inDock = true) },
        )
    }

    suspend fun setGridColumns(columns: Int) {
        preferencesStore.edit { it[intPreferencesKey("grid_columns")] = columns.coerceIn(3, 6) }
    }

    suspend fun setShowLabels(show: Boolean) {
        preferencesStore.edit { it[booleanPreferencesKey("show_labels")] = show }
    }
}

data class LauncherApp(
    val id: String,
    val label: String,
    val icon: Drawable,
    val component: ComponentName,
    val user: UserHandle,
)

class InstalledAppSource(context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(LauncherApps::class.java)

    fun load(): List<LauncherApp> = launcherApps.getActivityList(null, Process.myUserHandle())
        .map { activity ->
            LauncherApp(
                id = activity.componentName.flattenToString(),
                label = activity.label?.toString()?.ifBlank { activity.name }
                    ?: activity.name.substringAfterLast('.'),
                icon = activity.getIcon(0),
                component = activity.componentName,
                user = activity.user,
            )
        }
        .distinctBy { it.id }
        .sortedBy { it.label.lowercase() }

    fun launch(app: LauncherApp) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }
}

fun Drawable.toLauncherBitmap(size: Int = 144): Bitmap {
    if (this is BitmapDrawable && bitmap.width == size && bitmap.height == size) return bitmap
    val output = createBitmap(size, size)
    val canvas = Canvas(output)
    val oldBounds = bounds
    setBounds(0, 0, size, size)
    draw(canvas)
    bounds = oldBounds
    return output
}
