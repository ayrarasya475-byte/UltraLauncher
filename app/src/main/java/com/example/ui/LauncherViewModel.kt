package com.example.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.CountDownTimer
import android.os.Vibrator
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.*
import com.example.data.repository.LauncherRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.*

class LauncherViewModel(
    application: Application,
    val repository: LauncherRepository
) : AndroidViewModel(application) {

    // Theme & Styling
    var accentColor by mutableStateOf(Color(0xFF00FFCC)) // Cyber neon cyan default
    var backgroundThemeColor by mutableStateOf(Color(0xFF0D0E15)) // Dark Cosmic default
    var isDarkTheme by mutableStateOf(true)
    var desktopModeEnabled by mutableStateOf(false)

    // Layout Screen options
    enum class ScreenLayoutMode { NORMAL, TERMINAL, MINIMAL_TEXT }
    var currentLayoutMode by mutableStateOf(ScreenLayoutMode.NORMAL)

    enum class DrawerStyle { VERTICAL, HORIZONTAL_DOUBLE, REVERSE }
    var currentDrawerStyle by mutableStateOf(DrawerStyle.VERTICAL)

    // Navigation and Panels
    var isDrawerOpen by mutableStateOf(false)
    var selectedTagFilter by mutableStateOf<String?>(null)
    var primarySelectedDrawerPage by mutableStateOf(0) // 0 for Page 1, 1 for Secondary Page (Mur Launcher)

    // Gestures and Pie Menu
    var isPieMenuOpen by mutableStateOf(false)
    var pieCoordinates by mutableStateOf(Pair(0f, 0f))
    var activeScribbleWord by mutableStateOf("")

    // Privacy & Security States
    var isPrivateSpaceLocked by mutableStateOf(true)
    var showPrivateSpaceDialog by mutableStateOf(false)
    var isPanicModeActive by mutableStateOf(false)
    var scrambledLayoutSeed by mutableStateOf(1L)
    var requireAppLockPackage by mutableStateOf<String?>(null)

    // At a Glance & Clock Widgets
    var weatherStatus by mutableStateOf("Warm & Clear • 28°C")
    var batteryPercent by mutableStateOf(85)
    var calendarDate by mutableStateOf("Saturday, May 30")

    // Terminal Commands State
    var terminalOutput by mutableStateOf(listOf("UltraLauncher Terminal v1.4", "Type 'help' or 'launch' or 'exit'", ""))
    var terminalInput by mutableStateOf("")

    // Minimal Text Mode (Miss Minimal) Timer
    var isStrictModeActive by mutableStateOf(false)
    var strictRemainingSeconds by mutableStateOf(1500) // 25 Min focus
    private var strictTimer: CountDownTimer? = null

    // Room Flows compiled reactively
    val allApps = repository.allAppsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val visibleApps = repository.visibleAppsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val hiddenApps = repository.hiddenAppsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allTags = repository.allTagsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val customLayoutItems = repository.layoutItemsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val gestureMappings = repository.gesturesFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val hapticPatterns = repository.hapticPatternsFlow.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // OCR / Search bar source
    var globalSearchQuery by mutableStateOf("")

    init {
        // Sync application list on startup
        refreshApps()
        loadDefaultGestures()
    }

    fun refreshApps() {
        viewModelScope.launch {
            try {
                repository.syncInstalledApps()
                setupInitialGridIfEmpty()
            } catch (e: Exception) {
                Log.e("LauncherVM", "Error syncing items", e)
            }
        }
    }

    private suspend fun setupInitialGridIfEmpty() {
        val currentLayouts = customLayoutItems.value
        val currentVisible = visibleApps.value
        if (currentLayouts.isEmpty() && currentVisible.isNotEmpty()) {
            // Allocate initial grid mapping for the first few visible apps
            currentVisible.take(15).forEachIndexed { index, appEntity ->
                val gridX = index % 4
                val gridY = index / 4
                repository.insertLayoutItem(
                    LayoutEntity(
                        screenIndex = 0,
                        gridX = gridX,
                        gridY = gridY,
                        appPackageName = appEntity.packageName,
                        customWidth = 1,
                        customHeight = 1
                    )
                )
            }
        }
        
        // Ensure default tags exist in DB
        if (allTags.value.isEmpty()) {
            repository.insertTag(TagEntity(tagName = "Social", tagColor = Color.Magenta.hashCode()))
            repository.insertTag(TagEntity(tagName = "Work", tagColor = Color.Blue.hashCode()))
            repository.insertTag(TagEntity(tagName = "Games", tagColor = Color.Red.hashCode()))
            repository.insertTag(TagEntity(tagName = "Utility", tagColor = Color.Green.hashCode()))
        }
    }

    private fun loadDefaultGestures() {
        viewModelScope.launch {
            if (gestureMappings.value.isEmpty()) {
                repository.registerGesture("swipe_up", "system_action", "drawer")
                repository.registerGesture("swipe_down", "system_action", "terminal")
                repository.registerGesture("double_tap", "system_action", "lock_screen")
                repository.registerGesture("shake", "system_action", "shake_organize")
            }
        }
    }

    // Triggered on Gesturing events
    fun evaluateGesture(gestureType: String, context: Context) {
        viewModelScope.launch {
            val mapping = repository.getGestureAction(gestureType) ?: return@launch
            triggerHapticFeedback(context, "gesture")
            when (mapping.actionType) {
                "system_action" -> {
                    when (mapping.actionValue) {
                        "drawer" -> isDrawerOpen = true
                        "terminal" -> currentLayoutMode = ScreenLayoutMode.TERMINAL
                        "shake_organize" -> triggerShakeToOrganizeGrid()
                        "lock_screen" -> Toast.makeText(context, "Double tap to Lock Screen Triggered", Toast.LENGTH_SHORT).show()
                    }
                }
                "open_app" -> {
                    launchApplication(context, mapping.actionValue)
                }
                "run_command" -> {
                    currentLayoutMode = ScreenLayoutMode.TERMINAL
                    executeTerminalCommand(mapping.actionValue, context)
                }
            }
        }
    }

    fun launchApplication(context: Context, packageName: String) {
        viewModelScope.launch {
            // Update usage metrics for fade features and contextual dock
            repository.recordAppLaunch(packageName)
            // Trigger specific vibration pattern
            triggerAppCustomHaptic(context, packageName)

            try {
                val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
                if (launchIntent != null) {
                    context.startActivity(launchIntent)
                } else {
                    Toast.makeText(context, "Cannot open $packageName", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error opening app", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Shake to Organize
    fun triggerShakeToOrganizeGrid() {
        viewModelScope.launch {
            val currentVisible = visibleApps.value
            repository.clearLayouts()
            currentVisible.take(16).forEachIndexed { index, app ->
                val x = index % 4
                val y = index / 4
                repository.insertLayoutItem(
                    LayoutEntity(
                        screenIndex = 0,
                        gridX = x,
                        gridY = y,
                        appPackageName = app.packageName
                    )
                )
            }
            scrambledLayoutSeed = System.currentTimeMillis() // invalidate scramble
        }
    }

    // App Custom Vibrators
    private suspend fun triggerAppCustomHaptic(context: Context, packageName: String) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        val customPattern = repository.getHapticPattern(packageName)
        if (customPattern != null) {
            vibrator.vibrate(customPattern, -1)
        } else {
            // Default double heartbeat vibration
            val defaultPattern = longArrayOf(0, 50, 100, 50)
            vibrator.vibrate(defaultPattern, -1)
        }
    }

    private fun triggerHapticFeedback(context: Context, action: String) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        when (action) {
            "gesture" -> vibrator.vibrate(longArrayOf(0, 30), -1)
            "error" -> vibrator.vibrate(longArrayOf(0, 100, 100, 100), -1)
            "click" -> vibrator.vibrate(20)
        }
    }

    // Terminal command executor
    fun executeTerminalCommand(input: String, context: Context) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return

        val outputList = terminalOutput.toMutableList()
        outputList.add("> $input")

        val parts = trimmed.lowercase().split(" ")
        val command = parts[0]

        when (command) {
            "help" -> {
                outputList.add("Commands available:")
                outputList.add("  launch [app_label_or_pkg]  - Run an app")
                outputList.add("  list                      - Show visible apps")
                outputList.add("  theme [dark/light/neon]   - Shift aesthetic accents")
                outputList.add("  clear                     - Reset terminal window")
                outputList.add("  exit                      - Close terminal interface")
            }
            "clear" -> {
                outputList.clear()
                outputList.add("Terminal Screen Refreshed.")
            }
            "exit" -> {
                currentLayoutMode = ScreenLayoutMode.NORMAL
            }
            "list" -> {
                outputList.add("Installed visible programs:")
                visibleApps.value.take(20).forEach {
                    outputList.add("  • ${it.appLabel} (${it.packageName})")
                }
            }
            "launch" -> {
                if (parts.size < 2) {
                    outputList.add("Error: Please provide specific app name. E.g.: 'launch settings'")
                } else {
                    val key = parts.subList(1, parts.size).joinToString(" ")
                    val targetApp = visibleApps.value.find {
                        it.appLabel.lowercase().contains(key) || it.packageName.lowercase().contains(key)
                    }
                    if (targetApp != null) {
                        outputList.add("Launching: ${targetApp.appLabel}...")
                        launchApplication(context, targetApp.packageName)
                        currentLayoutMode = ScreenLayoutMode.NORMAL
                    } else {
                        outputList.add("Application NOT found matches string key.")
                    }
                }
            }
            "theme" -> {
                if (parts.size < 2) {
                    outputList.add("Usage: theme [dark/light/neon]")
                } else {
                    when (parts[1]) {
                        "dark" -> {
                            accentColor = Color(0xFF90A4AE)
                            backgroundThemeColor = Color(0xFF1C1D21)
                            outputList.add("Applied Cosmic Slate Theme Accents.")
                        }
                        "light" -> {
                            accentColor = Color(0xFF6200EE)
                            backgroundThemeColor = Color(0xFFF5F5F7)
                            isDarkTheme = false
                            outputList.add("Applied Warm Organic Light Accents.")
                        }
                        "neon" -> {
                            accentColor = Color(0xFF00FFCC)
                            backgroundThemeColor = Color(0xFF0D0E15)
                            isDarkTheme = true
                            outputList.add("Applied High Contrast Neon Accents.")
                        }
                    }
                }
            }
            else -> {
                outputList.add("Unknown command: '$command'. Type 'help' for support.")
            }
        }
        terminalOutput = outputList
        terminalInput = ""
    }

    // Miss Minimal countdown / focus
    fun toggleStrictMode() {
        if (isStrictModeActive) {
            // Strictly locking cannot be easily stopped unless timeout occurs
            isStrictModeActive = false
            strictTimer?.cancel()
        } else {
            isStrictModeActive = true
            currentLayoutMode = ScreenLayoutMode.MINIMAL_TEXT
            strictRemainingSeconds = 1500 // 25 Mins
            strictTimer = object : CountDownTimer(1500 * 1000L, 1000) {
                override fun onTick(millisLeft: Long) {
                    strictRemainingSeconds = (millisLeft / 1000).toInt()
                }

                override fun onFinish() {
                    isStrictModeActive = false
                }
            }.start()
        }
    }

    // Mood Shifting dynamically
    fun applyDynamicMoodVibe(colorSeed: Int) {
        accentColor = Color(colorSeed)
        backgroundThemeColor = Color(
            red = (Color(colorSeed).red * 0.15f),
            green = (Color(colorSeed).green * 0.15f),
            blue = (Color(colorSeed).blue * 0.15f)
        )
    }

    // Toggle app state like Hide App or Custom tag
    fun toggleHideApp(packageName: String) {
        viewModelScope.launch {
            val app = allApps.value.find { it.packageName == packageName } ?: return@launch
            repository.updateApp(app.copy(isHidden = !app.isHidden))
        }
    }

    fun tagApp(packageName: String, tag: String) {
        viewModelScope.launch {
            val app = allApps.value.find { it.packageName == packageName } ?: return@launch
            val tagsList = app.tags.split(",").filter { it.isNotEmpty() }.toMutableSet()
            if (tagsList.contains(tag)) {
                tagsList.remove(tag)
            } else {
                tagsList.add(tag)
            }
            repository.updateApp(app.copy(tags = tagsList.joinToString(",")))
        }
    }

    fun deleteTag(tagId: Int) {
        viewModelScope.launch {
            repository.deleteTag(tagId)
        }
    }

    fun addTag(tagName: String) {
        viewModelScope.launch {
            repository.insertTag(
                TagEntity(
                    tagName = tagName,
                    tagColor = accentColor.hashCode()
                )
            )
        }
    }

    fun uninstallAppDirectly(packageName: String, context: Context) {
        try {
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE).apply {
                data = android.net.Uri.parse("package:$packageName")
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            }
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Uninstall cannot be opened, try manual", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCleared() {
        super.onCleared()
        strictTimer?.cancel()
    }
}

class ViewModelFactory(
    private val application: Application,
    private val repository: LauncherRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LauncherViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LauncherViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
