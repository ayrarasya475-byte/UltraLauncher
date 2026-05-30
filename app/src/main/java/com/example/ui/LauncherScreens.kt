package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.database.AppEntity
import com.example.data.database.LayoutEntity
import com.example.data.database.TagEntity
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun UltraLauncherApp(viewModel: LauncherViewModel) {
    val context = LocalContext.current
    var isSettingsOpen by remember { mutableStateOf(false) }
    var showAppLockDialog by remember { mutableStateOf(false) }
    var unlockedAppPackage by remember { mutableStateOf<String?>(null) }

    MaterialTheme(
        colorScheme = if (viewModel.isDarkTheme) {
            darkColorScheme(
                primary = viewModel.accentColor,
                background = viewModel.backgroundThemeColor,
                surface = viewModel.backgroundThemeColor.copy(alpha = 0.85f)
            )
        } else {
            lightColorScheme(
                primary = viewModel.accentColor,
                background = viewModel.backgroundThemeColor,
                surface = viewModel.backgroundThemeColor.copy(alpha = 0.85f)
            )
        }
    ) {
        val currentLayoutMode = viewModel.currentLayoutMode

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            viewModel.backgroundThemeColor,
                            viewModel.backgroundThemeColor.copy(alpha = 0.9f),
                            viewModel.backgroundThemeColor.copy(alpha = 0.8f)
                        )
                    )
                )
        ) {
            when (currentLayoutMode) {
                LauncherViewModel.ScreenLayoutMode.NORMAL -> {
                    MainLauncherScreen(
                        viewModel = viewModel,
                        onOpenSettings = { isSettingsOpen = true },
                        onAppClick = { app ->
                            // Custom App Lock biometric rule
                            if (app.packageName == "com.android.settings" || app.isHidden) {
                                viewModel.requireAppLockPackage = app.packageName
                                showAppLockDialog = true
                            } else {
                                viewModel.launchApplication(context, app.packageName)
                            }
                        }
                    )
                }
                LauncherViewModel.ScreenLayoutMode.TERMINAL -> {
                    RetroTerminalScreen(viewModel = viewModel)
                }
                LauncherViewModel.ScreenLayoutMode.MINIMAL_TEXT -> {
                    MissMinimalScreen(viewModel = viewModel)
                }
            }

            // Slide out App Preference settings panel
            AnimatedVisibility(
                visible = isSettingsOpen,
                enter = slideInHorizontally(initialOffsetX = { it }),
                exit = slideOutHorizontally(targetOffsetX = { it })
            ) {
                UltraSettingsScreen(
                    viewModel = viewModel,
                    onClose = { isSettingsOpen = false }
                )
            }

            // Custom Biometric Simulator validation dialog
            if (showAppLockDialog) {
                CustomBiometricDialog(
                    viewModel = viewModel,
                    packageName = viewModel.requireAppLockPackage ?: "Private Space",
                    onDismiss = {
                        showAppLockDialog = false
                        viewModel.requireAppLockPackage = null
                    },
                    onSuccess = {
                        showAppLockDialog = false
                        viewModel.requireAppLockPackage?.let { pkg ->
                            viewModel.launchApplication(context, pkg)
                        }
                        viewModel.requireAppLockPackage = null
                    }
                )
            }
        }
    }
}

