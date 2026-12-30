package com.hetkalariya.service.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hetkalariya.service.data.HistoryRecord
import com.hetkalariya.service.ui.theme.*
import com.hetkalariya.service.utils.FileUtils
import java.io.File

@Composable
fun MyFilesScreen(
    records: List<HistoryRecord>,
    onPreviewFile: (File, String) -> Unit,
    onDeleteRecord: (HistoryRecord) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear History?") },
            text = { Text("This removes your recent processing history from the app.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    showClearDialog = false
                }) {
                    Text("Clear", color = AccentRose)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "My Files",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${records.size} processed document${if (records.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (records.isNotEmpty()) {
                    TextButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Rounded.DeleteSweep, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }
        }

        if (records.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.FolderOpen,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Text(
                            "No processed files yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Files you merge, convert, scan, or generate will appear here for quick access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(records, key = { it.id }) { item ->
                val file = File(item.filePath)
                val exists = file.exists()
                val iconColor = when {
                    item.mimeType == "application/pdf" -> AccentRose
                    item.mimeType.startsWith("image/") -> AccentCyan
                    item.fileName.endsWith(".docx") -> BrandBlue
                    item.fileName.endsWith(".xlsx") || item.fileName.endsWith(".csv") -> AccentEmerald
                    item.fileName.endsWith(".pptx") -> AccentOrange
                    else -> BrandPurple
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            if (exists) {
                                if (item.mimeType == "application/pdf" || item.mimeType.startsWith("image/")) {
                                    onPreviewFile(file, item.mimeType)
                                } else {
                                    FileUtils.openFileExternal(context, file, item.mimeType)
                                }
                            } else {
                                Toast.makeText(context, "File was moved or deleted.", Toast.LENGTH_SHORT).show()
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(iconColor.copy(alpha = 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    item.mimeType == "application/pdf" -> Icons.Rounded.PictureAsPdf
                                    item.mimeType.startsWith("image/") -> Icons.Rounded.Image
                                    item.fileName.endsWith(".zip") -> Icons.Rounded.FolderZip
                                    else -> Icons.Rounded.Description
                                },
                                contentDescription = null,
                                tint = iconColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = item.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.toolName} • ${FileUtils.formatFileSize(item.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = FileUtils.formatTimestamp(item.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (exists) {
                            IconButton(onClick = { FileUtils.shareFile(context, file, item.mimeType) }) {
                                Icon(Icons.Rounded.Share, "Share", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                val saved = FileUtils.saveToDownloads(context, file, item.mimeType)
                                Toast.makeText(
                                    context,
                                    if (saved != null) "Saved to Downloads/HetkalariyaService" else "Save failed",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }) {
                                Icon(Icons.Rounded.Download, "Save", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { onDeleteRecord(item) }) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = AccentRose)
                        }
                    }
                }
            }
        }
    }
}
