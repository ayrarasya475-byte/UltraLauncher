package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Base64
import android.util.Log
import com.example.data.database.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class LauncherRepository(
    private val context: Context,
    private val dao: LauncherDao
) {
    val allAppsFlow: Flow<List<AppEntity>> = dao.getAllAppsFlow()
    val visibleAppsFlow: Flow<List<AppEntity>> = dao.getVisibleAppsFlow()
    val hiddenAppsFlow: Flow<List<AppEntity>> = dao.getHiddenAppsFlow()
    val allTagsFlow: Flow<List<TagEntity>> = dao.getAllTagsFlow()
    val layoutItemsFlow: Flow<List<LayoutEntity>> = dao.getLayoutItemsFlow()
    val gesturesFlow: Flow<List<GestureEntity>> = dao.getAllGesturesFlow()
    val hapticPatternsFlow: Flow<List<HapticPatternEntity>> = dao.getAllHapticPatternsFlow()
    val moodRulesFlow: Flow<List<MoodRuleEntity>> = dao.getAllMoodRulesFlow()

    // Cache to hold loaded drawables to avoid lag
    private val iconCache = mutableMapOf<String, Drawable>()

    suspend fun syncInstalledApps() = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        
        val existingAppsMap = dao.getAllApps().associateBy { it.packageName }
        val newAppEntities = mutableListOf<AppEntity>()
        val selfPackageName = context.packageName

        for (ri in resolveInfos) {
            val pkg = ri.activityInfo.packageName
            if (pkg == selfPackageName) continue // Do not show our own launcher in the app list

            val label = ri.loadLabel(pm).toString()
            val existing = existingAppsMap[pkg]
            
            if (existing != null) {
                // Keep history but update label if changed
                newAppEntities.add(existing.copy(appLabel = label))
            } else {
                newAppEntities.add(
                    AppEntity(
                        packageName = pkg,
                        appLabel = label,
                        lastUsed = System.currentTimeMillis() // Start fresh
                    )
                )
            }
        }
        
        // Save back newly resolved or updated packages
        dao.insertApps(newAppEntities)
    }

    suspend fun getAppIcon(packageName: String): Drawable {
        return withContext(Dispatchers.Default) {
            iconCache[packageName]?.let { return@withContext it }
            
            try {
                val pm = context.packageManager
                val icon = pm.getApplicationIcon(packageName)
                iconCache[packageName] = icon
                icon
            } catch (e: Exception) {
                // Fallback is default system app icon
                val defaultIcon = context.packageManager.defaultActivityIcon
                defaultIcon
            }
        }
    }

    suspend fun recordAppLaunch(packageName: String) {
        withContext(Dispatchers.IO) {
            dao.incrementUsage(packageName, System.currentTimeMillis())
        }
    }

    suspend fun updateApp(app: AppEntity) {
        withContext(Dispatchers.IO) {
            dao.updateApp(app)
        }
    }

    // Tags
    suspend fun insertTag(tag: TagEntity) = withContext(Dispatchers.IO) {
        dao.insertTag(tag)
    }

    suspend fun deleteTag(tagId: Int) = withContext(Dispatchers.IO) {
        dao.deleteTagById(tagId)
    }

    // Screen Layouts
    suspend fun insertLayoutItem(layout: LayoutEntity) = withContext(Dispatchers.IO) {
        dao.insertLayoutItem(layout)
    }

    suspend fun updateLayoutItem(layout: LayoutEntity) = withContext(Dispatchers.IO) {
        dao.updateLayoutItem(layout)
    }

    suspend fun removeLayoutItem(packageName: String) = withContext(Dispatchers.IO) {
        dao.deleteLayoutByPackage(packageName)
    }

    suspend fun clearLayouts() = withContext(Dispatchers.IO) {
        dao.clearLayouts()
    }

    // Gestures
    suspend fun registerGesture(gestureType: String, actionType: String, actionValue: String) {
        withContext(Dispatchers.IO) {
            dao.insertGesture(
                GestureEntity(
                    gestureType = gestureType,
                    actionType = actionType,
                    actionValue = actionValue
                )
            )
        }
    }

    suspend fun getGestureAction(gestureType: String): GestureEntity? {
        return withContext(Dispatchers.IO) {
            dao.getGestureByType(gestureType)
        }
    }

    // Haptic Vibe patterns
    suspend fun saveHapticPattern(packageName: String, patternCsv: String) {
        withContext(Dispatchers.IO) {
            dao.insertHapticPattern(HapticPatternEntity(packageName, patternCsv))
        }
    }

    suspend fun getHapticPattern(packageName: String): LongArray? {
        return withContext(Dispatchers.IO) {
            val entity = dao.getHapticPatternForApp(packageName)
            if (entity != null && entity.pattern.isNotEmpty()) {
                try {
                    entity.pattern.split(",").map { it.trim().toLong() }.toLongArray()
                } catch (e: Exception) {
                    null
                }
            } else {
                null
            }
        }
    }

    // Mood Rule Colors
    suspend fun insertMoodRule(moodRule: MoodRuleEntity) {
        withContext(Dispatchers.IO) {
            dao.insertMoodRule(moodRule)
        }
    }

    // Helpers to scale and convert Drawable to ByteArray for layout custom iconography
    fun drawableToByteArray(drawable: Drawable): ByteArray {
        val bitmap = when (drawable) {
            is BitmapDrawable -> drawable.bitmap
            else -> {
                val b = Bitmap.createBitmap(
                    drawable.intrinsicWidth.coerceAtLeast(120),
                    drawable.intrinsicHeight.coerceAtLeast(120),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = Canvas(b)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                b
            }
        }
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 85, stream)
        return stream.toByteArray()
    }
}
