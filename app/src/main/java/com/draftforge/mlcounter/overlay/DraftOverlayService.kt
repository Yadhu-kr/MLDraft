package com.draftforge.mlcounter.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.draftforge.mlcounter.DraftForgeApplication
import com.draftforge.mlcounter.MainActivity
import com.draftforge.mlcounter.R
import com.draftforge.mlcounter.data.model.DraftState
import com.draftforge.mlcounter.data.model.MlbbDatabase
import com.draftforge.mlcounter.data.model.UserProfile
import com.draftforge.mlcounter.domain.CounterItemEngine
import com.draftforge.mlcounter.domain.DraftRecommendationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DraftOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var capturer: DraftScreenCapturer? = null
    private var windowManager: OverlayWindowManager? = null
    private var autoScanJob: Job? = null

    private var database: MlbbDatabase? = null
    private var userProfile: UserProfile = UserProfile()
    private val signatures = mutableMapOf<Int, HeroSignature>()
    private var signaturesLoaded = false

    private val detectedEnemyIds = MutableList<Int?>(5) { null }
    private var autoScanEnabled = false
    private var statusText = "Ready — tap Scan"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, -1) ?: -1
        @Suppress("DEPRECATION")
        val dataIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        // Android 14/15 requirement: startForeground with MEDIA_PROJECTION type BEFORE getMediaProjection().
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (resultCode != android.app.Activity.RESULT_OK || dataIntent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = mpm.getMediaProjection(resultCode, dataIntent)
        if (projection == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        capturer?.release()
        capturer = DraftScreenCapturer(this, projection) {
            scope.launch { stopSelf() }
        }

        if (windowManager == null) {
            windowManager = OverlayWindowManager(
                context = this,
                onScanNow = { scope.launch { performScan() } },
                onToggleAutoScan = { toggleAutoScan() },
                onStopService = { stopSelf() },
                onCycleEnemySlot = { slotIdx ->
                    detectedEnemyIds[slotIdx] = null
                    updateHud()
                }
            )
        }
        windowManager?.show()
        _isRunning.value = true

        scope.launch {
            val container = (application as DraftForgeApplication).container
            database = container.mlbbRepository.database.value ?: container.mlbbRepository.loadInitial()
            userProfile = container.preferencesRepository.userProfile.first()
            statusText = "Indexing hero portraits..."
            updateHud()
            loadHeroSignatures()
            statusText = if (signatures.isNotEmpty()) {
                "Ready (${signatures.size} icons indexed)"
            } else {
                "Ready (online icons unavailable)"
            }
            updateHud()
        }

        // Observe preference changes (side/calibration/mastery)
        scope.launch {
            val container = (application as DraftForgeApplication).container
            container.preferencesRepository.userProfile.collect { profile ->
                userProfile = profile
                updateHud()
            }
        }

        return START_NOT_STICKY
    }

    private suspend fun loadHeroSignatures() = withContext(Dispatchers.IO) {
        if (signaturesLoaded) return@withContext
        val db = database ?: return@withContext
        val imageLoader = ImageLoader(this@DraftOverlayService)

        for (hero in db.heroes) {
            val url = hero.headUrl
            if (url.isBlank()) continue
            runCatching {
                val request = ImageRequest.Builder(this@DraftOverlayService)
                    .data(url)
                    .size(64, 64)
                    .allowHardware(false) // Required so Bitmap.getPixels() never throws.
                    .build()
                val res = imageLoader.execute(request)
                if (res is SuccessResult) {
                    val bmp = (res.drawable as? BitmapDrawable)?.bitmap
                    if (bmp != null) {
                        val scaled = if (bmp.width != 64 || bmp.height != 64) {
                            Bitmap.createScaledBitmap(bmp, 64, 64, true)
                        } else {
                            bmp
                        }
                        val px = IntArray(scaled.width * scaled.height)
                        scaled.getPixels(px, 0, scaled.width, 0, 0, scaled.width, scaled.height)
                        signatures[hero.id] = HeroIconMatcher.extractSignature(px, scaled.width, scaled.height)
                        if (scaled !== bmp) scaled.recycle()
                    }
                }
            }
        }
        signaturesLoaded = signatures.isNotEmpty()
    }

    private suspend fun performScan() {
        val cap = capturer ?: return
        val db = database ?: return

        if (!signaturesLoaded) {
            loadHeroSignatures()
        }

        statusText = "Scanning draft slots..."
        updateHud()

        val slotSigs = withContext(Dispatchers.Default) {
            cap.captureEnemySlotSignatures(
                calibration = userProfile.overlayCalibration,
                side = userProfile.draftSide
            )
        }

        if (slotSigs == null) {
            statusText = "Waiting for screen frame..."
            updateHud()
            return
        }

        var matched = 0
        slotSigs.forEachIndexed { idx, sig ->
            val match = HeroIconMatcher.match(sig, signatures, minConfidence = 0.72f)
            if (match != null && db.heroesById.containsKey(match.heroId)) {
                detectedEnemyIds[idx] = match.heroId
                matched++
            }
        }
        statusText = "Matched $matched/5 slots"
        updateHud()
    }

    private fun toggleAutoScan() {
        autoScanEnabled = !autoScanEnabled
        if (autoScanEnabled) {
            autoScanJob?.cancel()
            autoScanJob = scope.launch {
                while (autoScanEnabled) {
                    performScan()
                    delay(2500L)
                }
            }
        } else {
            autoScanJob?.cancel()
            autoScanJob = null
        }
        updateHud()
    }

    private fun updateHud() {
        val db = database ?: return
        val enemies = detectedEnemyIds.map { it?.let { id -> db.heroesById[id] } }
        val draftState = DraftState(enemyIds = detectedEnemyIds.toList())
        val analysis = DraftRecommendationEngine.recommendPicks(
            database = db,
            draftState = draftState,
            userProfile = userProfile,
            limit = 3
        )
        val items = CounterItemEngine.recommendItems(
            database = db,
            enemyHeroIds = detectedEnemyIds.filterNotNull()
        ).take(3)

        windowManager?.render(
            OverlayHudState(
                detectedEnemies = enemies,
                topCounters = analysis.recommendations,
                topItems = items,
                autoScanEnabled = autoScanEnabled,
                statusText = statusText
            )
        )
    }

    override fun onDestroy() {
        _isRunning.value = false
        autoScanJob?.cancel()
        windowManager?.hide()
        windowManager = null
        capturer?.release()
        capturer = null
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DraftOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "Stop Overlay", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "draftforge_overlay_channel"
        const val NOTIFICATION_ID = 4102
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val ACTION_STOP = "com.draftforge.mlcounter.ACTION_STOP_OVERLAY"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, DraftOverlayService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, DraftOverlayService::class.java))
        }
    }
}
