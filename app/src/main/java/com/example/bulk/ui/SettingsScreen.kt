package com.example.bulk.ui

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bulk.data.BackupManager
import com.example.bulk.data.StepFilterConfig
import com.example.bulk.ui.theme.AppThemeState
import com.example.bulk.ui.theme.Hairline
import com.example.bulk.ui.theme.ScreenTitle
import com.example.bulk.ui.theme.SectionState
import com.example.bulk.ui.theme.SegmentedTabs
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

    var versionTapCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(versionTapCount) {
        if (versionTapCount in 1..4) {
            delay(1800)
            versionTapCount = 0
        }
    }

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

            AnimatedVisibility(
                visible = SectionState.hiddenStepMenuUnlocked,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                HiddenStepModeSection(
                    ctx = ctx,
                    onHide = {
                        tick()
                        SectionState.hiddenStepMenuUnlocked = false
                        SectionState.save(ctx)
                    },
                    onMessage = { dataMsg = it }
                )
            }

            Spacer(Modifier.height(48.dp))

            Column(
                Modifier.fillMaxWidth().padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "BURN  ·  v1.5",
                    fontSize = 12.sp,
                    letterSpacing = 3.sp,
                    color = cs.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (!SectionState.hiddenStepMenuUnlocked) {
                            versionTapCount++
                            if (versionTapCount >= 5) {
                                versionTapCount = 0
                                tick()
                                SectionState.hiddenStepMenuUnlocked = true
                                SectionState.save(ctx)
                                dataMsg = "Hidden step options unlocked"
                            }
                        }
                    }
                )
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

@Composable
private fun HiddenStepModeSection(
    ctx: Context,
    onHide: () -> Unit,
    onMessage: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    fun tick() = haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    var startText by remember(SectionState.fakeStartSteps) {
        mutableStateOf(SectionState.fakeStartSteps.toString())
    }
    var endText by remember(SectionState.fakeEndSteps) {
        mutableStateOf(SectionState.fakeEndSteps.toString())
    }
    var extraSteps by remember(SectionState.fakeExtraSteps) {
        mutableIntStateOf(SectionState.fakeExtraSteps)
    }

    val parsedStart = startText.toIntOrNull()
    val parsedEnd = endText.toIntOrNull()
    val rangeError = when {
        parsedStart == null || parsedStart < 0 -> "Enter a valid start step count"
        parsedEnd == null || parsedEnd <= parsedStart -> "End steps must be greater than start steps"
        else -> null
    }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(24.dp))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "STEP MODE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                color = cs.onSurfaceVariant
            )
            Text(
                "Hide",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = cs.primary,
                modifier = Modifier.feelClick(onClick = onHide)
            )
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    "Counting Mode",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (SectionState.fakeStepsEnabled) {
                        "Fake Steps active in custom range"
                    } else {
                        "Original 1:1 hardware step counting"
                    },
                    fontSize = 12.sp,
                    color = cs.onSurfaceVariant
                )

                Spacer(Modifier.height(12.dp))

                SegmentedTabs(
                    tabs = listOf("Original", "Fake Steps"),
                    selected = if (SectionState.fakeStepsEnabled) 1 else 0
                ) { index ->
                    tick()
                    SectionState.fakeStepsEnabled = (index == 1)
                    SectionState.save(ctx)
                }

                AnimatedVisibility(visible = SectionState.fakeStepsEnabled) {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        Hairline()
                        Spacer(Modifier.height(14.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = startText,
                                onValueChange = { startText = it.filter(Char::isDigit).take(6) },
                                label = { Text("Slow down from") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = endText,
                                onValueChange = { endText = it.filter(Char::isDigit).take(6) },
                                label = { Text("Normal again at") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "Hidden steps per 1 shown",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                Text(
                                    "Walk ${1 + extraSteps} steps → screen adds 1 ($extraSteps hidden)",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StepperChip("−", enabled = extraSteps > 1) {
                                    tick()
                                    extraSteps = (extraSteps - 1).coerceAtLeast(1)
                                }
                                Text(
                                    "$extraSteps",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                StepperChip("+", enabled = extraSteps < 20) {
                                    tick()
                                    extraSteps = (extraSteps + 1).coerceAtMost(20)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (rangeError != null) {
                            Text(
                                rangeError,
                                fontSize = 12.sp,
                                color = cs.error,
                                fontWeight = FontWeight.Medium
                            )
                        } else if (parsedStart != null && parsedEnd != null) {
                            val goal = SectionState.dailyGoal
                            val shownInZone = when {
                                goal <= parsedStart -> 0
                                goal >= parsedEnd -> parsedEnd - parsedStart
                                else -> goal - parsedStart
                            }
                            val hiddenForGoal = shownInZone.toLong() * extraSteps
                            val realForGoal = goal.toLong() + hiddenForGoal

                            val fullZoneShown = (parsedEnd - parsedStart).coerceAtLeast(0)
                            val fullZoneHidden = fullZoneShown.toLong() * extraSteps
                            val totalRealToEnd = parsedStart.toLong() + fullZoneShown + fullZoneHidden

                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cs.surfaceVariant.copy(alpha = 0.6f))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "Simple Breakdown",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSurface
                                )
                                Text(
                                    "• Your daily goal: $goal steps",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    "• To reach your goal, you walk: $realForGoal real steps",
                                    fontSize = 12.sp,
                                    color = cs.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "• Hidden steps on the way to goal: $hiddenForGoal steps",
                                    fontSize = 12.sp,
                                    color = cs.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "• At $parsedEnd shown: $totalRealToEnd real steps walked ($fullZoneHidden hidden)",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    "• After $parsedEnd: every step counts normally again",
                                    fontSize = 12.sp,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cs.surfaceVariant)
                                    .feelClick {
                                        startText = StepFilterConfig.DEFAULT_START_STEPS.toString()
                                        endText = StepFilterConfig.DEFAULT_END_STEPS.toString()
                                        extraSteps = StepFilterConfig.DEFAULT_EXTRA_STEPS
                                        SectionState.fakeStartSteps = StepFilterConfig.DEFAULT_START_STEPS
                                        SectionState.fakeEndSteps = StepFilterConfig.DEFAULT_END_STEPS
                                        SectionState.fakeExtraSteps = StepFilterConfig.DEFAULT_EXTRA_STEPS
                                        SectionState.save(ctx)
                                        onMessage("Reset to 5000–7000 (2 extra)")
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Reset Default",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                            }

                            val canSave = rangeError == null && parsedStart != null && parsedEnd != null
                            Box(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (canSave) cs.primary else cs.outlineVariant)
                                    .feelClick(enabled = canSave) {
                                        if (parsedStart != null && parsedEnd != null) {
                                            SectionState.fakeStartSteps = parsedStart
                                            SectionState.fakeEndSteps = parsedEnd
                                            SectionState.fakeExtraSteps = extraSteps
                                            SectionState.save(ctx)
                                            onMessage("Step mode saved")
                                        }
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Save",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canSave) Color.White else cs.onSurfaceVariant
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
private fun StepperChip(label: String, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) cs.surfaceVariant else cs.surfaceVariant.copy(alpha = 0.4f))
            .feelClick(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) cs.onSurface else cs.outline
        )
    }
}


