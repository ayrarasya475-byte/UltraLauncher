package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "apps")
data class AppEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val iconBlob: ByteArray? = null,
    val lastUsed: Long = 0L,
    val usageCount: Int = 0,
    val isHidden: Boolean = false,
    val tags: String = "" // Comma-separated list of tags
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as AppEntity
        return packageName == other.packageName
    }

    override fun hashCode(): Int {
        return packageName.hashCode()
    }
}

@Entity(tableName = "tags")
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val tagId: Int = 0,
    val tagName: String,
    val tagColor: Int
)

@Entity(tableName = "layouts")
data class LayoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val screenIndex: Int = 0,
    val gridX: Int,
    val gridY: Int,
    val appPackageName: String,
    val widgetId: Int = 0,
    val customWidth: Int = 1,
    val customHeight: Int = 1,
    val rotationAngle: Float = 0f
)

@Entity(tableName = "gestures")
data class GestureEntity(
    @PrimaryKey val gestureType: String, // e.g., "swipe_up", "swipe_down", "double_tap", "shake", "two_finger_swipe"
    val actionType: String,              // e.g., "open_app", "run_command", "system_action"
    val actionValue: String              // e.g., packageName, terminal command, or system shortcut
)

@Entity(tableName = "haptic_patterns")
data class HapticPatternEntity(
    @PrimaryKey val appPackageName: String,
    val pattern: String                  // Comma-separated long values like "100,200,100"
)

@Entity(tableName = "mood_rules")
data class MoodRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val trigger: String,                 // e.g., "dominant_color_from_wallpaper", "album_art_color"
    val colorScheme: Int                 // Encoded colors or standard Material Theme indicator
)
