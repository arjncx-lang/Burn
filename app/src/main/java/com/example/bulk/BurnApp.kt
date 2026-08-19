package com.example.bulk

import android.app.Application
import com.example.bulk.ui.theme.SectionState

class BurnApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SectionState.load(this)
        StepTrackerKeepAlive.restoreIfNeeded(this)
    }
}
