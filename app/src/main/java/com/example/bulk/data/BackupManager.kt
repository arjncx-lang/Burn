package com.example.bulk.data

import android.content.Context
import android.net.Uri
import com.example.bulk.ui.theme.SectionState
import org.json.JSONArray
import org.json.JSONObject

/**
 * Full-app backup as a single JSON document.
 * Import always MERGES: entries are deduplicated by id, settings are overwritten.
 */
object BackupManager {

    fun export(ctx: Context, uri: Uri): Boolean = runCatching {
        val steps = JSONArray().apply {
            StepRepository(ctx).loadAll().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("date", e.dateKey); put("steps", e.steps)
                    put("dist", e.distanceMeters.toDouble()); put("dur", e.durationMs); put("src", e.source)
                })
            }
        }
        val root = JSONObject().apply {
            put("app", "bulk"); put("version", 2)
            put("exportedAt", System.currentTimeMillis())
            put("steps", steps)
            put("settings", JSONObject().apply {
                put("dailyGoal", SectionState.dailyGoal)
                put("fakeStepsEnabled", SectionState.fakeStepsEnabled)
                put("fakeStartSteps", SectionState.fakeStartSteps)
                put("fakeEndSteps", SectionState.fakeEndSteps)
                put("fakeExtraSteps", SectionState.fakeExtraSteps)
            })
        }
        ctx.contentResolver.openOutputStream(uri, "wt")?.use {
            it.write(root.toString(2).toByteArray())
        } != null
    }.getOrDefault(false)

    /** Returns steps added, or null if the file was invalid. */
    fun import(ctx: Context, uri: Uri): Int? = runCatching {
        val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: return null
        val root = JSONObject(raw)
        if (root.optString("app") != "bulk") return null

        val stepEntries = root.optJSONArray("steps")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StepEntry(o.getLong("id"), o.getString("date"), o.getInt("steps"),
                    o.optDouble("dist", 0.0).toFloat(), o.optLong("dur", 0L), o.optString("src", "sensor"))
            }
        } ?: emptyList()

        root.optJSONObject("settings")?.let { s ->
            s.optInt("dailyGoal", 0).takeIf { it >= 100 }?.let { SectionState.dailyGoal = it }
            if (s.has("fakeStepsEnabled")) {
                SectionState.fakeStepsEnabled = s.optBoolean("fakeStepsEnabled", false)
            }
            s.optInt("fakeStartSteps", -1).takeIf { it >= 0 }?.let { SectionState.fakeStartSteps = it }
            s.optInt("fakeEndSteps", -1).takeIf { it > SectionState.fakeStartSteps }?.let { SectionState.fakeEndSteps = it }
            s.optInt("fakeExtraSteps", -1).takeIf { it >= 1 }?.let { SectionState.fakeExtraSteps = it }
            SectionState.save(ctx)
        }

        StepRepository(ctx).merge(stepEntries)
    }.getOrNull()
}
