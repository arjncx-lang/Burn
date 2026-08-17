package com.example.bulk.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object SectionState {
    var usePlayPauseButtons by mutableStateOf(false)
    var dailyGoal           by mutableIntStateOf(10_000)

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE)
        usePlayPauseButtons = p.getBoolean("use_play_pause", false)
        dailyGoal           = p.getInt("daily_goal",         10_000)
        AppThemeState.isDarkMode = p.getBoolean("dark_mode", false)
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("use_play_pause", usePlayPauseButtons)
            .putInt("daily_goal",         dailyGoal)
            .putBoolean("dark_mode",      AppThemeState.isDarkMode)
            .apply()
    }
}
