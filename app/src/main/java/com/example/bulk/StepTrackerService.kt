package com.example.bulk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.bulk.data.AccelStepDetector
import com.example.bulk.data.StepEntry
import com.example.bulk.data.StepRepository
import com.example.bulk.data.distanceKm
import com.example.bulk.data.distanceMeters
import com.example.bulk.data.isCounterReset
import com.example.bulk.data.isCounterSpike
import com.example.bulk.data.isPlausibleCounterRaw
import com.example.bulk.ui.theme.SectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class StepTrackerService : Service(), SensorEventListener {

    companion object {
        const val CHANNEL_ID = "step_tracker_v3"
        const val NOTIF_ID = 42
        const val ACTION_PAUSE = "com.example.bulk.PAUSE"
        const val ACTION_STOP = "com.example.bulk.STOP"

        private val _steps = MutableStateFlow(0)
        val steps = _steps.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _isPaused = MutableStateFlow(false)
        val isPaused = _isPaused.asStateFlow()

        private val _accActiveMs = MutableStateFlow(0L)
        val accActiveMs = _accActiveMs.asStateFlow()

        private val _segStartMs = MutableStateFlow(0L)
        val segStartMs = _segStartMs.asStateFlow()

        private val _hasSensor = MutableStateFlow(true)
        val hasSensor = _hasSensor.asStateFlow()
    }

    private val prefs get() = SessionStore.prefs(this)

    private var sensorManager: SensorManager? = null
    private var activeSensor: Sensor? = null
    private var usingDetector = false
    private var usingAccel = false
    private var needsWakeLock = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastPersistMs = 0L
    private var screenOn = true

    private var sessionBaseline = -1L
    private var lastRaw = -1L
    private var pauseOffset = 0
    private var todayBase = 0
    private var sessionSensorSteps = 0
    private var todayKey = ""
    private var lastDayCheckMs = 0L

    private val accel = AccelStepDetector()
    private var sensorThread: HandlerThread? = null
    private var sensorHandler: Handler? = null
    private var screenReceiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val on = intent?.action != Intent.ACTION_SCREEN_OFF
            if (on == screenOn) return
            screenOn = on
            if (_isRunning.value && !_isPaused.value) reregisterSensor()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        ensureForeground()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        activeSensor = chooseSensor()
        _hasSensor.value = activeSensor != null
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        screenOn = pm.isInteractive
        registerScreenReceiver()
    }

    /**
     * 1. Wake-up step counter
     * 2. Wake-up step detector
     * 3. Non-wake counter / detector (needs CPU)
     * 4. Accelerometer (needs CPU) — phones with no step chip
     */
    private fun chooseSensor(): Sensor? {
        val sm = sensorManager ?: return null
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER, true)?.let {
            usingDetector = false; usingAccel = false; needsWakeLock = false; return it
        }
        sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR, true)?.let {
            usingDetector = true; usingAccel = false; needsWakeLock = false; return it
        }
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            usingDetector = false; usingAccel = false; needsWakeLock = true; return it
        }
        sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)?.let {
            usingDetector = true; usingAccel = false; needsWakeLock = true; return it
        }
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            usingDetector = false; usingAccel = true; needsWakeLock = true; return it
        }
        return null
    }

    private fun ensureSensorThread(): Handler? {
        if (sensorHandler != null) return sensorHandler
        sensorThread = HandlerThread("burn-sensor", Process.THREAD_PRIORITY_MORE_FAVORABLE).also { it.start() }
        sensorHandler = Handler(sensorThread!!.looper)
        return sensorHandler
    }

    private fun registerSensor() {
        val sensor = activeSensor ?: return
        val handler = ensureSensorThread()
        val delay = when {
            usingAccel && screenOn -> SensorManager.SENSOR_DELAY_UI
            else -> SensorManager.SENSOR_DELAY_NORMAL
        }
        // Live UI wants ~1s. Screen off: let the hub batch up to 60s.
        val maxLatencyUs = when {
            usingAccel -> 0
            screenOn -> 1_000_000
            else -> 60_000_000
        }
        if (maxLatencyUs > 0) {
            sensorManager?.registerListener(this, sensor, delay, maxLatencyUs, handler)
        } else {
            sensorManager?.registerListener(this, sensor, delay, handler)
        }
    }

    private fun reregisterSensor() {
        unregisterSensor()
        registerSensor()
    }

    private fun unregisterSensor() {
        sensorManager?.unregisterListener(this)
    }

    private fun registerScreenReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        screenReceiverRegistered = true
    }

    private fun unregisterScreenReceiver() {
        if (!screenReceiverRegistered) return
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) { }
        screenReceiverRegistered = false
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForeground()
        when {
            intent == null -> restoreOrStart()
            intent.action == ACTION_PAUSE -> togglePause()
            intent.action == ACTION_STOP -> stopSession()
            else -> startSession()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (_isRunning.value) {
            saveState(sync = true)
            StepTrackerKeepAlive.scheduleQuickRestart(this)
        }
    }

    override fun onDestroy() {
        unregisterScreenReceiver()
        unregisterSensor()
        releaseWakeLock()
        sensorThread?.quitSafely()
        sensorThread = null
        sensorHandler = null
        if (_isRunning.value) saveState(sync = true)
        super.onDestroy()
    }

    private fun startSession() {
        if (_isRunning.value) return
        if (prefs.getBoolean("isRunning", false)) {
            restoreSession(); return
        }
        val repo = StepRepository(this)
        todayKey = repo.todayKey()
        todayBase = repo.todayTotal()
        sessionBaseline = -1L
        lastRaw = -1L
        pauseOffset = 0
        sessionSensorSteps = 0
        accel.reset()
        _steps.value = todayBase
        _isRunning.value = true
        _isPaused.value = false
        _accActiveMs.value = 0L
        _segStartMs.value = SystemClock.elapsedRealtime()
        saveState(sync = true)
        acquireWakeLock()
        registerSensor()
        StepTrackerKeepAlive.scheduleHeartbeat(this)
        updateNotification()
    }

    private fun restoreOrStart() {
        if (prefs.getBoolean("isRunning", false)) restoreSession()
        else stopSelf()
    }

    private fun restoreSession() {
        todayKey = prefs.getString("todayKey", "") ?: ""
        todayBase = prefs.getInt("todayBase", 0)
        sessionSensorSteps = prefs.getInt("sessionSensorSteps", 0)
        sessionBaseline = -1L
        lastRaw = -1L
        pauseOffset = sessionSensorSteps
        accel.reset()
        _steps.value = prefs.getInt("steps", 0)
        _isRunning.value = true
        _isPaused.value = prefs.getBoolean("isPaused", false)
        _accActiveMs.value = prefs.getLong("accActiveMs", 0L)
        _segStartMs.value = if (!_isPaused.value) SystemClock.elapsedRealtime() else 0L
        rolloverIfNeeded()
        if (!_isPaused.value) acquireWakeLock()
        registerSensor()
        StepTrackerKeepAlive.scheduleHeartbeat(this)
        updateNotification()
    }

    private fun togglePause() {
        if (!_isRunning.value) return
        if (!_isPaused.value) {
            if (_segStartMs.value > 0L) {
                _accActiveMs.value += SystemClock.elapsedRealtime() - _segStartMs.value
                _segStartMs.value = 0L
            }
            _isPaused.value = true
            unregisterSensor()
            releaseWakeLock()
        } else {
            pauseOffset = sessionSensorSteps
            sessionBaseline = -1L
            lastRaw = -1L
            accel.reset()
            _segStartMs.value = SystemClock.elapsedRealtime()
            _isPaused.value = false
            registerSensor()
            acquireWakeLock()
        }
        saveState(sync = true)
        updateNotification()
    }

    private fun stopSession() {
        val finalMs = if (_segStartMs.value > 0L)
            _accActiveMs.value + SystemClock.elapsedRealtime() - _segStartMs.value
        else _accActiveMs.value
        if (sessionSensorSteps > 0) {
            StepRepository(this).addEntry(
                StepEntry(
                    id = System.currentTimeMillis(),
                    dateKey = todayKey.ifEmpty { StepRepository(this).todayKey() },
                    steps = sessionSensorSteps,
                    distanceMeters = distanceMeters(sessionSensorSteps, SectionState.heightCm),
                    durationMs = finalMs,
                    source = if (usingAccel) "accel" else "sensor"
                )
            )
        }
        unregisterSensor()
        releaseWakeLock()
        _isRunning.value = false
        _isPaused.value = false
        _steps.value = 0
        _accActiveMs.value = 0L
        _segStartMs.value = 0L
        sessionBaseline = -1L
        lastRaw = -1L
        pauseOffset = 0
        sessionSensorSteps = 0
        todayBase = 0
        prefs.edit().clear().commit()
        StepTrackerKeepAlive.cancelHeartbeat(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun rolloverIfNeeded() {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (todayKey.isNotEmpty() && nowElapsed - lastDayCheckMs < 30_000L) return
        lastDayCheckMs = nowElapsed
        val nowKey = StepRepository(this).todayKey()
        if (todayKey.isEmpty() || todayKey == nowKey) {
            if (todayKey.isEmpty()) todayKey = nowKey
            return
        }
        if (sessionSensorSteps > 0) {
            val finalMs = if (_segStartMs.value > 0L)
                _accActiveMs.value + SystemClock.elapsedRealtime() - _segStartMs.value
            else _accActiveMs.value
            StepRepository(this).addEntry(
                StepEntry(
                    id = System.currentTimeMillis(),
                    dateKey = todayKey,
                    steps = sessionSensorSteps,
                    distanceMeters = distanceMeters(sessionSensorSteps, SectionState.heightCm),
                    durationMs = finalMs,
                    source = if (usingAccel) "accel" else "sensor"
                )
            )
        }
        todayKey = nowKey
        todayBase = StepRepository(this).todayTotal()
        sessionSensorSteps = 0
        pauseOffset = 0
        sessionBaseline = -1L
        lastRaw = -1L
        _accActiveMs.value = 0L
        _segStartMs.value = if (!_isPaused.value) SystemClock.elapsedRealtime() else 0L
        _steps.value = todayBase
        accel.reset()
        saveState(sync = true)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!_isRunning.value || _isPaused.value) return
        rolloverIfNeeded()
        when {
            usingAccel -> {
                if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val added = accel.onSample(
                    event.values[0], event.values[1], event.values[2],
                    event.timestamp / 1_000_000L
                )
                if (added > 0) {
                    sessionSensorSteps += added
                    _steps.value = todayBase + sessionSensorSteps
                    throttledPersist()
                }
            }
            usingDetector -> {
                if (event.sensor.type != Sensor.TYPE_STEP_DETECTOR) return
                sessionSensorSteps++
                _steps.value = todayBase + sessionSensorSteps
                throttledPersist()
            }
            else -> {
                if (event.sensor.type != Sensor.TYPE_STEP_COUNTER) return
                applyStepCounter(event.values[0].toLong())
            }
        }
    }

    private fun applyStepCounter(raw: Long) {
        if (!isPlausibleCounterRaw(raw)) return
        if (sessionBaseline < 0L) {
            sessionBaseline = raw
            lastRaw = raw
            return
        }
        if (isCounterReset(raw, lastRaw)) {
            pauseOffset = sessionSensorSteps
            sessionBaseline = raw
            lastRaw = raw
            return
        }
        val delta = raw - lastRaw
        lastRaw = raw
        if (isCounterSpike(delta)) {
            pauseOffset = sessionSensorSteps
            sessionBaseline = raw
            return
        }
        val newSession = (pauseOffset + (raw - sessionBaseline).toInt()).coerceAtLeast(0)
        if (newSession != sessionSensorSteps) {
            sessionSensorSteps = newSession
            _steps.value = todayBase + sessionSensorSteps
            throttledPersist()
        }
    }

    private fun throttledPersist() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPersistMs < 4_000L) return
        lastPersistMs = now
        saveState(sync = false)
        updateNotification()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun acquireWakeLock() {
        if (!needsWakeLock || wakeLock?.isHeld == true) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "burn:steps").also {
            it.setReferenceCounted(false)
            it.acquire(10 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
    }

    private fun saveState(sync: Boolean) {
        val ed = prefs.edit()
            .putBoolean("isRunning", _isRunning.value)
            .putBoolean("isPaused", _isPaused.value)
            .putInt("steps", _steps.value)
            .putInt("todayBase", todayBase)
            .putInt("sessionSensorSteps", sessionSensorSteps)
            .putLong("accActiveMs", _accActiveMs.value)
            .putString("todayKey", todayKey)
        if (sync) ed.commit() else ed.apply()
    }

    private fun ensureForeground() {
        val notif = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun buildNotification(): Notification {
        val n = _steps.value
        val paused = _isPaused.value
        val distKm = distanceKm(sessionSensorSteps, SectionState.heightCm)
        val openPi = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pausePi = PendingIntent.getService(
            this, 1,
            Intent(this, StepTrackerService::class.java).apply { action = ACTION_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 2,
            Intent(this, StepTrackerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val activeElapsedMs = _accActiveMs.value +
            (if (_segStartMs.value > 0L) SystemClock.elapsedRealtime() - _segStartMs.value else 0L)
        val title = when {
            !_isRunning.value -> "Burn"
            paused -> "Walk paused"
            else -> "Walking · $n steps today"
        }
        val goal = SectionState.dailyGoal.coerceAtLeast(1)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_directions)
            .setContentTitle(title)
            .setContentText("Session: $sessionSensorSteps steps · ${"%.2f".format(distKm)} km")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setProgress(goal, n.coerceIn(0, goal), false)
        if (_isRunning.value) {
            builder.addAction(0, if (paused) "Resume" else "Pause", pausePi)
            builder.addAction(0, "Stop & Save", stopPi)
        }
        if (_isRunning.value && !paused) {
            builder.setUsesChronometer(true)
                .setWhen(System.currentTimeMillis() - activeElapsedMs)
                .setShowWhen(true)
        } else {
            builder.setUsesChronometer(false).setShowWhen(false)
        }
        return builder.build()
    }

    private fun updateNotification() {
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIF_ID, buildNotification())
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val chan = NotificationChannel(
                CHANNEL_ID, "Walking", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active walk"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(chan)
        }
    }
}