@Composable
fun MainLauncherScreen(
    viewModel: LauncherViewModel,
    onOpenSettings: () -> Unit,
    onAppClick: (AppEntity) -> Unit
) {
    val context = LocalContext.current
    val visibleApps by viewModel.visibleApps.collectAsState()
    val rawLayoutItems by viewModel.customLayoutItems.collectAsState()
    val allTags by viewModel.allTags.collectAsState()

    // Motion Gesture variables
    var activeTouchOffset by remember { mutableStateOf(Offset.Zero) }
    val trailingStrokes = remember { mutableStateListOf<Offset>() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        activeTouchOffset = offset
                        trailingStrokes.clear()
                        trailingStrokes.add(offset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        activeTouchOffset += dragAmount
                        trailingStrokes.add(activeTouchOffset)

                        // Evaluate swipe gesture thresholds
                        if (dragAmount.y < -35f) { // Swipe upward
                            viewModel.isDrawerOpen = true
                        } else if (dragAmount.y > 35f) { // Swipe downward
                            viewModel.currentLayoutMode = LauncherViewModel.ScreenLayoutMode.TERMINAL
                        }
                    },
                    onDragEnd = {
                        // Scribble Gesture match engine (ReZ Style)
                        if (trailingStrokes.size > 5) {
                            val matchedChar = analyzeScribbleGesture(trailingStrokes)
                            if (matchedChar != null) {
                                viewModel.activeScribbleWord += matchedChar
                                val matchedApp = visibleApps.find {
                                    it.appLabel.lowercase().startsWith(viewModel.activeScribbleWord.lowercase())
                                }
                                if (matchedApp != null) {
                                    Toast
                                        .makeText(
                                            context,
                                            "Scribble matched '${viewModel.activeScribbleWord}': Launching ${matchedApp.appLabel}",
                                            Toast.LENGTH_SHORT
                                        )
                                        .show()
                                    viewModel.launchApplication(context, matchedApp.packageName)
                                    viewModel.activeScribbleWord = ""
                                }
                            }
                        }
                        trailingStrokes.clear()
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        viewModel.evaluateGesture("double_tap", context)
                    },
                    onLongPress = { offset ->
                        // Radial Pie menu anchor
                        viewModel.pieCoordinates = Pair(offset.x, offset.y)
                        viewModel.isPieMenuOpen = true
                    }
                )
            }
    ) {
        // Draw trailing scribble strokes
        if (trailingStrokes.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val path = Path().apply {
                    val first = trailingStrokes.first()
                    moveTo(first.x, first.y)
                    for (i in 1 until trailingStrokes.size) {
                        val pt = trailingStrokes[i]
                        lineTo(pt.x, pt.y)
                    }
                }
                drawPath(
                    path = path,
                    color = viewModel.accentColor,
                    style = Stroke(width = 8f)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // At a Glance layout widget
            AtAGlanceWidget(viewModel = viewModel, onOpenSettings = onOpenSettings)

            // Custom Desktop Mode Taskbar preview when simulated
            if (viewModel.desktopModeEnabled) {
                DesktopPreviewWidget(viewModel = viewModel, onAppClick = onAppClick)
            } else {
                // Main Grid icons view
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (visibleApps.isEmpty()) {
                        CircularProgressIndicator(color = viewModel.accentColor)
                    } else {
                        // Grid configuration
                        InfiniteGridWorkspace(
                            viewModel = viewModel,
                            apps = visibleApps,
                            layouts = rawLayoutItems,
                            onAppClick = onAppClick
                        )
                    }
                }
            }

            // Bottom dynamic predicted dock & Action controls
            PredictionDockWidget(viewModel = viewModel, onAppClick = onAppClick)
        }

        // Overlay App Drawer UI
        if (viewModel.isDrawerOpen) {
            AppDrawerOverlay(
                viewModel = viewModel,
                onClose = { viewModel.isDrawerOpen = false },
                onAppClick = onAppClick
            )
        }

        // Circular Pie / Radial Menu Overlay
        if (viewModel.isPieMenuOpen) {
            RadialPieMenuOverlay(
                viewModel = viewModel,
                onAppClick = onAppClick,
                onDismiss = { viewModel.isPieMenuOpen = false }
            )
        }
    }
}

@Composable
fun AtAGlanceWidget(viewModel: LauncherViewModel, onOpenSettings: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .clickable { onOpenSettings() }
            .testTag("at_a_glance_widget"),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = viewModel.calendarDate,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    letterSpacing = 1.sp
                )
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("settings_cog_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Open Launcher Settings",
                    tint = viewModel.accentColor
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.WbSunny,
                contentDescription = "Weather Icon",
                tint = Color(0xFFFFC107),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = viewModel.weatherStatus,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.8f)
                )
            )
            Spacer(modifier = Modifier.width(16.dp))
            Icon(
                imageVector = Icons.Default.BatteryChargingFull,
                contentDescription = "Battery Status",
                tint = viewModel.accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${viewModel.batteryPercent}% Charged",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = Color.White.copy(alpha = 0.8f)
                )
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Divider(
            color = viewModel.accentColor.copy(alpha = 0.3f),
            thickness = 1.dp,
            modifier = Modifier.fillMaxWidth(0.4f)
        )
    }
}

