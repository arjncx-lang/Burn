package com.example.bulk.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.bulk.data.StepFilterConfig

object SectionState {
    var usePlayPauseButtons    by mutableStateOf(false)
    var dailyGoal              by mutableIntStateOf(10_000)
    var fakeStepsEnabled       by mutableStateOf(false)
    var fakeStartSteps         by mutableIntStateOf(StepFilterConfig.DEFAULT_START_STEPS)
    var fakeEndSteps           by mutableIntStateOf(StepFilterConfig.DEFAULT_END_STEPS)
    var fakeExtraSteps         by mutableIntStateOf(StepFilterConfig.DEFAULT_EXTRA_STEPS)
    var hiddenStepMenuUnlocked by mutableStateOf(false)

    fun currentFilterConfig(): StepFilterConfig = StepFilterConfig(
        enabled = fakeStepsEnabled,
        startSteps = fakeStartSteps,
        endSteps = fakeEndSteps,
        extraStepsPerCount = fakeExtraSteps
    )

    /** Reads directly from SharedPreferences so background services stay accurate after reboot. */
    fun readFilterConfig(ctx: Context): StepFilterConfig {
        val p = ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE)
        return StepFilterConfig(
            enabled = p.getBoolean("fake_steps_enabled", false),
            startSteps = p.getInt("fake_start_steps", StepFilterConfig.DEFAULT_START_STEPS),
            endSteps = p.getInt("fake_end_steps", StepFilterConfig.DEFAULT_END_STEPS),
            extraStepsPerCount = p.getInt("fake_extra_steps", StepFilterConfig.DEFAULT_EXTRA_STEPS)
        )
    }

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE)
        usePlayPauseButtons    = p.getBoolean("use_play_pause", false)
        dailyGoal              = p.getInt("daily_goal",         10_000)
        fakeStepsEnabled       = p.getBoolean("fake_steps_enabled", false)
        fakeStartSteps         = p.getInt("fake_start_steps",   StepFilterConfig.DEFAULT_START_STEPS)
        fakeEndSteps           = p.getInt("fake_end_steps",     StepFilterConfig.DEFAULT_END_STEPS)
        fakeExtraSteps         = p.getInt("fake_extra_steps",   StepFilterConfig.DEFAULT_EXTRA_STEPS)
        hiddenStepMenuUnlocked = p.getBoolean("hidden_step_menu_unlocked", false)
        AppThemeState.isDarkMode = p.getBoolean("dark_mode", false)
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences("bulk_prefs", Context.MODE_PRIVATE).edit()
            .putBoolean("use_play_pause",            usePlayPauseButtons)
            .putInt("daily_goal",                    dailyGoal)
            .putBoolean("dark_mode",                 AppThemeState.isDarkMode)
            .putBoolean("fake_steps_enabled",        fakeStepsEnabled)
            .putInt("fake_start_steps",              fakeStartSteps)
            .putInt("fake_end_steps",                fakeEndSteps)
            .putInt("fake_extra_steps",              fakeExtraSteps)
            .putBoolean("hidden_step_menu_unlocked", hiddenStepMenuUnlocked)
            .apply()
    }
}
