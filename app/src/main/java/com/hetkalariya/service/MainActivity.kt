package com.hetkalariya.service

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.hetkalariya.service.data.HistoryRecord
import com.hetkalariya.service.model.DocTool
import com.hetkalariya.service.model.ToolCatalog
import com.hetkalariya.service.model.ToolCategory
import com.hetkalariya.service.ui.screens.*
import com.hetkalariya.service.ui.theme.HetkalariyaServiceTheme
import com.hetkalariya.service.utils.FileUtils
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder

private enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    ALL_TOOLS("all_tools", "All Tools", Icons.Rounded.GridView),
    MY_FILES("my_files", "My Files", Icons.Rounded.Folder),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as HetkalariyaApp

        setContent {
            val themeMode by app.settings.themeMode.collectAsState()
            val defaultQuality by app.settings.defaultQuality.collectAsState()
            val autoSaveDownloads by app.settings.autoSaveToDownloads.collectAsState()

            HetkalariyaServiceTheme(themeMode = themeMode) {
                HetkalariyaServiceRoot(
                    app = app,
                    themeMode = themeMode,
                    defaultQuality = defaultQuality,
                    autoSaveDownloads = autoSaveDownloads
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HetkalariyaServiceRoot(
    app: HetkalariyaApp,
    themeMode: com.hetkalariya.service.ui.theme.ThemeMode,
    defaultQuality: Int,
    autoSaveDownloads: Boolean
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: BottomTab.HOME.route

    var historyRecords by remember { mutableStateOf(app.historyDb.getHistory()) }
    var recentToolIds by remember { mutableStateOf(app.historyDb.getRecentToolIds(8)) }
    var selectedCategoryForAll by remember { mutableStateOf<ToolCategory?>(null) }

    // Pre-selected files from Home "Select Files" button
    var stagedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showPickToolSheet by remember { mutableStateOf(false) }

    fun refreshDb() {
        historyRecords = app.historyDb.getHistory()
        recentToolIds = app.historyDb.getRecentToolIds(8)
    }

    fun openTool(tool: DocTool, uris: List<Uri> = emptyList()) {
        app.historyDb.recordToolUse(tool.id)
        refreshDb()
        stagedUris = uris
        navController.navigate("tool/${tool.id}")
    }

    fun openPreview(file: File, mimeType: String) {
        val encPath = URLEncoder.encode(file.absolutePath, "UTF-8")
        val encMime = URLEncoder.encode(mimeType, "UTF-8")
        navController.navigate("preview?path=$encPath&mime=$encMime")
    }

    val homeQuickFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            stagedUris = uris
            showPickToolSheet = true
        }
    }

    if (showPickToolSheet && stagedUris.isNotEmpty()) {
        val firstInfo = remember(stagedUris) { FileUtils.getFileInfo(app, stagedUris.first()) }
        val isPdf = firstInfo.mimeType == "application/pdf" || firstInfo.name.lowercase().endsWith(".pdf")
        val isImage = firstInfo.mimeType.startsWith("image/")
        val suggested = remember(isPdf, isImage, stagedUris.size) {
            when {
                isPdf && stagedUris.size > 1 -> listOfNotNull(
                    ToolCatalog.byId("merge_pdf"),
                    ToolCatalog.byId("compare_pdf")
                )
                isPdf -> listOfNotNull(
                    ToolCatalog.byId("compress_pdf"),
                    ToolCatalog.byId("split_pdf"),
                    ToolCatalog.byId("pdf_to_word"),
                    ToolCatalog.byId("pdf_to_jpg"),
                    ToolCatalog.byId("add_signature"),
                    ToolCatalog.byId("add_watermark"),
                    ToolCatalog.byId("protect_pdf"),
                    ToolCatalog.byId("pdf_summarizer"),
                    ToolCatalog.byId("ask_pdf")
                )
                isImage -> listOfNotNull(
                    ToolCatalog.byId("image_to_pdf"),
                    ToolCatalog.byId("compress_image"),
                    ToolCatalog.byId("resize_image"),
                    ToolCatalog.byId("ocr"),
                    ToolCatalog.byId("jpg_to_png"),
                    ToolCatalog.byId("png_to_jpg")
                )
                else -> listOfNotNull(
                    ToolCatalog.byId("word_to_pdf"),
                    ToolCatalog.byId("excel_to_pdf"),
                    ToolCatalog.byId("ppt_to_pdf"),
                    ToolCatalog.byId("word_counter")
                )
            }
        }
        ModalBottomSheet(
            onDismissRequest = {
                showPickToolSheet = false
                stagedUris = emptyList()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Choose a tool for ${stagedUris.size} file${if (stagedUris.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    firstInfo.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(suggested) { tool ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showPickToolSheet = false
                                    openTool(tool, stagedUris)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(tool.icon, null, tint = tool.accent)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tool.name, style = MaterialTheme.typography.titleSmall)
                                    Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Rounded.ChevronRight, null)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    val showBottomBar = BottomTab.entries.any { it.route == currentRoute }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (tab == BottomTab.ALL_TOOLS) {
                                    selectedCategoryForAll = null
                                }
                                navController.navigate(tab.route) {
                                    popUpTo(BottomTab.HOME.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (showBottomBar) padding else PaddingValues(0.dp)),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() }
        ) {
            composable(BottomTab.HOME.route) {
                HomeScreen(
                    recentToolIds = recentToolIds,
                    totalProcessedFiles = historyRecords.size,
                    onToolClick = { openTool(it) },
                    onSelectFilesClick = {
                        homeQuickFilePicker.launch(
                            arrayOf(
                                "application/pdf",
                                "image/*",
                                "text/plain",
                                "text/csv",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                            )
                        )
                    },
                    onSeeAllCategory = { cat ->
                        selectedCategoryForAll = cat
                        navController.navigate(BottomTab.ALL_TOOLS.route) {
                            popUpTo(BottomTab.HOME.route) { saveState = true }
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(BottomTab.ALL_TOOLS.route) {
                AllToolsScreen(
                    initialCategory = selectedCategoryForAll,
                    onToolClick = { openTool(it) }
                )
            }

            composable(BottomTab.MY_FILES.route) {
                MyFilesScreen(
                    records = historyRecords,
                    onPreviewFile = { file, mime -> openPreview(file, mime) },
                    onDeleteRecord = { rec: HistoryRecord ->
                        app.historyDb.deleteHistoryItem(rec.id, deleteFile = false)
                        refreshDb()
                    },
                    onClearAll = {
                        app.historyDb.clearHistory(deleteFiles = false)
                        refreshDb()
                    }
                )
            }

            composable(BottomTab.SETTINGS.route) {
                SettingsScreen(
                    themeMode = themeMode,
                    defaultQuality = defaultQuality,
                    autoSaveDownloads = autoSaveDownloads,
                    onThemeChange = { app.settings.setThemeMode(it) },
                    onQualityChange = { app.settings.setDefaultQuality(it) },
                    onAutoSaveChange = { app.settings.setAutoSaveToDownloads(it) },
                    onClearHistory = {
                        app.historyDb.clearHistory(deleteFiles = false)
                        refreshDb()
                    }
                )
            }

            composable(
                route = "tool/{toolId}",
                arguments = listOf(navArgument("toolId") { type = NavType.StringType })
            ) { entry ->
                val toolId = entry.arguments?.getString("toolId").orEmpty()
                val tool = ToolCatalog.byId(toolId)
                if (tool != null) {
                    val urisForTool = remember(toolId) { stagedUris }
                    ToolWorkspaceScreen(
                        tool = tool,
                        defaultQuality = defaultQuality,
                        autoSaveDownloads = autoSaveDownloads,
                        initialUris = urisForTool,
                        onBack = {
                            stagedUris = emptyList()
                            navController.popBackStack()
                        },
                        onOutputSaved = { tId, tName, file, mime ->
                            app.historyDb.addHistory(tId, tName, file, mime)
                            refreshDb()
                        },
                        onPreviewFile = { file, mime -> openPreview(file, mime) }
                    )
                }
            }

            composable(
                route = "preview?path={path}&mime={mime}",
                arguments = listOf(
                    navArgument("path") { type = NavType.StringType; defaultValue = "" },
                    navArgument("mime") { type = NavType.StringType; defaultValue = "application/pdf" }
                )
            ) { entry ->
                val rawPath = entry.arguments?.getString("path").orEmpty()
                val rawMime = entry.arguments?.getString("mime").orEmpty()
                val path = URLDecoder.decode(rawPath, "UTF-8")
                val mime = URLDecoder.decode(rawMime, "UTF-8")
                FilePreviewScreen(
                    filePath = path,
                    mimeType = mime,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
