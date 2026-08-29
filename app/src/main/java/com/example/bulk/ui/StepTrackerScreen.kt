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
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.bulk.StepTrackerService
import com.example.bulk.data.StepRepository
import com.example.bulk.data.pickWalkFact
import com.example.bulk.ui.theme.AppThemeState
import com.example.bulk.ui.theme.IconOrb
import com.example.bulk.ui.theme.ScreenTitle
import com.example.bulk.ui.theme.SectionState
import com.example.bulk.ui.theme.feelClick
import com.example.bulk.ui.theme.surfaceCard
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private fun stepColor(steps: Int, goal: Int, primary: Color, secondary: Color, outline: Color): Color = when {
    steps >= (goal * 1.2).toInt() -> Color(0xFFF43F5E)
    steps >= goal                 -> primary
    steps >= (goal * 0.5).toInt() -> Color(0xFFF97316)
    steps >= (goal * 0.2).toInt() -> Color(0xFFF59E0B)
    steps >= (goal * 0.1).toInt() -> secondary
    steps >= (goal * 0.05).toInt()-> Color(0xFF14B8A6)
    else                          -> outline
}

internal const val FLEX_UNLOCK_STEPS = 4_000

/** Typical daily-step curve: share of walkers you are ahead of (0–1). */
internal fun walkPercentile(steps: Int): Float {
    val points = listOf(
        0 to 0f, 1_000 to 0.08f, 2_000 to 0.18f, 3_000 to 0.32f,
        4_000 to 0.45f, 5_000 to 0.55f, 6_000 to 0.64f, 7_000 to 0.72f,
        8_000 to 0.78f, 9_000 to 0.83f, 10_000 to 0.88f, 11_000 to 0.91f,
        12_000 to 0.94f, 15_000 to 0.97f, 20_000 to 0.99f, 30_000 to 0.997f
    )
    val s = steps.coerceAtLeast(0)
    if (s >= points.last().first) return points.last().second
    for (i in 0 until points.lastIndex) {
        val (a, pa) = points[i]
        val (b, pb) = points[i + 1]
        if (s in a..b) {
            val t = (s - a).toFloat() / (b - a)
            return pa + (pb - pa) * t
        }
    }
    return 0f
}

internal fun walkPercent(steps: Int): Int =
    (walkPercentile(steps) * 100f).toInt().coerceIn(1, 99)

