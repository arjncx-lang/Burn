package com.example.bulk.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bulk.StepTrackerKeepAlive
import com.example.bulk.StepTrackerService
import com.example.bulk.data.FLEX_UNLOCK_STEPS
import com.example.bulk.data.StepRepository
import com.example.bulk.data.distanceKm
import com.example.bulk.data.kcalForSteps
import com.example.bulk.data.pickWalkFact
import com.example.bulk.data.walkPercent
import com.example.bulk.ui.theme.AppThemeState
import com.example.bulk.ui.theme.IconOrb
import com.example.bulk.ui.theme.ScreenTitle
import com.example.bulk.ui.theme.SectionState
import com.example.bulk.ui.theme.feelClick
import com.example.bulk.ui.theme.surfaceCard
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.min

private fun stepColor(steps: Int, goal: Int, primary: Color, secondary: Color, outline: Color): Color = when {
    steps >= (goal * 1.2).toInt() -> Color(0xFFF43F5E)
    steps >= goal -> primary
    steps >= (goal * 0.5).toInt() -> Color(0xFFF97316)
    steps >= (goal * 0.2).toInt() -> Color(0xFFF59E0B)
    steps >= (goal * 0.1).toInt() -> secondary
    steps >= (goal * 0.05).toInt() -> Color(0xFF14B8A6)
    else -> outline
}

