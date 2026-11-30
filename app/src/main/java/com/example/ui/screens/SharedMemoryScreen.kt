package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MemoryCategory
import com.example.model.ProjectMemoryItem
import com.example.ui.UiState
import com.example.ui.components.PostPublishAnalyticsDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioEmerald
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioViolet

@Composable
fun SharedMemoryScreen(
    memoryState: UiState<List<ProjectMemoryItem>>,
    activeProjectId: String?,
    activeProjectTitle: String?,
    onApproveLesson: (String, String, Boolean) -> Unit,
    onSubmitAnalytics: (String, Long, Double, Double, Long, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var showAnalyticsDialog by remember { mutableStateOf(false) }

    val items = (memoryState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(items, searchQuery, selectedCategory) {
        items.filter { item ->
            val catOk = selectedCategory == null || item.categoryEnum() == selectedCategory
            val qOk = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.content.contains(searchQuery, ignoreCase = true) ||
                item.tags.any { it.contains(searchQuery, ignoreCase = true) }
            catOk && qOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Shared Project Memory", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = activeProjectTitle ?: "Persistent context & learned lessons",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeProjectId != null) {
                    Button(
                        onClick = { showAnalyticsDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioCyan, contentColor = Color.Black),
                        modifier = Modifier.testTag("log_analytics_button")
                    ) {
                        Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Log Metrics")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search scripts, research, storyboards, lessons...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("memory_search_input")
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All (${items.size})") }
                )
                MemoryCategory.entries.forEach { cat ->
                    val count = items.count { it.categoryEnum() == cat }
                    if (count > 0) {
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = StudioViolet, modifier = Modifier.size(36.dp))
                        Text("Memory vault is ready", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Research findings, scripts, storyboards, QA reports, analytics, and Learning Agent proposals persist here for context retrieval.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { mem ->
            val isExpanded = expandedId == mem.id
            val catColor = when (mem.categoryEnum()) {
                MemoryCategory.LEARNED_LESSON -> if (mem.approved) StudioEmerald else StudioAmber
                MemoryCategory.ANALYTICS -> StudioCyan
                MemoryCategory.SCRIPT_REVISION, MemoryCategory.SELECTED_IDEA -> StudioCrimson
                MemoryCategory.QUALITY_REPORT -> StudioViolet
                else -> StudioCyan
            }

            Surface(
                onClick = { expandedId = if (isExpanded) null else mem.id },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(mem.categoryEnum().label, catColor)
                        Text(
                            text = "rev ${mem.revisionNumber} • ${mem.authorAgentId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(mem.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = mem.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isExpanded) 80 else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mem.categoryEnum() == MemoryCategory.LEARNED_LESSON && !mem.approved && activeProjectId != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApproveLesson(activeProjectId, mem.id, true) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color.Black),
                                modifier = Modifier.testTag("approve_lesson_${mem.id}")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Approve Lesson")
                            }
                            OutlinedButton(
                                onClick = { onApproveLesson(activeProjectId, mem.id, false) }
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAnalyticsDialog && activeProjectId != null) {
        PostPublishAnalyticsDialog(
            onDismiss = { showAnalyticsDialog = false },
            onSubmit = { views, ctr, avd, imp, notes ->
                onSubmitAnalytics(activeProjectId, views, ctr, avd, imp, notes)
            }
        )
    }
}
