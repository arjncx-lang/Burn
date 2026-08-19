package com.example.bulk.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

object SectionState {
    var dailyGoal by mutableIntStateOf(10_000)
    /** 0 = not set, use default stride. */
    var heightCm by mutableIntStateOf(0)

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE)
        dailyGoal = p.getInt("daily_goal", 10_000)
        heightCm = p.getInt("height_cm", 0)
        AppThemeState.isDarkMode = p.getBoolean("dark_mode", false)
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE).edit()
            .putInt("daily_goal", dailyGoal)
            .putInt("height_cm", heightCm)
            .putBoolean("dark_mode", AppThemeState.isDarkMode)
            .apply()
    }
}
