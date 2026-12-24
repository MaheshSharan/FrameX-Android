package com.framex.app.ui.screens.performance.dialogs

import com.framex.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.framex.app.gaming.AppInfo
import com.framex.app.ui.screens.performance.AppIconCache

@Composable
fun AddGameModal(
    userApps: List<AppInfo>,
    launcherGames: Set<String>,
    onDismiss: () -> Unit,
    onToggleLauncherGame: (String) -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Color.White.copy(0.06f))
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    stringResource(R.string.perf_add_games_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    stringResource(R.string.perf_add_games_hint),
                    color = Color.Gray,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(16.dp))

                var query by remember { mutableStateOf("") }
                AppSearchField(query = query, onQueryChange = { query = it })
                Spacer(modifier = Modifier.height(8.dp))

                val matches = remember(userApps, query) {
                    userApps.filter { it.label.contains(query.trim(), ignoreCase = true) }
                }
                val (games, others) = remember(matches) { matches.partition { it.isGame } }
                // Package names only help when two apps share a label.
                val repeatedLabels = remember(userApps) {
                    userApps.groupingBy { it.label }.eachCount().filterValues { it > 1 }.keys
                }
                val row: @Composable (AppInfo) -> Unit = { app ->
                        val isAdded = launcherGames.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onToggleLauncherGame(app.packageName) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            var iconBitmap by remember(app.packageName) {
                                mutableStateOf(AppIconCache.get(app.packageName))
                            }
                            LaunchedEffect(app.packageName) {
                                if (iconBitmap == null) {
                                    iconBitmap = AppIconCache.loadIcon(context, app.packageName)
                                }
                            }
                            val currentBitmap = iconBitmap
                            if (currentBitmap != null) {
                                Image(
                                    bitmap = currentBitmap,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        app.label.take(2).uppercase(),
                                        color = Color.White.copy(0.6f),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                if (app.label in repeatedLabels) {
                                    Text(
                                        app.packageName,
                                        color = Color.Gray,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Checkbox(
                                checked = isAdded,
                                onCheckedChange = { onToggleLauncherGame(app.packageName) },
                                colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                            )
                        }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (games.isNotEmpty()) {
                        item(key = "header_games") { GroupHeader(R.string.perf_group_games) }
                        items(games, key = { it.packageName }) { row(it) }
                        if (others.isNotEmpty()) item(key = "header_other") { GroupHeader(R.string.perf_group_other) }
                    }
                    items(others, key = { it.packageName }) { row(it) }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.common_done), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AppSearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.perf_search_apps)) },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GroupHeader(titleRes: Int) {
    Text(
        text = stringResource(titleRes),
        style = MaterialTheme.typography.labelLarge,
        color = Color.Gray,
        modifier = Modifier.padding(vertical = 4.dp)
    )
}
