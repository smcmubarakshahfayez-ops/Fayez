package com.example

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScreenRecordService : Service() {

    companion object {
        private const val TAG = "ScreenRecordService"
        private const val CHANNEL_ID = "ScreenRecordChannel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "com.example.action.START"
        const val ACTION_STOP = "com.example.action.STOP"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_USE_AUDIO = "extra_use_audio"
        const val EXTRA_QUALITY = "extra_quality" // "high", "medium", "low"

        private val _isRecording = MutableStateFlow(false)
        val isRecording = _isRecording.asStateFlow()

        private val _durationSeconds = MutableStateFlow(0L)
        val durationSeconds = _durationSeconds.asStateFlow()

        private val _currentFile = MutableStateFlow<File?>(null)
        val currentFile = _currentFile.asStateFlow()
    }

    private var mediaProjectionManager: MediaProjectionManager? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null

    private var durationJob: Job? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())

    override fun onCreate() {
        super.onCreate()
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY

        when (intent.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData = intent.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
                val useAudio = intent.getBooleanExtra(EXTRA_USE_AUDIO, false)
                val quality = intent.getStringExtra(EXTRA_QUALITY) ?: "high"

                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    startRecording(resultCode, resultData, useAudio, quality)
                } else {
                    Log.e(TAG, "Invalid result code or data, stopping service")
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                stopRecording()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startRecording(resultCode: Int, resultData: Intent, useAudio: Boolean, quality: String) {
        if (_isRecording.value) {
            Log.w(TAG, "Already recording, ignoring start request")
            return
        }

        createNotificationChannel()
        val notification = buildNotification(0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val density = metrics.densityDpi

        // Enforce even dimensions for H264 encoding support on all devices
        val videoWidth = (screenWidth / 2) * 2
        val videoHeight = (screenHeight / 2) * 2

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val outputDir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }
        val outputFile = File(outputDir, "Recording_$timestamp.mp4")
        _currentFile.value = outputFile

        try {
            setupMediaRecorder(outputFile, videoWidth, videoHeight, useAudio, quality)
            mediaRecorder?.prepare()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaRecorder", e)
            Toast.makeText(this, "خطا در آماده‌سازی ضبط‌کننده", Toast.LENGTH_SHORT).show()
            stopSelf()
            return
        }

        try {
            mediaProjection = mediaProjectionManager?.getMediaProjection(resultCode, resultData)
            if (mediaProjection == null) {
                Log.e(TAG, "MediaProjection is null")
                Toast.makeText(this, "خطا در دریافت مجوز ضبط صفحه", Toast.LENGTH_SHORT).show()
                stopSelf()
                return
            }

            // Define custom callback to handle projection stop
            mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    super.onStop()
                    Log.d(TAG, "MediaProjection onStop called")
                    stopRecording()
                    stopSelf()
                }
            }, Handler(Looper.getMainLooper()))

            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "ScreenCapture",
                videoWidth,
                videoHeight,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mediaRecorder?.surface,
                null,
                null
            )

            mediaRecorder?.start()
            _isRecording.value = true
            startTimer()
            Log.d(TAG, "Recording started successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording flow", e)
            Toast.makeText(this, "خطا در شروع ضبط صفحه نمایش", Toast.LENGTH_SHORT).show()
            stopRecording()
            stopSelf()
        }
    }

    private fun setupMediaRecorder(outputFile: File, width: Int, height: Int, useAudio: Boolean, quality: String) {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(applicationContext)
        } else {
            MediaRecorder()
        }

        if (useAudio) {
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        }
        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setOutputFile(outputFile.absolutePath)

        // Adjust bitrate and resolution based on quality profile
        val bitRate = when (quality) {
            "low" -> 1_500_000 // 1.5 Mbps
            "medium" -> 3_000_000 // 3 Mbps
            else -> 6_000_000 // 6 Mbps (High)
        }
        val frameRate = when (quality) {
            "low" -> 20
            "medium" -> 24
            else -> 30
        }

        recorder.setVideoSize(width, height)
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
        if (useAudio) {
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioSamplingRate(44100)
        }
        recorder.setVideoEncodingBitRate(bitRate)
        recorder.setVideoFrameRate(frameRate)

        mediaRecorder = recorder
    }

    private fun startTimer() {
        durationJob?.cancel()
        _durationSeconds.value = 0
        durationJob = serviceScope.launch {
            while (_isRecording.value) {
                delay(1000)
                _durationSeconds.value += 1
                updateNotification(_durationSeconds.value)
            }
        }
    }

    private fun updateNotification(seconds: Long) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, buildNotification(seconds))
    }

    private fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) {
            String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", m, s)
        }
    }

    private fun buildNotification(seconds: Long): Notification {
        val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Clicking the notification opens the MainActivity
        val activityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val activityPendingIntent = PendingIntent.getActivity(
            this,
            1,
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val durationStr = formatDuration(seconds)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ضبط صفحه فعال است")
            .setContentText("مدت زمان ضبط: $durationStr")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(activityPendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "توقف", stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "خدمات ضبط صفحه نمایش",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "نمایش نوتیفیکیشن وضعیت و دکمه‌های کنترلی ضبط صفحه نمایش"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopRecording() {
        if (!_isRecording.value) return
        Log.d(TAG, "Stopping recording process")

        durationJob?.cancel()
        _isRecording.value = false

        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping MediaRecorder", e)
        } finally {
            mediaRecorder?.release()
            mediaRecorder = null
        }

        try {
            virtualDisplay?.release()
            virtualDisplay = null
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing VirtualDisplay", e)
        }

        try {
            mediaProjection?.stop()
            mediaProjection = null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping MediaProjection", e)
        }

        Log.d(TAG, "Recording stopped. File saved to: ${_currentFile.value?.absolutePath}")
        _durationSeconds.value = 0
    }

    override fun onDestroy() {
        stopRecording()
        super.onDestroy()
    }
}
