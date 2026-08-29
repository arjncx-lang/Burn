package com.example.bulk.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bulk.data.BackupManager
import com.example.bulk.ui.theme.AppThemeState
import com.example.bulk.ui.theme.Hairline
import com.example.bulk.ui.theme.ScreenTitle
import com.example.bulk.ui.theme.SectionState
import com.example.bulk.ui.theme.bulkSwitchColors
import com.example.bulk.ui.theme.feelClick
import com.example.bulk.ui.theme.surfaceCard
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(ctx: Context) {
    val cs     = MaterialTheme.colorScheme
    val dark   = AppThemeState.isDarkMode
    val haptic = LocalHapticFeedback.current

    var dataMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(dataMsg) { if (dataMsg != null) { delay(2600); dataMsg = null } }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { dataMsg = if (BackupManager.export(ctx, it)) "Backup exported" else "Export failed" }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            dataMsg = BackupManager.import(ctx, it)
                ?.let { s -> "Merged $s step entries" }
                ?: "Invalid backup file"
        }
    }

    fun tick() = haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    Box(Modifier.fillMaxSize().background(cs.background).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {

            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                ScreenTitle("SETTINGS")
            }

            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Dark Mode", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            Text(
                                if (dark) "Pitch black" else "Light",
                                fontSize = 12.sp, color = cs.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = dark,
                            onCheckedChange = {
                                tick()
                                AppThemeState.isDarkMode = it
                                SectionState.save(ctx)
                            },
                            colors = bulkSwitchColors()
                        )
                    }
                    Hairline(Modifier.padding(horizontal = 16.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Play / Pause Controls", fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold, color = cs.onSurface)
                            Text("Compact walk button", fontSize = 12.sp, color = cs.onSurfaceVariant)
                        }
                        Switch(
                            checked = SectionState.usePlayPauseButtons,
                            onCheckedChange = {
                                tick()
                                SectionState.usePlayPauseButtons = it
                                SectionState.save(ctx)
                            },
                            colors = bulkSwitchColors()
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Text("DATA", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp))

            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
                Column {
                    DataRow("Export backup", "Save all data as a JSON file") {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                        exportLauncher.launch("bulk-backup-$stamp.json")
                    }
                    Hairline(Modifier.padding(horizontal = 16.dp))
                    DataRow("Import backup", "Merges with your existing data") {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }
                }
            }

            AnimatedVisibility(
                visible = dataMsg != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Text(
                    dataMsg.orEmpty(), fontSize = 12.sp, color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp)
                )
            }

            Spacer(Modifier.height(48.dp))

            Column(
                Modifier.fillMaxWidth().padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("BURN  ·  v1.4", fontSize = 12.sp, letterSpacing = 3.sp,
                    color = cs.onSurfaceVariant, fontWeight = FontWeight.Medium)
                Text("by Arjun", fontSize = 11.sp, color = cs.outline,
                    fontWeight = FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun DataRow(title: String, subtitle: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().feelClick(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 15.dp)
    ) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface)
        Text(subtitle, fontSize = 12.sp, color = cs.onSurfaceVariant)
    }
}


