package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface LauncherDao {
    // Apps operations
    @Query("SELECT * FROM apps ORDER BY appLabel ASC")
    fun getAllAppsFlow(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps ORDER BY appLabel ASC")
    suspend fun getAllApps(): List<AppEntity>

    @Query("SELECT * FROM apps WHERE isHidden = 0 ORDER BY usageCount DESC, appLabel ASC")
    fun getVisibleAppsFlow(): Flow<List<AppEntity>>

    @Query("SELECT * FROM apps WHERE isHidden = 1")
    fun getHiddenAppsFlow(): Flow<List<AppEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<AppEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApp(app: AppEntity)

    @Update
    suspend fun updateApp(app: AppEntity)

    @Query("UPDATE apps SET usageCount = usageCount + 1, lastUsed = :timestamp WHERE packageName = :packageName")
    suspend fun incrementUsage(packageName: String, timestamp: Long)

    @Query("DELETE FROM apps")
    suspend fun clearApps()

    // Tags operations
    @Query("SELECT * FROM tags ORDER BY tagName ASC")
    fun getAllTagsFlow(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: TagEntity)

    @Query("DELETE FROM tags WHERE tagId = :tagId")
    suspend fun deleteTagById(tagId: Int)

    // Layout operations
    @Query("SELECT * FROM layouts ORDER BY screenIndex ASC, gridY ASC, gridX ASC")
    fun getLayoutItemsFlow(): Flow<List<LayoutEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLayoutItem(layout: LayoutEntity)

    @Update
    suspend fun updateLayoutItem(layout: LayoutEntity)

    @Query("DELETE FROM layouts WHERE appPackageName = :packageName")
    suspend fun deleteLayoutByPackage(packageName: String)

    @Query("DELETE FROM layouts")
    suspend fun clearLayouts()

    // Gestures operations
    @Query("SELECT * FROM gestures")
    fun getAllGesturesFlow(): Flow<List<GestureEntity>>

    @Query("SELECT * FROM gestures WHERE gestureType = :gestureType LIMIT 1")
    suspend fun getGestureByType(gestureType: String): GestureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGesture(gesture: GestureEntity)

    // Haptic Patterns operations
    @Query("SELECT * FROM haptic_patterns")
    fun getAllHapticPatternsFlow(): Flow<List<HapticPatternEntity>>

    @Query("SELECT * FROM haptic_patterns WHERE appPackageName = :packageName LIMIT 1")
    suspend fun getHapticPatternForApp(packageName: String): HapticPatternEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHapticPattern(hapticPattern: HapticPatternEntity)

    // Mood Rule operations
    @Query("SELECT * FROM mood_rules ORDER BY id DESC")
    fun getAllMoodRulesFlow(): Flow<List<MoodRuleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodRule(moodRule: MoodRuleEntity)
}