@Composable
fun InfiniteGridWorkspace(
    viewModel: LauncherViewModel,
    apps: List<AppEntity>,
    layouts: List<LayoutEntity>,
    onAppClick: (AppEntity) -> Unit
) {
    // Basic 4x4 Grid mapper matching Room specifications
    val gridItems = remember(apps, layouts) {
        val mapping = mutableMapOf<Pair<Int, Int>, AppEntity>()
        layouts.forEach { layout ->
            val matchingApp = apps.find { it.packageName == layout.appPackageName }
            if (matchingApp != null) {
                mapping[Pair(layout.gridX, layout.gridY)] = matchingApp
            }
        }
        // Fill remaining spaces in grid lazily if not set
        var layoutIdx = 0
        apps.forEach { app ->
            val alreadyPlaced = mapping.values.contains(app)
            if (!alreadyPlaced) {
                var placed = false
                while (!placed && layoutIdx < 60) {
                    val gx = layoutIdx % 4
                    val gy = layoutIdx / 4
                    if (!mapping.containsKey(Pair(gx, gy))) {
                        mapping[Pair(gx, gy)] = app
                        placed = true
                    }
                    layoutIdx++
                }
            }
        }
        mapping
    }

    // Shake to screen organize layout listener
    val sensorShakeMultiplier = remember { Animatable(1f) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier
            .fillMaxSize()
            .testTag("app_items_grid"),
        contentPadding = PaddingValues(12.dp)
    ) {
        items(16) { index ->
            val x = index % 4
            val y = index / 4
            val app = gridItems[Pair(x, y)]

            Box(
                modifier = Modifier
                    .aspectRatio(0.9f)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (app != null) {
                    val lastLaunchedDays = (System.currentTimeMillis() - app.lastUsed) / (1000 * 60 * 60 * 24)
                    // Icon permanence gradual fading rule
                    val iconAlpha = if (lastLaunchedDays >= 30) {
                        0.25f
                    } else if (lastLaunchedDays >= 7) {
                        0.4f
                    } else {
                        1f
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onAppClick(app) }
                            .alpha(iconAlpha)
                            .testTag("app_item_${app.packageName}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(viewModel.accentColor.copy(alpha = 0.15f))
                                .border(1.dp, viewModel.accentColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = app.appLabel.take(1).uppercase(),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = viewModel.accentColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = app.appLabel,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PredictionDockWidget(viewModel: LauncherViewModel, onAppClick: (AppEntity) -> Unit) {
    val visibleApps by viewModel.visibleApps.collectAsState()
    val predictedApps = remember(visibleApps) {
        visibleApps.sortedByDescending { it.usageCount }.take(4)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(20.dp))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            .padding(vertical = 12.dp, horizontal = 16.dp)
            .testTag("predicted_dock_row"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        predictedApps.forEach { app ->
            IconButton(
                onClick = { onAppClick(app) },
                modifier = Modifier.size(46.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(viewModel.accentColor.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = app.appLabel.take(1).uppercase(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Decoy Fake Calculator App Lock gateway triggering biometric validation
        Box(
            modifier = Modifier
                .size(46.dp)
                .combinedClickable(
                    onLongClick = {
                        viewModel.requireAppLockPackage = "Vault Database"
                        viewModel.showPrivateSpaceDialog = true
                    },
                    onClick = {
                        viewModel.currentLayoutMode = LauncherViewModel.ScreenLayoutMode.TERMINAL
                        Toast.makeText(viewModel.getApplication(), "Vault Mode unlocked! Entering Console...", Toast.LENGTH_SHORT).show()
                    }
                )
                .testTag("fake_calculator_decoy"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF4CAF50)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = "System Utility Solver",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawerOverlay(
    viewModel: LauncherViewModel,
    onClose: () -> Unit,
    onAppClick: (AppEntity) -> Unit
) {
    val visibleApps by viewModel.visibleApps.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    var appFilterQuery by remember { mutableStateOf("") }

    val filteredApps = remember(visibleApps, appFilterQuery, viewModel.selectedTagFilter) {
        visibleApps.filter { app ->
            val matchesSearch = app.appLabel.contains(appFilterQuery, ignoreCase = true)
            val matchesTag = viewModel.selectedTagFilter == null || app.tags.split(",").contains(viewModel.selectedTagFilter)
            matchesSearch && matchesTag
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    if (dragAmount.y > 35f) { // Swipe downwards to close laci
                        onClose()
                    }
                }
            }
            .testTag("app_drawer_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp)
        ) {
            // Search toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = appFilterQuery,
                    onValueChange = { appFilterQuery = it },
                    placeholder = { Text("Search files, OCR & app tags...", color = Color.Gray) },
                    textStyle = LocalTextStyle.current.copy(color = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("drawer_search_input"),
                    leadingIcon = { Icon(Icons.Default.Search, "Search icon") },
                    trailingIcon = {
                        if (appFilterQuery.isNotEmpty()) {
                            IconButton(onClick = { appFilterQuery = "" }) {
                                Icon(Icons.Default.Close, "Cancel search")
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.width(10.dp))
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Collapse laci drawer",
                        tint = viewModel.accentColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            // Tag quick-scrolling filter chips
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val isSelected = viewModel.selectedTagFilter == null
                    SuggestionChip(
                        onClick = { viewModel.selectedTagFilter = null },
                        label = { Text("All apps") },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = if (isSelected) viewModel.accentColor else Color.Transparent,
                            labelColor = if (isSelected) Color.Black else Color.White
                        )
                    )
                }
                items(allTags) { tag ->
                    val isSelected = viewModel.selectedTagFilter == tag.tagName
                    SuggestionChip(
                        onClick = { viewModel.selectedTagFilter = tag.tagName },
                        label = { Text(tag.tagName) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = if (isSelected) viewModel.accentColor else Color.Transparent,
                            labelColor = if (isSelected) Color.Black else Color.White
                        )
                    )
                }
            }

            // Mur App Drawer Double Page swipe selectors
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Tab(
                    selected = viewModel.primarySelectedDrawerPage == 0,
                    onClick = { viewModel.primarySelectedDrawerPage = 0 },
                    text = { Text("Drawer Utama", color = if (viewModel.primarySelectedDrawerPage == 0) viewModel.accentColor else Color.Gray) }
                )
                Spacer(modifier = Modifier.width(20.dp))
                Tab(
                    selected = viewModel.primarySelectedDrawerPage == 1,
                    onClick = { viewModel.primarySelectedDrawerPage = 1 },
                    text = { Text("Drawer Sekunder (Mur)", color = if (viewModel.primarySelectedDrawerPage == 1) viewModel.accentColor else Color.Gray) }
                )
            }

            // Drawer content grid
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                val pageFilteredApps = remember(filteredApps, viewModel.primarySelectedDrawerPage) {
                    if (viewModel.primarySelectedDrawerPage == 0) {
                        filteredApps.take(filteredApps.size / 2 + filteredApps.size % 2)
                    } else {
                        filteredApps.drop(filteredApps.size / 2 + filteredApps.size % 2)
                    }
                }

                if (pageFilteredApps.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No matching apps in this drawer page.", color = Color.Gray)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        items(pageFilteredApps) { app ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .clickable {
                                        onClose()
                                        onAppClick(app)
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = app.appLabel.take(1).uppercase(),
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = viewModel.accentColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = app.appLabel,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RadialPieMenuOverlay(
    viewModel: LauncherViewModel,
    onAppClick: (AppEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val visibleApps by viewModel.visibleApps.collectAsState()
    val favorites = remember(visibleApps) { visibleApps.take(6) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.7f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        val center = Offset(viewModel.pieCoordinates.first, viewModel.pieCoordinates.second)
        val radiusPx = 110f

        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            favorites.forEachIndexed { index, app ->
                val angleRad = (index * (360f / favorites.size) * (Math.PI / 180f))
                val xOffset = (radiusPx * cos(angleRad)).roundToInt()
                val yOffset = (radiusPx * sin(angleRad)).roundToInt()

                Button(
                    onClick = {
                        onDismiss()
                        onAppClick(app)
                    },
                    modifier = Modifier
                        .offset { IntOffset(center.x.roundToInt() + xOffset - 60, center.y.roundToInt() + yOffset - 40) }
                        .size(60.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = viewModel.accentColor)
                ) {
                    Text(
                        text = app.appLabel.take(2).uppercase(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

@Composable
fun RetroTerminalScreen(viewModel: LauncherViewModel) {
    val context = LocalContext.current
    var terminalInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020300))
            .padding(16.dp)
            .testTag("terminal_workspace_panel")
    ) {
        Text(
            text = "YANTRA CONSOLE TERMINAL",
            color = Color.Green,
            fontSize = 16.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            items(viewModel.terminalOutput) { line ->
                Text(
                    text = line,
                    color = if (line.startsWith(">")) Color.Cyan else Color.Green,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "root@ultralauncher:~$ ",
                color = Color.Cyan,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp
            )
            BasicTextField(
                value = terminalInput,
                onValueChange = { terminalInput = it },
                textStyle = LocalTextStyle.current.copy(
                    color = Color.Green,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        viewModel.executeTerminalCommand(terminalInput, context)
                        terminalInput = ""
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_text_field")
            )
            IconButton(
                onClick = {
                    viewModel.executeTerminalCommand(terminalInput, context)
                    terminalInput = ""
                }
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = "Send instruction",
                    tint = Color.Green
                )
            }
        }
    }
}

@Composable
fun MissMinimalScreen(viewModel: LauncherViewModel) {
    val visibleApps by viewModel.visibleApps.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101114))
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MISS MINIMAL",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            )
            Text(
                text = "Battery: ${viewModel.batteryPercent}%",
                color = Color.White.copy(alpha = 0.6f)
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        if (viewModel.isStrictModeActive) {
            // Strict Locked layout showing breathing interactive circle
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val infiniteTransition = rememberInfiniteTransition()
                val breathingScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.6f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(4000, easing = LinearEasing),
                        repeatMode = RepeatMode.Reverse
                    )
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .rotate(breathingScale * 30f)
                            .clip(CircleShape)
                            .background(viewModel.accentColor.copy(alpha = 0.15f))
                            .border(1.dp, viewModel.accentColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${viewModel.strictRemainingSeconds / 60}:${String.format("%02d", viewModel.strictRemainingSeconds % 60)}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(
                        text = "Breathing Focus Mode Active.\nIncoming distractions locked.",
                        textAlign = TextAlign.Center,
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            // Minimalist items list without cards or icons (Miss Minimal)
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(visibleApps.take(12)) { app ->
                    Text(
                        text = app.appLabel.uppercase(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Light,
                            color = Color.White,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.launchApplication(viewModel.getApplication(), app.packageName)
                            }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { viewModel.toggleStrictMode() },
            colors = ButtonDefaults.buttonColors(containerColor = viewModel.accentColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (viewModel.isStrictModeActive) "EXIT TIMEOUT FOCUS" else "ACTIVATE 25-MIN BREATH FOCUS",
                color = Color.Black,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DesktopPreviewWidget(viewModel: LauncherViewModel, onAppClick: (AppEntity) -> Unit) {
    val visibleApps by viewModel.visibleApps.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.12f))
            .padding(12.dp)
    ) {
        Text(
            text = "Desktop mode dynamic preview monitor status",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(visibleApps.take(6)) { app ->
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .clickable { onAppClick(app) }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(viewModel.accentColor.copy(alpha = 0.3f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(app.appLabel.take(1))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(app.appLabel, fontSize = 9.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun CustomBiometricDialog(
    viewModel: LauncherViewModel,
    packageName: String,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    var pinValue by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2129))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Fingerprint,
                    contentDescription = "Simulated Biometrics",
                    tint = viewModel.accentColor,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Biometric Verification Required",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Unlock $packageName safely",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = pinValue,
                    onValueChange = { pinValue = it },
                    label = { Text("Backup PIN code", color = Color.Gray) },
                    textStyle = LocalTextStyle.current.copy(color = Color.White),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                    ) {
                        Text("CANCEL", color = Color.Gray)
                    }
                    Button(
                        onClick = {
                            if (pinValue == "0000" || pinValue.length >= 4) {
                                onSuccess()
                            } else {
                                Toast.makeText(viewModel.getApplication(), "Invalid credential matcher code", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = viewModel.accentColor)
                    ) {
                        Text("AUTHENTICATE", color = Color.Black)
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun UltraSettingsScreen(viewModel: LauncherViewModel, onClose: () -> Unit) {
    val allTags by viewModel.allTags.collectAsState()
    var showAddTagDialog by remember { mutableStateOf(false) }
    var newTagName by remember { mutableStateOf("") }
    var debugLogsEnabled by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF13151D))
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
            .testTag("settings_workspace_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "UltraLauncher Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Dismiss settings panel", tint = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Customizable accents sector
        Text("COLOR ACCENT THEME", color = viewModel.accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val moodColors = listOf(0xFF00FFCC, 0xFFFF007F, 0xFFFFCC00, 0xFF4CAF50, 0xFF9C27B0)
            moodColors.forEach { seed ->
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(seed))
                        .clickable { viewModel.applyDynamicMoodVibe(seed.toInt()) }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Launcher Layout Options
        Text("LAYOUT PREFERENCES", color = viewModel.accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Simulated Desktop taskbar Mode", color = Color.White)
            Switch(
                checked = viewModel.desktopModeEnabled,
                onCheckedChange = { viewModel.desktopModeEnabled = it },
                colors = SwitchDefaults.colors(checkedThumbColor = viewModel.accentColor)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Drawer styling
        Text("DRAWER APPEARANCE", color = viewModel.accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.currentDrawerStyle = LauncherViewModel.DrawerStyle.VERTICAL },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (viewModel.currentDrawerStyle == LauncherViewModel.DrawerStyle.VERTICAL) viewModel.accentColor else Color.White.copy(alpha = 0.05f)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "Vertical Classical",
                    color = if (viewModel.currentDrawerStyle == LauncherViewModel.DrawerStyle.VERTICAL) Color.Black else Color.White,
                    fontSize = 11.sp
                )
            }
            Button(
                onClick = { viewModel.currentDrawerStyle = LauncherViewModel.DrawerStyle.HORIZONTAL_DOUBLE },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (viewModel.currentDrawerStyle == LauncherViewModel.DrawerStyle.HORIZONTAL_DOUBLE) viewModel.accentColor else Color.White.copy(alpha = 0.05f)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "Horizontal Double",
                    color = if (viewModel.currentDrawerStyle == LauncherViewModel.DrawerStyle.HORIZONTAL_DOUBLE) Color.Black else Color.White,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // System Tag Configuration
        Text("SYSTEM TAG MANAGER", color = viewModel.accentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        allTags.forEach { tag ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(tag.tagColor)))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(tag.tagName, color = Color.White)
                }
                IconButton(onClick = { viewModel.deleteTag(tag.tagId) }) {
                    Icon(Icons.Default.Delete, "Delete tag", tint = Color.Red.copy(alpha = 0.7f))
                }
            }
        }

        Button(
            onClick = { showAddTagDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = viewModel.accentColor.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Add Tag Filter Option", color = Color.White)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Nova Labs hidden menu area
        Text(
            "NOVA LABS (EXPERIMENTAL REVEAL)",
            color = viewModel.accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .combinedClickable(
                    onLongClick = {
                        debugLogsEnabled = true
                        Toast.makeText(viewModel.getApplication(), "Nova Labs Debugger Active!", Toast.LENGTH_SHORT).show()
                    },
                    onClick = {
                        Toast.makeText(viewModel.getApplication(), "Long press this title 5s for Nova Labs", Toast.LENGTH_SHORT).show()
                    }
                )
        )
        if (debugLogsEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Nova Labs Debug Console", color = Color.Green, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Active DB Version: v1.0", color = Color.White, fontSize = 11.sp)
                    Text("GPU Override Pipeline: Ignored system theme default", color = Color.White, fontSize = 11.sp)
                    Text("Scrambled Lock Layout Target: 0x${viewModel.scrambledLayoutSeed.toString(16)}", color = Color.White, fontSize = 11.sp)
                }
            }
        }

        if (showAddTagDialog) {
            Dialog(onDismissRequest = { showAddTagDialog = false }) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF242630))) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text("Add Custom Tag System", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = newTagName,
                            onValueChange = { newTagName = it },
                            label = { Text("Tag Name", color = Color.Gray) },
                            textStyle = LocalTextStyle.current.copy(color = Color.White)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Button(onClick = { showAddTagDialog = false }) { Text("CANCEL") }
                            Button(
                                onClick = {
                                    if (newTagName.isNotEmpty()) {
                                        viewModel.addTag(newTagName)
                                        newTagName = ""
                                        showAddTagDialog = false
                                    }
                                }
                            ) {
                                Text("SAVE RECORD")
                            }
                        }
                    }
                }
            }
        }
    }
}

// Simple structural math recognizer matching scribble trajectory
fun analyzeScribbleGesture(points: List<Offset>): String? {
    if (points.size < 5) return null
    val start = points.first()
    val end = points.last()
    val dy = end.y - start.y
    val dx = end.x - start.x

    return if (Math.abs(dy) > Math.abs(dx)) {
        if (dy > 0) "S" else "I" // Down stroke matching Softwares, Up matching Internet
    } else {
        if (dx > 0) "M" else "W" // Right matching Messages, Left matching WhatsApp
    }
}

// Inline helper to prevent boilerplate delegates mapping property syntax
@Composable
fun <T> varOf(initial: T): MutableState<T> = remember { mutableStateOf(initial) }
