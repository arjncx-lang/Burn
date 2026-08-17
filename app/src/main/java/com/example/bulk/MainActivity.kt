package com.example.bulk

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.bulk.ui.SettingsScreen
import com.example.bulk.ui.StepHistoryScreen
import com.example.bulk.ui.StepTrackerScreen
import com.example.bulk.ui.theme.BulkTheme
import com.example.bulk.ui.theme.SectionState
import com.example.bulk.ui.theme.feelClick

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SectionState.load(this)
        enableEdgeToEdge()
        setContent { BulkTheme { AppNavHost() } }
    }
}

private enum class Tab { STEPS, SETTINGS }

private data class NavItem(val tab: Tab, val icon: ImageVector, val label: String, val color: Color)

private val NAV_ITEMS = listOf(
    NavItem(Tab.STEPS,    Icons.AutoMirrored.Rounded.DirectionsWalk, "Steps",    Color(0xFF6366F1)),
    NavItem(Tab.SETTINGS, Icons.Rounded.Settings,                    "Settings", Color(0xFF94A3B8))
)

@Composable
private fun AppNavHost() {
    val ctx = LocalContext.current
    val cs  = MaterialTheme.colorScheme

    var selectedTab     by remember { mutableStateOf(Tab.STEPS) }
    var showStepHistory by remember { mutableStateOf(false) }

    val page = if (showStepHistory) "history" else selectedTab.name

    Box(Modifier.fillMaxSize().background(cs.background)) {
        AnimatedContent(
            targetState = page,
            modifier = Modifier.fillMaxSize().padding(bottom = 74.dp),
            transitionSpec = {
                fadeIn(tween(170)) togetherWith fadeOut(tween(110))
            },
            label = "page"
        ) { key ->
            when (key) {
                "history"      -> StepHistoryScreen(onBack = { showStepHistory = false })
                Tab.STEPS.name -> StepTrackerScreen(onHistory = { showStepHistory = true })
                else           -> SettingsScreen(ctx)
            }
        }

        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(cs.surface).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(cs.outlineVariant))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NAV_ITEMS.forEach { item ->
                    val isSel = !showStepHistory && selectedTab == item.tab
                    BottomNavItem(item, isSel, cs.onSurfaceVariant) {
                        showStepHistory = false
                        selectedTab = item.tab
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(item: NavItem, selected: Boolean, muted: Color, onClick: () -> Unit) {
    val bgColor   by animateColorAsState(if (selected) item.color.copy(.12f) else Color.Transparent, tween(220), label = "bg")
    val iconColor by animateColorAsState(if (selected) item.color else muted, tween(220), label = "ic")
    val iconScale by animateFloatAsState(if (selected) 1f else 0.94f, tween(220), label = "sc")
    val dotAlpha  by animateFloatAsState(if (selected) 1f else 0f, tween(200), label = "dot")

    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .feelClick(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            item.icon,
            contentDescription = item.label,
            tint = iconColor,
            modifier = Modifier.size(22.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
        )
        Spacer(Modifier.height(3.dp))
        Text(
            item.label, fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = iconColor
        )
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier.size(4.dp).clip(CircleShape)
                .background(item.color.copy(alpha = dotAlpha))
        )
    }
}