@Composable
fun StepTrackerScreen(onHistory: () -> Unit) {
    val ctx       = LocalContext.current
    val cs        = MaterialTheme.colorScheme
    val haptic    = LocalHapticFeedback.current
    val svcSteps  by StepTrackerService.steps.collectAsState()
    val isRunning by StepTrackerService.isRunning.collectAsState()
    val accMs     by StepTrackerService.accActiveMs.collectAsState()
    val segStart  by StepTrackerService.segStartMs.collectAsState()
    val hasSensor by StepTrackerService.hasSensor.collectAsState()

    // Read persisted session state — used when the service was killed and flows reset to defaults
    val sessionPrefs = remember { ctx.getSharedPreferences("step_session_state", Context.MODE_PRIVATE) }
    val savedIsRunning = remember { sessionPrefs.getBoolean("isRunning", false) }
    val savedSteps     = remember { sessionPrefs.getInt("steps", 0) }

    var showBatteryBanner by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Restart service if it was killed mid-session
        if (savedIsRunning && !isRunning) launchSvc(ctx, null)

        // Check battery optimization — request if not yet exempted, show banner if denied
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
                try {
                    ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${ctx.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                } catch (_: Exception) {
                    showBatteryBanner = true
                }
            }
        }
    }

    var storedToday by remember { mutableIntStateOf(StepRepository(ctx).todayTotal()) }
    LaunchedEffect(isRunning) { if (!isRunning) storedToday = StepRepository(ctx).todayTotal() }

    // Priority: live flow > saved session from prefs > DB total
    val displaySteps = when {
        isRunning        -> svcSteps
        savedIsRunning   -> if (svcSteps > 0) svcSteps else savedSteps
        else             -> storedToday
    }

    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) { while (true) { delay(1000L); nowMs = SystemClock.elapsedRealtime() } }
    val elapsedMs = if (segStart > 0L) accMs + (nowMs - segStart) else accMs

    val goal     = SectionState.dailyGoal
    val progress = (displaySteps.toFloat() / goal).coerceIn(0f, 1f)
    val kcal     = (displaySteps * 0.04f).toInt()

    val targetColor = stepColor(displaySteps, goal, cs.primary, cs.secondary, cs.outline)
    val ringColor   by animateColorAsState(targetColor, tween(500), label = "rc")
    val animProg    by animateFloatAsState(progress, tween(600, easing = FastOutSlowInEasing), label = "rp")

    var hasPermission by remember { mutableStateOf(checkActivityPermission(ctx)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        hasPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            r[Manifest.permission.ACTIVITY_RECOGNITION] == true else true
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
    val trackColor   = cs.outlineVariant
    val usePlayPause = SectionState.usePlayPauseButtons

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val eggPrefs = remember { ctx.getSharedPreferences("step_eggs", Context.MODE_PRIVATE) }
    var shown8k  by remember { mutableStateOf(eggPrefs.getString("egg_8k", "") == todayKey) }
    var shown10k by remember { mutableStateOf(eggPrefs.getString("egg_10k", "") == todayKey) }
    var shown11k by remember { mutableStateOf(eggPrefs.getString("egg_11k", "") == todayKey) }
    var toastEgg by remember { mutableStateOf<Int?>(null) }

    fun markEgg(key: String) {
        eggPrefs.edit().putString(key, todayKey).apply()
    }

    LaunchedEffect(displaySteps) {
        val next = when {
            displaySteps >= 11_000 && !shown11k -> 11
            displaySteps >= 10_000 && !shown10k -> 10
            displaySteps >= 8_000 && !shown8k -> 8
            else -> return@LaunchedEffect
        }
        if (displaySteps >= 8_000 && !shown8k) { shown8k = true; markEgg("egg_8k") }
        if (displaySteps >= 10_000 && !shown10k) { shown10k = true; markEgg("egg_10k") }
        if (displaySteps >= 11_000 && !shown11k) { shown11k = true; markEgg("egg_11k") }
        toastEgg = next
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        delay(3400)
        if (toastEgg == next) toastEgg = null
    }

    val infinite = rememberInfiniteTransition(label = "eggs")
    val pulse = infinite.animateFloat(
        0.92f, 1.12f,
        infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val spin = infinite.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "spin"
    )
    val expand = infinite.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2200, easing = LinearEasing)),
        label = "expand"
    )
    val rainbowHue = infinite.animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "hue"
    )

    val hit8k  = displaySteps >= 8_000
    val hit10k = displaySteps >= 10_000
    val hit11k = displaySteps >= 11_000
    val numberColor = if (hit11k) Color.hsv(rainbowHue.value, 0.72f, 1f) else
        if (displaySteps == 0 && !isRunning) cs.outline else ringColor

    val stepsAnim by animateIntAsState(displaySteps, tween(160), label = "steps")
    val pctAnim by animateIntAsState(walkPercent(displaySteps), tween(420), label = "pct")
    var fact by remember { mutableStateOf("") }
    val stepsNow = rememberUpdatedState(displaySteps)
    val kcalNow = rememberUpdatedState(kcal)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                fact = pickWalkFact(stepsNow.value, kcalNow.value, fact)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val livePulse = infinite.animateFloat(
        0.35f, 1f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "live"
    )

    Box(Modifier.fillMaxSize().background(cs.background).systemBarsPadding()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {

            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                ScreenTitle("STEPS")
                IconOrb(onClick = onHistory) {
                    Icon(Icons.Rounded.History, contentDescription = "History",
                        tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }

            if (showBatteryBanner) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (AppThemeState.isDarkMode) Color(0xFF3A2E00) else Color(0xFFFFF3CD))
                        .feelClick {
                            showBatteryBanner = false
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${ctx.packageName}")
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val bannerFg = if (AppThemeState.isDarkMode) Color(0xFFFFE08A) else Color(0xFF7A5800)
                    Text("Allow background usage in Battery settings",
                        fontSize = 12.sp, color = bannerFg,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("Fix", fontSize = 12.sp, color = bannerFg,
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }

            Column(Modifier.weight(1f).fillMaxWidth().padding(bottom = 20.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally) {

                when {
                    !hasSensor     -> InfoCard("No step sensor on this device.", cs)
                    !hasPermission -> PermCard(cs) {
                        permLauncher.launch(buildList {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                                add(Manifest.permission.ACTIVITY_RECOGNITION)
                            if (Build.VERSION.SDK_INT >= 33)
                                add(Manifest.permission.POST_NOTIFICATIONS)
                        }.toTypedArray())
                    }
                    else -> {
                        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).aspectRatio(1f), Alignment.Center) {
                            Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                                val sz = min(size.width, size.height)
                                val sw = sz * 0.065f
                                val r  = (sz - sw) / 2f
                                val cx = size.width / 2f; val cy = size.height / 2f
                                val tl = Offset(cx - r, cy - r); val arc = Size(r * 2, r * 2)
                                val center = Offset(cx, cy)

                                if (hit8k) {
                                    drawCircle(
                                        Color(0xFFF97316).copy(alpha = 0.14f * pulse.value),
                                        r + sw * 1.4f, center
                                    )
                                }

                                if (hit10k) {
                                    val t = expand.value
                                    drawCircle(
                                        ringColor.copy(alpha = (1f - t) * 0.35f),
                                        r + sw * 0.6f + t * sw * 3.2f, center,
                                        style = Stroke(width = sw * 0.35f)
                                    )
                                    drawCircle(
                                        ringColor.copy(alpha = (1f - ((t + 0.5f) % 1f)) * 0.22f),
                                        r + sw * 0.6f + ((t + 0.5f) % 1f) * sw * 3.2f, center,
                                        style = Stroke(width = sw * 0.25f)
                                    )
                                }

                                drawCircle(surfaceColor, r - sw / 2f - 2f, center)
                                drawArc(trackColor, -90f, 360f, false, tl, arc, style = Stroke(sw, cap = StrokeCap.Round))
                                if (animProg > 0.004f) {
                                    val stroke = if (hit10k) sw * pulse.value else sw
                                    drawArc(
                                        ringColor, -90f, animProg * 360f, false, tl, arc,
                                        style = Stroke(stroke, cap = StrokeCap.Round)
                                    )
                                }

                                if (hit11k) {
                                    rotate(spin.value, center) {
                                        val gold = Color(0xFFFFD700)
                                        for (i in 0 until 10) {
                                            val a = Math.toRadians((i * 36).toDouble())
                                            val pr = r + sw * 0.85f
                                            val px = cx + (cos(a) * pr).toFloat()
                                            val py = cy + (sin(a) * pr).toFloat()
                                            drawCircle(gold, 5.5f * pulse.value, Offset(px, py), alpha = 0.9f)
                                        }
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (isRunning) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            Modifier.size(6.dp).clip(CircleShape)
                                                .background(cs.secondary.copy(alpha = livePulse.value))
                                        )
                                        Text("WALKING", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.4.sp, color = cs.secondary)
                                    }
                                } else {
                                    Icon(Icons.AutoMirrored.Rounded.DirectionsWalk,
                                        contentDescription = null, tint = ringColor,
                                        modifier = Modifier.size(32.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text("$stepsAnim",
                                    fontSize = 58.sp, fontWeight = FontWeight.Bold, lineHeight = 58.sp,
                                    color = numberColor)
                                Text("steps today", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    fmtElapsed(if (isRunning || elapsedMs > 0L) elapsedMs else 0L),
                                    fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = if (isRunning) cs.onSurface else cs.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(String.format(Locale.getDefault(), "%.2f km", displaySteps * 0.762f / 1000f),
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                                    Box(Modifier.size(3.dp).clip(CircleShape).background(cs.outline))
                                    Text("$kcal kcal",
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = cs.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(4.dp))
                                val goalLabel = when {
                                    displaySteps >= (goal * 1.2).toInt() -> "${displaySteps - goal} beyond goal"
                                    displaySteps >= goal -> "Daily goal reached"
                                    displaySteps > 0    -> "${goal - displaySteps} steps to daily goal"
                                    else                -> "Goal: $goal steps"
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

                        if (hit8k || hit10k || hit11k) {
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (hit8k)  EggChip("8K  on fire", Color(0xFFF97316))
                                if (hit10k) EggChip("10K  crushed", cs.primary)
                                if (hit11k) EggChip("11K  legend", Color(0xFFFFD700))
                            }
                        }

                        Spacer(Modifier.height(20.dp))

                        if (usePlayPause) {
                            Box(
                                Modifier.size(76.dp).clip(CircleShape)
                                    .background(if (isRunning) Color(0xFFF43F5E) else cs.primary)
                                    .feelClick {
                                        if (isRunning) launchSvc(ctx, StepTrackerService.ACTION_STOP)
                                        else launchSvc(ctx, null)
                                    },
                                Alignment.Center
                            ) {
                                Icon(
                                    if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isRunning) "Stop & Save" else "Start",
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                        } else {
                            Box(
                                Modifier.fillMaxWidth().padding(horizontal = 28.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isRunning) Color(0xFFF43F5E) else cs.primary)
                                    .feelClick {
                                        if (isRunning) launchSvc(ctx, StepTrackerService.ACTION_STOP)
                                        else launchSvc(ctx, null)
                                    }
                                    .padding(vertical = 18.dp),
                                Alignment.Center
                            ) {
                                Text(if (isRunning) "Stop & Save" else "Start Walking",
                                    fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        if (!isRunning) {
                            Spacer(Modifier.height(16.dp))
                            Text("Edit · Goal: $goal", fontSize = 13.sp, color = cs.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.feelClick { showGoalEdit = true })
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
            val egg = toastEgg
            val (msg, bg) = when (egg) {
                8    -> "8,000 · you're on fire" to Color(0xFFF97316)
                10   -> "10,000 · goal crushed" to cs.primary
                else -> "11,000 · secret unlocked" to Color(0xFFFFD700)
            }
            val fg = if (egg == 11) Color(0xFF1A1A1A) else Color.White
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
private fun EggChip(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(0.16f))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable private fun InfoCard(msg: String, cs: ColorScheme) =
    Box(Modifier.fillMaxWidth().padding(24.dp).surfaceCard(cs, 20.dp).padding(24.dp)) {
        Text(msg, fontSize = 15.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center) }

@Composable private fun PermCard(cs: ColorScheme, onRequest: () -> Unit) =
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).surfaceCard(cs, 20.dp).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Permission needed", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = cs.onSurface)
        Spacer(Modifier.height(6.dp))
        Text("Activity recognition required to count steps.",
            fontSize = 13.sp, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(cs.primary)
            .feelClick { onRequest() }.padding(vertical = 14.dp), Alignment.Center) {
            Text("Grant Permission", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White) } }

@Composable private fun EditGoalDialog(current: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change daily goal") },
        text = {
            OutlinedTextField(value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(6) },
                label = { Text("Steps (e.g. 8000)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary)
                .clickable(enabled = (text.toIntOrNull() ?: 0) >= 100) {
                    onConfirm(text.toIntOrNull() ?: current)
                }
                .padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("Save", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun checkActivityPermission(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
    return ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
}
private fun launchSvc(ctx: Context, action: String?) {
    val i = Intent(ctx, com.example.bulk.StepTrackerService::class.java)
        .also { if (action != null) it.action = action }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
    else ctx.startService(i)
}
internal fun fmtElapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}
