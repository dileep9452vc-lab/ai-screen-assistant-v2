package com.aiscreen.assistant.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aiscreen.assistant.AssistantApp
import com.aiscreen.assistant.MainActivity
import com.aiscreen.assistant.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ScreenCaptureService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null
    private var handlerThread: HandlerThread? = null
    private var bgHandler: Handler? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private val frameComparator = FrameComparator()

    @Volatile
    private var currentIntervalMs: Long = 1_200L
    @Volatile
    private var currentDiffThreshold: Float = 4.0f
    private var lastNotificationTitle: String = "AI Screen Assistant active"
    private var lastNotificationText: String = "Monitoring screen in background."

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopCaptureAndSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaptureAndSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_OVERLAY -> {
                val nextVisible = !FrameBus.isOverlayVisible
                FrameBus.requestOverlayVisibility(nextVisible)
                refreshNotification(lastNotificationTitle, lastNotificationText, nextVisible)
                return START_NOT_STICKY
            }
            ACTION_UPDATE_INTERVAL -> {
                currentIntervalMs = intent.getLongExtra(EXTRA_INTERVAL_MS, currentIntervalMs).coerceIn(800L, 10_000L)
                return START_NOT_STICKY
            }
            ACTION_UPDATE_NOTIFICATION -> {
                val title = intent.getStringExtra(EXTRA_NOTIFICATION_TITLE) ?: lastNotificationTitle
                val text = intent.getStringExtra(EXTRA_NOTIFICATION_TEXT) ?: lastNotificationText
                val overlayVisible = intent.getBooleanExtra(EXTRA_OVERLAY_VISIBLE, FrameBus.isOverlayVisible)
                lastNotificationTitle = title
                lastNotificationText = text
                if (FrameBus.isCapturing) {
                    refreshNotification(title, text, overlayVisible)
                }
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                currentIntervalMs = intent.getLongExtra(EXTRA_INTERVAL_MS, 1_200L).coerceIn(800L, 10_000L)
                currentDiffThreshold = intent.getFloatExtra(EXTRA_DIFF_THRESHOLD, 4.0f)

                if (resultCode != Activity.RESULT_OK || resultData == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }

                startForegroundWithNotification()
                initProjection(resultCode, resultData)
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, text: String, overlayVisible: Boolean): Notification {
        val stopIntent = PendingIntent.getService(
            this, 0,
            Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleOverlayIntent = PendingIntent.getService(
            this, 2,
            Intent(this, ScreenCaptureService::class.java).apply { action = ACTION_TOGGLE_OVERLAY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openIntent = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleLabel = if (overlayVisible) "Hide Overlay" else "Show Overlay"

        return NotificationCompat.Builder(this, AssistantApp.CAPTURE_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_assistant)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, toggleLabel, toggleOverlayIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification(
            lastNotificationTitle,
            lastNotificationText,
            FrameBus.isOverlayVisible
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun refreshNotification(title: String, text: String, overlayVisible: Boolean) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(title, text, overlayVisible))
    }

    private fun initProjection(resultCode: Int, resultData: Intent) {
        releaseProjectionResources()
        handlerThread = HandlerThread("ScreenCaptureThread").apply { start() }
        bgHandler = Handler(handlerThread!!.looper)

        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = manager.getMediaProjection(resultCode, resultData) ?: run {
            stopCaptureAndSelf()
            return
        }
        mediaProjection = projection
        projection.registerCallback(projectionCallback, bgHandler)
        recreateVirtualDisplay()
        FrameBus.setCapturing(true)

        captureJob?.cancel()
        captureJob = serviceScope.launch {
            // Grab first frame quickly after start
            delay(350L)
            while (isActive) {
                processLatestFrame(currentDiffThreshold)
                delay(currentIntervalMs)
            }
        }
    }

    private fun recreateVirtualDisplay() {
        virtualDisplay?.release()
        imageReader?.close()

        val metrics = resources.displayMetrics
        // Cap capture width near 720px so ML Kit OCR stays crisp while running fast with low RAM
        val scale = (720f / metrics.widthPixels.coerceAtLeast(1)).coerceAtMost(0.65f)
        val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(360)
        val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(640)
        val density = metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "AIScreenCapture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            bgHandler
        )
        frameComparator.reset()
    }

    private fun processLatestFrame(diffThreshold: Float) {
        val image = imageReader?.acquireLatestImage() ?: return
        try {
            val plane = image.planes[0]
            val rowPadding = plane.rowStride - plane.pixelStride * image.width
            val bitmap = Bitmap.createBitmap(
                image.width + rowPadding / plane.pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            bitmap.copyPixelsFromBuffer(plane.buffer)
            val cropped = Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
            bitmap.recycle()

            val diffPct = frameComparator.computeDiffPercent(cropped)
            if (diffPct >= diffThreshold) {
                FrameBus.emitFrame(cropped)
            } else {
                cropped.recycle()
            }
        } finally {
            image.close()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (mediaProjection != null) {
            recreateVirtualDisplay()
        }
    }

    private fun releaseProjectionResources() {
        captureJob?.cancel()
        captureJob = null
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
        handlerThread?.quitSafely()
        handlerThread = null
    }

    private fun stopCaptureAndSelf() {
        FrameBus.setCapturing(false)
        releaseProjectionResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        FrameBus.setCapturing(false)
        releaseProjectionResources()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.aiscreen.assistant.action.START_CAPTURE"
        const val ACTION_STOP = "com.aiscreen.assistant.action.STOP_CAPTURE"
        const val ACTION_TOGGLE_OVERLAY = "com.aiscreen.assistant.action.TOGGLE_OVERLAY"
        const val ACTION_UPDATE_INTERVAL = "com.aiscreen.assistant.action.UPDATE_INTERVAL"
        const val ACTION_UPDATE_NOTIFICATION = "com.aiscreen.assistant.action.UPDATE_NOTIFICATION"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_INTERVAL_MS = "interval_ms"
        const val EXTRA_DIFF_THRESHOLD = "diff_threshold"
        const val EXTRA_NOTIFICATION_TITLE = "notification_title"
        const val EXTRA_NOTIFICATION_TEXT = "notification_text"
        const val EXTRA_OVERLAY_VISIBLE = "overlay_visible"
        private const val NOTIFICATION_ID = 4201
    }
}

object FrameBus {
    @Volatile
    var isCapturing: Boolean = false
        private set

    @Volatile
    var isOverlayVisible: Boolean = true
        private set

    private var frameListener: ((Bitmap) -> Unit)? = null
    private var captureStateListener: ((Boolean) -> Unit)? = null
    private var overlayStateListener: ((Boolean) -> Unit)? = null
    private var overlayToggleRequestListener: ((Boolean) -> Unit)? = null

    fun setListener(cb: ((Bitmap) -> Unit)?) { frameListener = cb }
    fun setCaptureStateListener(cb: ((Boolean) -> Unit)?) { captureStateListener = cb }
    fun setOverlayStateListener(cb: ((Boolean) -> Unit)?) { overlayStateListener = cb }
    fun setOverlayToggleRequestListener(cb: ((Boolean) -> Unit)?) { overlayToggleRequestListener = cb }

    fun emitFrame(bitmap: Bitmap) { frameListener?.invoke(bitmap) }

    fun setCapturing(capturing: Boolean) {
        isCapturing = capturing
        captureStateListener?.invoke(capturing)
    }

    fun setOverlayVisible(visible: Boolean) {
        isOverlayVisible = visible
        overlayStateListener?.invoke(visible)
    }

    fun requestOverlayVisibility(visible: Boolean) {
        isOverlayVisible = visible
        overlayToggleRequestListener?.invoke(visible)
        overlayStateListener?.invoke(visible)
    }
}