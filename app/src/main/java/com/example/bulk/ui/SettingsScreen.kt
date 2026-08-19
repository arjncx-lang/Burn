package com.example.bulk.ui

import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Color
import com.example.bulk.openOemKeepAlive
import com.example.bulk.data.strideMeters
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val cs = MaterialTheme.colorScheme
    val dark = AppThemeState.isDarkMode
    val haptic = LocalHapticFeedback.current

    var dataMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(dataMsg) { if (dataMsg != null) { delay(2600); dataMsg = null } }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { dataMsg = if (BackupManager.export(ctx, it)) "Backup exported" else "Export failed" }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            dataMsg = BackupManager.import(ctx, it)
                ?.let { s -> "Merged $s step entries" }
                ?: "Invalid backup file"
        }
    }

    fun tick() = haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    val batteryUnrestricted = remember {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) true
        else (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(ctx.packageName)
    }
    var batteryOk by remember { mutableStateOf(batteryUnrestricted) }
    var showHeight by remember { mutableStateOf(false) }
    if (showHeight) {
        EditHeightDialog(
            current = SectionState.heightCm,
            onDismiss = { showHeight = false }
        ) { cm ->
            showHeight = false
            SectionState.heightCm = cm
            SectionState.save(ctx)
        }
    }

    Box(Modifier.fillMaxSize().background(cs.background).systemBarsPadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {

            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                ScreenTitle("SETTINGS")
            }

            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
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
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "WALKING", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
            )

            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
                Column {
                    val h = SectionState.heightCm
                    DataRow(
                        title = "Your height",
                        subtitle = if (h in 100..250)
                            "$h cm · ${"%.2f".format(strideMeters(h))} m stride"
                        else "Optional · improves km (now ${"%.2f".format(strideMeters(0))} m)"
                    ) { showHeight = true }
                    Hairline(Modifier.padding(horizontal = 16.dp))
                    DataRow(
                        title = if (batteryOk) "Background battery" else "Allow background battery",
                        subtitle = if (batteryOk) "Unrestricted — walks can continue with the screen off"
                        else "Needed so OEM battery savers do not kill a walk"
                    ) {
                        openBatterySettings(ctx)
                        batteryOk = true
                    }
                    Hairline(Modifier.padding(horizontal = 16.dp))
                    DataRow(
                        title = "Keep running on this phone",
                        subtitle = "Autostart + lock Burn in Recents. Infinix and others hide this."
                    ) { openOemKeepAlive(ctx) }
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "DATA", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp, color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp)
            )

            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).surfaceCard(cs, 18.dp)) {
                Column {
                    DataRow("Export backup", "Save all data as a JSON file") {
                        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        exportLauncher.launch("burn-backup-$stamp.json")
                    }
                    Hairline(Modifier.padding(horizontal = 16.dp))
                    DataRow("Import backup", "Merges with your existing data") {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }
                }
            }

            AnimatedVisibility(visible = dataMsg != null, enter = fadeIn(), exit = fadeOut()) {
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
                Text(
                    "BURN  ·  v1.6", fontSize = 12.sp, letterSpacing = 3.sp,
                    color = cs.onSurfaceVariant, fontWeight = FontWeight.Medium
                )
                Text("by Arjun", fontSize = 11.sp, color = cs.outline, fontWeight = FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun EditHeightDialog(current: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(if (current in 100..250) current.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Height") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit).take(3) },
                label = { Text("cm (e.g. 165)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            val cm = text.toIntOrNull() ?: 0
            val ok = cm == 0 || cm in 100..250
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary)
                    .clickable(enabled = ok) { onConfirm(if (cm in 100..250) cm else 0) }
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(if (cm == 0) "Use default" else "Save", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