@Composable
fun StepTrackerScreen(onHistory: () -> Unit) {
    val ctx = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val svcSteps by StepTrackerService.steps.collectAsState()
    val isRunning by StepTrackerService.isRunning.collectAsState()
    val isPaused by StepTrackerService.isPaused.collectAsState()
    val accMs by StepTrackerService.accActiveMs.collectAsState()
    val segStart by StepTrackerService.segStartMs.collectAsState()
    val hasSensor by StepTrackerService.hasSensor.collectAsState()

    var showBatteryBanner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        StepTrackerKeepAlive.restoreIfNeeded(ctx)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            showBatteryBanner = !pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }
    }

    var storedToday by remember { mutableIntStateOf(StepRepository(ctx).todayTotal()) }
    LaunchedEffect(isRunning) { if (!isRunning) storedToday = StepRepository(ctx).todayTotal() }

    val displaySteps = if (isRunning) svcSteps else storedToday

    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(isRunning, isPaused) {
        if (!isRunning || isPaused) return@LaunchedEffect
        while (true) {
            delay(1000L)
            nowMs = SystemClock.elapsedRealtime()
        }
    }
    val elapsedMs = if (segStart > 0L) accMs + (nowMs - segStart) else accMs

    val goal = SectionState.dailyGoal
    val progress = (displaySteps.toFloat() / goal).coerceIn(0f, 1f)
    val kcal = kcalForSteps(displaySteps)

    val targetColor = stepColor(displaySteps, goal, cs.primary, cs.secondary, cs.outline)
    val ringColor by animateColorAsState(targetColor, tween(500), label = "rc")
    val animProg by animateFloatAsState(progress, tween(600, easing = FastOutSlowInEasing), label = "rp")

    var hasPermission by remember { mutableStateOf(checkActivityPermission(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            r[Manifest.permission.ACTIVITY_RECOGNITION] != false else true
        val notifOk = if (Build.VERSION.SDK_INT >= 33) r[Manifest.permission.POST_NOTIFICATIONS] != false else true
        if (hasPermission && notifOk) StepTrackerKeepAlive.startService(ctx)
    }

    var showGoalEdit by remember { mutableStateOf(false) }
    if (showGoalEdit) {
        EditGoalDialog(current = goal, onDismiss = { showGoalEdit = false }) { newGoal ->
            showGoalEdit = false
            SectionState.dailyGoal = newGoal
            SectionState.save(ctx)
        }
    }

    val surfaceColor = cs.surface
    val trackColor = cs.outlineVariant

    var toastEgg by remember { mutableStateOf<Int?>(null) }
    var lastEgg by remember { mutableIntStateOf(0) }
    LaunchedEffect(displaySteps) {
        val next = when {
            displaySteps >= 11_000 -> 11
            displaySteps >= 10_000 -> 10
            displaySteps >= 8_000 -> 8
            else -> return@LaunchedEffect
        }
        if (next <= lastEgg) return@LaunchedEffect
        lastEgg = next
        toastEgg = next
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(2800)
        if (toastEgg == next) toastEgg = null
    }

    val stepsAnim by animateIntAsState(displaySteps, tween(160), label = "steps")
    val pctAnim by animateIntAsState(walkPercent(displaySteps), tween(420), label = "pct")
    var fact by remember { mutableStateOf("") }
    val stepsNow = rememberUpdatedState(displaySteps)
    val kcalNow = rememberUpdatedState(kcal)
    LaunchedEffect(Unit) {
        fact = pickWalkFact(stepsNow.value, kcalNow.value, fact)
    }

    Box(Modifier.fillMaxSize().background(cs.background).systemBarsPadding()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ScreenTitle("STEPS")
                IconOrb(onClick = onHistory) {
                    Icon(
                        Icons.Rounded.History, contentDescription = "History",
                        tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showBatteryBanner) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (AppThemeState.isDarkMode) Color(0xFF3A2E00) else Color(0xFFFFF3CD))
                        .feelClick {
                            showBatteryBanner = false
                            openBatterySettings(ctx)
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val bannerFg = if (AppThemeState.isDarkMode) Color(0xFFFFE08A) else Color(0xFF7A5800)
                    Text(
                        "Allow unrestricted battery so walks keep counting",
                        fontSize = 12.sp, color = bannerFg,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
                    )
                    Text("Fix", fontSize = 12.sp, color = bannerFg, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }

            Column(
                Modifier.weight(1f).fillMaxWidth().padding(bottom = 20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    !hasSensor -> InfoCard("This phone has no motion sensors Burn can use.", cs)
                    !hasPermission -> PermCard(cs) {
                        permLauncher.launch(neededPermissions())
                    }
                    else -> {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).aspectRatio(1f), Alignment.Center) {
                            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                                val sz = min(size.width, size.height)
                                val sw = sz * 0.065f
                                val r = (sz - sw) / 2f
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val tl = Offset(cx - r, cy - r)
                                val arc = Size(r * 2, r * 2)
                                val center = Offset(cx, cy)
                                drawCircle(surfaceColor, r - sw / 2f - 2f, center)
                                drawArc(trackColor, -90f, 360f, false, tl, arc, style = Stroke(sw, cap = StrokeCap.Round))
                                if (animProg > 0.004f) {
                                    drawArc(
                                        ringColor, -90f, animProg * 360f, false, tl, arc,
                                        style = Stroke(sw, cap = StrokeCap.Round)
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                when {
                                    isPaused -> Text(
                                        "PAUSED", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.4.sp, color = cs.tertiary
                                    )
                                    isRunning -> WalkingLabel(cs)
                                    else -> Icon(
                                        Icons.AutoMirrored.Rounded.DirectionsWalk,
                                        contentDescription = null, tint = ringColor,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "$stepsAnim",
                                    fontSize = 58.sp, fontWeight = FontWeight.Bold, lineHeight = 58.sp,
                                    color = if (displaySteps == 0 && !isRunning) cs.outline else ringColor
                                )
                                Text("steps today", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    fmtElapsed(if (isRunning || elapsedMs > 0L) elapsedMs else 0L),
                                    fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = if (isRunning && !isPaused) cs.onSurface else cs.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        String.format(Locale.getDefault(), "%.2f km", distanceKm(displaySteps, SectionState.heightCm)),
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant
                                    )
                                    Box(Modifier.size(3.dp).clip(CircleShape).background(cs.outline))
                                    Text(
                                        "$kcal kcal",
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                val goalLabel = when {
                                    displaySteps >= (goal * 1.2).toInt() -> "${displaySteps - goal} beyond goal"
                                    displaySteps >= goal -> "Daily goal reached"
                                    displaySteps > 0 -> "${goal - displaySteps} steps to daily goal"
                                    else -> "Goal: $goal steps"
                                }
                                AnimatedContent(
                                    targetState = goalLabel,
                                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                                    label = "goal"
                                ) { label ->
                                    Text(
                                        label,
                                        fontSize = 12.sp,
                                        color = if (displaySteps >= goal) ringColor else cs.onSurfaceVariant,
                                        fontWeight = if (displaySteps >= goal) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        if (fact.isNotBlank()) {
                            Column(
                                Modifier.padding(horizontal = 28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (displaySteps >= FLEX_UNLOCK_STEPS) {
                                    Text(
                                        "Ahead of $pctAnim% of people today",
                                        fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                Text(
                                    fact,
                                    fontSize = 13.sp, color = cs.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 28.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isRunning) Color(0xFFF43F5E) else cs.primary)
                                .feelClick {
                                    if (isRunning) StepTrackerKeepAlive.startService(ctx, StepTrackerService.ACTION_STOP)
                                    else {
                                        val missing = neededPermissions().filter {
                                            ctx.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
                                        }
                                        if (missing.isNotEmpty()) permLauncher.launch(missing.toTypedArray())
                                        else StepTrackerKeepAlive.startService(ctx)
                                    }
                                }
                                .padding(vertical = 18.dp),
                            Alignment.Center
                        ) {
                            Text(
                                if (isRunning) "Stop & Save" else "Start Walking",
                                fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White
                            )
                        }

                        if (!isRunning) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Edit · Goal: $goal", fontSize = 13.sp, color = cs.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.feelClick { showGoalEdit = true }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = toastEgg != null,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220))
        ) {
            val (msg, bg) = when (toastEgg) {
                8 -> "8,000 · you're on fire" to Color(0xFFF97316)
                10 -> "10,000 · goal crushed" to cs.primary
                else -> "11,000 · secret unlocked" to Color(0xFFFFD700)
            }
            val fg = if (toastEgg == 11) Color(0xFF1A1A1A) else Color.White
            Box(
                Modifier.clip(RoundedCornerShape(20.dp)).background(bg)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(msg, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = fg)
            }
        }
    }
}

@Composable
private fun WalkingLabel(cs: ColorScheme) {
    val inf = rememberInfiniteTransition(label = "live")
    val pulse by inf.animateFloat(
        0.35f, 1f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "live"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(6.dp).clip(CircleShape).background(cs.secondary.copy(alpha = pulse)))
        Text(
            "WALKING", fontSize = 10.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp, color = cs.secondary
        )
    }
}

@Composable
private fun InfoCard(msg: String, cs: ColorScheme) =
    Box(Modifier.fillMaxWidth().padding(24.dp).surfaceCard(cs, 20.dp).padding(24.dp)) {
        Text(msg, fontSize = 15.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
    }

@Composable
private fun PermCard(cs: ColorScheme, onRequest: () -> Unit) =
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).surfaceCard(cs, 20.dp).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Permission needed", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            "Activity recognition is required to count steps.",
            fontSize = 13.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.primary)
                .feelClick { onRequest() }.padding(vertical = 14.dp),
            Alignment.Center
        ) {
            Text("Grant Permission", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        }
    }

@Composable
private fun EditGoalDialog(current: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change daily goal") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(6) },
                label = { Text("Steps (e.g. 8000)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = (text.toIntOrNull() ?: 0) >= 100) {
                        onConfirm(text.toIntOrNull() ?: current)
                    }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text("Save", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun checkActivityPermission(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
    return ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
}

private fun neededPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

internal fun openBatterySettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    } catch (_: Exception) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}

internal fun fmtElapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
