package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ElegantOutline
import com.example.ui.theme.ElegantPrimary
import com.example.ui.theme.ElegantSecondary
import com.example.ui.theme.ElegantSurface
import com.example.ui.theme.ElegantSurfaceVariant
import com.example.ui.theme.ElegantTertiary
import com.example.ui.theme.ElegantTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val isRecordingState by ScreenRecordService.isRecording.collectAsState()
    val durationSeconds by ScreenRecordService.durationSeconds.collectAsState()

    var selectedTab by remember { mutableStateOf(0) }
    var useAudio by remember { mutableStateOf(false) }
    var selectedQuality by remember { mutableStateOf("high") } // "high", "medium", "low"
    var fileList by remember { mutableStateOf(emptyList<File>()) }

    var isShakeEnabled by remember { mutableStateOf(true) }
    var isCountdownEnabled by remember { mutableStateOf(true) }
    var countdownProgress by remember { mutableStateOf(-1) } // -1 = inactive, 3, 2, 1 = active

    val scope = rememberCoroutineScope()

    var videoToPlay by remember { mutableStateOf<File?>(null) }
    var fileToRename by remember { mutableStateOf<File?>(null) }
    var fileToDelete by remember { mutableStateOf<File?>(null) }

    // Loader helper to refresh local file listing
    fun refreshFiles() {
        val moviesDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        fileList = moviesDir?.listFiles { _, name -> name.endsWith(".mp4") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    LaunchedEffect(key1 = isRecordingState) {
        refreshFiles()
    }

    // Modern Launcher for MediaProjection Authorization Intent
    val projectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val startIntent = Intent(context, ScreenRecordService::class.java).apply {
                action = ScreenRecordService.ACTION_START
                putExtra(ScreenRecordService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenRecordService.EXTRA_RESULT_DATA, result.data)
                putExtra(ScreenRecordService.EXTRA_USE_AUDIO, useAudio)
                putExtra(ScreenRecordService.EXTRA_QUALITY, selectedQuality)
            }
            ContextCompat.startForegroundService(context, startIntent)
        } else {
            Toast.makeText(context, "مجوز ضبط صفحه اعطا نشد", Toast.LENGTH_SHORT).show()
        }
    }

    // Permissions Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val recordAudioGranted = permissions[Manifest.permission.RECORD_AUDIO] ?: false
        val postNotificationGranted = permissions[Manifest.permission.POST_NOTIFICATIONS] ?: true

        if (useAudio && !recordAudioGranted) {
            useAudio = false
            Toast.makeText(context, "مجوز میکروفون داده نشد. ضبط بدون صدا شروع می‌شود.", Toast.LENGTH_LONG).show()
        }

        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    fun startRecordingFlow() {
        val permissionsToRequest = mutableListOf<String>()
        if (useAudio && ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && 
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    fun stopRecordingFlow() {
        val stopIntent = Intent(context, ScreenRecordService::class.java).apply {
            action = ScreenRecordService.ACTION_STOP
        }
        context.startService(stopIntent)
    }

    fun triggerRecordingWithCountdown() {
        if (isRecordingState) {
            stopRecordingFlow()
        } else {
            if (isCountdownEnabled) {
                scope.launch {
                    countdownProgress = 3
                    PlayfulSoundSynthesizer.playRetroBeep()
                    delay(1000)
                    if (countdownProgress == 3) {
                        countdownProgress = 2
                        PlayfulSoundSynthesizer.playRetroBeep()
                    } else return@launch
                    delay(1000)
                    if (countdownProgress == 2) {
                        countdownProgress = 1
                        PlayfulSoundSynthesizer.playRetroBeep()
                    } else return@launch
                    delay(1000)
                    if (countdownProgress == 1) {
                        countdownProgress = 0
                        PlayfulSoundSynthesizer.playPowerUp()
                        startRecordingFlow()
                    }
                    countdownProgress = -1
                }
            } else {
                PlayfulSoundSynthesizer.playPowerUp()
                startRecordingFlow()
            }
        }
    }

    // Dynamic Sensor Shake Listener registration
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val accelerometer = remember { sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }

    DisposableEffect(isShakeEnabled, isRecordingState, countdownProgress) {
        if (!isShakeEnabled || accelerometer == null || countdownProgress >= 0) {
            return@DisposableEffect onDispose {}
        }

        val listener = object : SensorEventListener {
            private var lastUpdate: Long = 0
            private var last_x = 0f
            private var last_y = 0f
            private var last_z = 0f
            private val SHAKE_THRESHOLD = 950

            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val curTime = System.currentTimeMillis()
                if ((curTime - lastUpdate) > 300) {
                    val diffTime = curTime - lastUpdate
                    lastUpdate = curTime

                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]

                    val speed = Math.abs(x + y + z - last_x - last_y - last_z) / diffTime * 10000

                    if (speed > SHAKE_THRESHOLD) {
                        PlayfulSoundSynthesizer.playRetroBeep()
                        triggerRecordingWithCountdown()
                    }

                    last_x = x
                    last_y = y
                    last_z = z
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            Color(0xFF03020A)
        )
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Icon(
                                imageVector = if (isRecordingState) Icons.Filled.Videocam else Icons.Outlined.Videocam,
                                contentDescription = null,
                                tint = if (isRecordingState) ElegantTertiary else ElegantPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "ریمیکس شوخ فایز 🎧🔥",
                                style = TextStyle(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    textDirection = TextDirection.Rtl
                                )
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            modifier = Modifier.fillMaxSize()
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundBrush)
                    .padding(paddingValues)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Modern Tab Navigation (3 tabs)
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = ElegantPrimary
                            )
                        }
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("ضبط کننده 🎥", fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("افکت‌های صوتی 🎹", fontWeight = FontWeight.SemiBold) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { 
                                selectedTab = 2
                                refreshFiles()
                            },
                            text = { Text("ویدیوها (${fileList.size}) 📁", fontWeight = FontWeight.SemiBold) }
                        )
                    }

                    // Tab View Switcher
                    when (selectedTab) {
                        0 -> {
                            DashboardView(
                                isRecording = isRecordingState,
                                durationSeconds = durationSeconds,
                                useAudio = useAudio,
                                onUseAudioChange = { useAudio = it },
                                selectedQuality = selectedQuality,
                                onQualityChange = { selectedQuality = it },
                                onStartRecording = { triggerRecordingWithCountdown() },
                                onStopRecording = { stopRecordingFlow() },
                                isShakeEnabled = isShakeEnabled,
                                onShakeEnabledChange = { isShakeEnabled = it },
                                isCountdownEnabled = isCountdownEnabled,
                                onCountdownEnabledChange = { isCountdownEnabled = it }
                            )
                        }
                        1 -> {
                            SoundboardView()
                        }
                        else -> {
                            RecordingsListView(
                                files = fileList,
                                onPlay = { videoToPlay = it },
                                onShare = { shareVideo(context, it) },
                                onRename = { fileToRename = it },
                                onDelete = { fileToDelete = it },
                                onRefresh = { refreshFiles() }
                            )
                        }
                    }
                }

                // Smooth 3-Second Countdown Overlay overlaying everything
                if (countdownProgress > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xF505040F))
                            .clickable(enabled = false) {}, // eat clicks
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                ElegantSecondary.copy(alpha = 0.25f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                                    .border(2.dp, ElegantPrimary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = countdownProgress.toString(),
                                    style = TextStyle(
                                        fontSize = 80.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ElegantPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            val tipText = when (countdownProgress) {
                                3 -> "سه... آماده شو! 🤩🎧"
                                2 -> "دو... ژست خوشگل بگیر! 😉✨"
                                1 -> "یک... لبخند بزن! 😁🔥"
                                else -> "آماده حرکت!"
                            }

                            Text(
                                text = tipText,
                                style = TextStyle(
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                ),
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(32.dp))

                            Button(
                                onClick = { countdownProgress = -1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElegantTertiary
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("لغو ضبط ❌", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Playback Dialog Overlay
                videoToPlay?.let { file ->
                    VideoPlayerDialog(
                        file = file,
                        onDismiss = { videoToPlay = null }
                    )
                }

                // Rename Dialog Overlay
                fileToRename?.let { file ->
                    RenameDialog(
                        file = file,
                        onDismiss = { fileToRename = null },
                        onRename = { newName ->
                            val currentDir = file.parentFile
                            val newFile = File(currentDir, "$newName.mp4")
                            if (file.renameTo(newFile)) {
                                Toast.makeText(context, "فایل با موفقیت تغییر نام یافت", Toast.LENGTH_SHORT).show()
                                refreshFiles()
                            } else {
                                Toast.makeText(context, "خطا در تغییر نام فایل", Toast.LENGTH_SHORT).show()
                            }
                            fileToRename = null
                        }
                    )
                }

                // Delete Confirmation Dialog
                fileToDelete?.let { file ->
                    DeleteConfirmDialog(
                        file = file,
                        onDismiss = { fileToDelete = null },
                        onDelete = {
                            if (file.delete()) {
                                Toast.makeText(context, "فایل با موفقیت حذف شد", Toast.LENGTH_SHORT).show()
                                refreshFiles()
                            } else {
                                Toast.makeText(context, "خطا در حذف فایل", Toast.LENGTH_SHORT).show()
                            }
                            fileToDelete = null
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardView(
    isRecording: Boolean,
    durationSeconds: Long,
    useAudio: Boolean,
    onUseAudioChange: (Boolean) -> Unit,
    selectedQuality: String,
    onQualityChange: (String) -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    isShakeEnabled: Boolean,
    onShakeEnabledChange: (Boolean) -> Unit,
    isCountdownEnabled: Boolean,
    onCountdownEnabledChange: (Boolean) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "Pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Ticker Tip Display
        PlayfulTipTicker()

        // Status & Animated Screen Recorder Circle
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(190.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (isRecording) {
                                listOf(Color(0xFF38021A), Color(0xFF10020A))
                            } else {
                                listOf(ElegantSurface, Color(0xFF03020A))
                            }
                        )
                    )
                    .border(
                        width = 2.dp,
                        color = if (isRecording) ElegantTertiary else ElegantOutline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Pulsing Center Trigger Dot
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .scale(if (isRecording) pulseScale else 1f)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (isRecording) {
                                    listOf(ElegantTertiary, Color(0xFFC1005F))
                                } else {
                                    listOf(ElegantPrimary, ElegantSecondary)
                                }
                            )
                        )
                        .clickable {
                            onStartRecording()
                        }
                        .testTag("record_trigger_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecording) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                        contentDescription = null,
                        tint = if (isRecording) Color.White else Color(0xFF070610),
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Timer display
            val durationText = formatDuration(durationSeconds)
            Text(
                text = durationText,
                style = TextStyle(
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecording) ElegantTertiary else Color.White,
                    letterSpacing = 2.sp
                )
            )

            Text(
                text = if (isRecording) "درحال شکار لحظه‌ها... 🎥✨" else "آماده‌ای برای خلق یه ویدیوی خفن؟ 🚀",
                style = MaterialTheme.typography.bodyLarge,
                color = if (isRecording) ElegantTertiary else Color.LightGray,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        // Settings Controllers Container
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = ElegantSurface
            ),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, ElegantOutline)
        ) {
            LazyColumn(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = "تنظیمات ریمیکس جادویی ⚙️🌟",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Row for Record Audio Switch
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (useAudio) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = null,
                                tint = if (useAudio) ElegantPrimary else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "ضبط صدا 🎤",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "کپچر صدای میکروفون",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = useAudio,
                            onCheckedChange = onUseAudioChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantPrimary,
                                checkedTrackColor = ElegantPrimary.copy(alpha = 0.4f),
                                uncheckedThumbColor = Color.Gray,
                                uncheckedTrackColor = Color(0xFF1D1B36)
                            ),
                            modifier = Modifier.testTag("audio_toggle_switch")
                        )
                    }
                }

                // Row for Shake Detection
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                tint = if (isShakeEnabled) ElegantSecondary else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "شیک و لرزش برای ضبط 📱✨",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "گوشی رو تکون بده تا ضبط شروع/قطع بشه!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = isShakeEnabled,
                            onCheckedChange = onShakeEnabledChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantSecondary,
                                checkedTrackColor = ElegantSecondary.copy(alpha = 0.4f),
                                uncheckedThumbColor = Color.Gray,
                                uncheckedTrackColor = Color(0xFF1D1B36)
                            )
                        )
                    }
                }

                // Row for 3-Second Countdown
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = if (isCountdownEnabled) ElegantTertiary else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "شمارش معکوس ۳ ثانیه‌ای ⏳💥",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "ایجاد وقفه جذاب قبل از شروع فیلمبرداری",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElegantTextSecondary
                                )
                            }
                        }

                        Switch(
                            checked = isCountdownEnabled,
                            onCheckedChange = onCountdownEnabledChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ElegantTertiary,
                                checkedTrackColor = ElegantTertiary.copy(alpha = 0.4f),
                                uncheckedThumbColor = Color.Gray,
                                uncheckedTrackColor = Color(0xFF1D1B36)
                            )
                        )
                    }
                }

                // Row for Video Quality Picker
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "کیفیت ویدیو 💎",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF070610))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val qualityOptions = listOf(
                                "low" to "کم (480p)",
                                "medium" to "متوسط (720p)",
                                "high" to "عالی (1080p)"
                            )

                            qualityOptions.forEach { (key, label) ->
                                val isSelected = selectedQuality == key
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSelected) ElegantPrimary else Color.Transparent)
                                        .clickable { onQualityChange(key) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        color = if (isSelected) Color(0xFF070610) else Color.Gray,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayfulTipTicker() {
    val tips = listOf(
        "🎧 فایز میگه: قبل ضبط، نوتیفیکیشن‌های شخصت رو خاموش کن! 😉",
        "✨ شیک‌کننده جادویی: گوشیت رو محکم تکون بده تا ضبط شروع بشه!",
        "🚀 این ریمیکس شوخ و جذاب، برای خلق ویدیوهای خفن طراحی شده!",
        "🎤 آیا میدونستی میتونی صدای خودت رو هم ضبط کنی؟ دکمه ضبط صدا رو روشن کن!",
        "✨ یک، دو، سه... ضبط! آماده معروف شدن تو دنیای مجازی هستی؟ 🔥",
        "😜 فایز میگه: با سکه ماریو توی تب صداهای ریمیکس به ویدیوهات روح بده!"
    )
    var currentTipIndex by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(4000)
            currentTipIndex = (currentTipIndex + 1) % tips.size
        }
    }

    Crossfade(targetState = tips[currentTipIndex], label = "TipFade") { tip ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ElegantSurface)
                .border(1.dp, ElegantPrimary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            Text(
                text = "💡",
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = tip,
                style = TextStyle(
                    fontSize = 12.sp,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SoundboardView() {
    val haptic = LocalHapticFeedback.current
    val soundPads = listOf(
        SoundPadItem("بوق نوستالژیک 👾", Color(0xFF00E5FF)) { PlayfulSoundSynthesizer.playRetroBeep() },
        SoundPadItem("شلیک لیزر ⚡", Color(0xFFBD00FF)) { PlayfulSoundSynthesizer.playLaser() },
        SoundPadItem("سکه ماریو 🪙", Color(0xFFFFB300)) { PlayfulSoundSynthesizer.playCoin() },
        SoundPadItem("پاور آپ 🚀", Color(0xFF00FF66)) { PlayfulSoundSynthesizer.playPowerUp() },
        SoundPadItem("باخت بازی 💀", Color(0xFFFF007F)) { PlayfulSoundSynthesizer.playFail() },
        SoundPadItem("انفجار بزرگ 💥", Color(0xFFFF3300)) { PlayfulSoundSynthesizer.playExplosion() },
        SoundPadItem("بیس ضربان 🥁", Color(0xFF3300FF)) { PlayfulSoundSynthesizer.playBeat1() },
        SoundPadItem("های‌هت 🎵", Color(0xFF00FFFF)) { PlayfulSoundSynthesizer.playHiHat() }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Equalizer visualizer Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(115.dp)
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(
                containerColor = ElegantSurface
            ),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, ElegantOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "اکولایزر ریمیکس فایز 🎧🎵",
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ElegantPrimary
                    ),
                    textAlign = TextAlign.Center
                )
                
                EqualizerVisualization()
            }
        }

        Text(
            text = "صفحه کلید افکت‌های صوتی 🎹✨",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // Drum pads grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(soundPads.size) { index ->
                val pad = soundPads[index]
                Box(
                    modifier = Modifier
                        .height(90.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    pad.color.copy(alpha = 0.15f),
                                    ElegantSurfaceVariant
                                )
                            )
                        )
                        .border(1.dp, pad.color.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            pad.action()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "🎵",
                            fontSize = 20.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pad.name,
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            ),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "💡 این افکت‌های صوتی نوستالژیک در لحظه تولید می‌شوند و ریمیکس شما را زنده می‌کنند!",
            style = TextStyle(fontSize = 10.sp, color = ElegantTextSecondary, textAlign = TextAlign.Center),
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
}

data class SoundPadItem(
    val name: String,
    val color: Color,
    val action: () -> Unit
)

@Composable
fun EqualizerVisualization() {
    val infiniteTransition = rememberInfiniteTransition(label = "Equalizer")
    
    val barCount = 18
    val animFractions = List(barCount) { index ->
        infiniteTransition.animateFloat(
            initialValue = 0.1f,
            targetValue = 0.9f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = (250..650).random(),
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$index"
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        val barWidth = (size.width - (barCount - 1) * 6.dp.toPx()) / barCount
        val maxHeight = size.height

        for (i in 0 until barCount) {
            val barHeight = maxHeight * animFractions[i].value
            val x = i * (barWidth + 6.dp.toPx())
            val y = maxHeight - barHeight

            val brush = Brush.verticalGradient(
                colors = listOf(
                    ElegantPrimary,
                    ElegantSecondary,
                    ElegantTertiary
                )
            )

            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecordingsListView(
    files: List<File>,
    onPlay: (File) -> Unit,
    onShare: (File) -> Unit,
    onRename: (File) -> Unit,
    onDelete: (File) -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ویدیوهای ضبط‌شده شما 📂🎥",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "بروزرسانی لیست",
                    tint = ElegantPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (files.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Videocam,
                        contentDescription = null,
                        tint = ElegantOutline,
                        modifier = Modifier.size(100.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "هنوز هیچ ویدیویی ضبط نشده است 🎥",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.LightGray,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "دکمه ضبط قرمز رنگ رو توی تب اول فشار بده تا جادو شروع بشه!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(files, key = { it.absolutePath }) { file ->
                    RecordingItemCard(
                        file = file,
                        onPlay = { onPlay(file) },
                        onShare = { onShare(file) },
                        onRename = { onRename(file) },
                        onDelete = { onDelete(file) }
                    )
                }
            }
        }
    }
}

@Composable
fun RecordingItemCard(
    file: File,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val dateString = remember(file) {
        val lastModified = file.lastModified()
        val format = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
        format.format(Date(lastModified))
    }

    val fileSizeString = remember(file) {
        val sizeBytes = file.length()
        val sizeMB = sizeBytes.toDouble() / (1024 * 1024)
        String.format(Locale.getDefault(), "%.2f مگابایت", sizeMB)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onPlay() },
        colors = CardDefaults.cardColors(
            containerColor = ElegantSurface
        ),
        border = BorderStroke(1.dp, ElegantOutline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF070610)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = ElegantPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = file.nameWithoutExtension,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = dateString,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Text(
                            text = fileSizeString,
                            style = MaterialTheme.typography.bodySmall,
                            color = ElegantPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPlay() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "پخش",
                        tint = Color(0xFF00FF66),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("پخش 🎬", color = Color(0xFF00FF66), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onShare() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "اشتراک",
                        tint = Color(0xFF00E5FF),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("اشتراک 🔗", color = Color(0xFF00E5FF), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onRename() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "تغییر نام",
                        tint = Color(0xFFFFB300),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("نام ✏️", color = Color(0xFFFFB300), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDelete() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "حذف",
                        tint = ElegantTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("حذف ❌", color = ElegantTertiary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun VideoPlayerDialog(file: File, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ElegantSurface,
            border = BorderStroke(1.dp, ElegantOutline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = file.nameWithoutExtension,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoPath(file.absolutePath)
                                val mc = MediaController(ctx)
                                mc.setAnchorView(this)
                                setMediaController(mc)
                                setOnPreparedListener { start() }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElegantPrimary
                    )
                ) {
                    Text("بستن پخش‌کننده ❌", color = Color(0xFF070610), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RenameDialog(file: File, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    var newName by remember { mutableStateOf(file.nameWithoutExtension) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ElegantSurface,
            border = BorderStroke(1.dp, ElegantOutline),
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "تغییر نام ویدیو ✏️",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    textStyle = TextStyle(color = Color.White),
                    label = { Text("نام فایل") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("انصراف", color = Color.Gray, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onRename(newName.trim())
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElegantPrimary
                        )
                    ) {
                        Text("ذخیره تغییرات", color = Color(0xFF070610), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteConfirmDialog(file: File, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف ویدیو ❌", fontWeight = FontWeight.Bold) },
        text = { Text("آیا مطمئن هستید که می‌خواهید ویدیوی '${file.nameWithoutExtension}' را برای همیشه حذف کنید؟") },
        confirmButton = {
            Button(
                onClick = onDelete,
                colors = ButtonDefaults.buttonColors(containerColor = ElegantTertiary)
            ) {
                Text("حذف شود", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف", color = Color.Gray, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = ElegantSurface,
        titleContentColor = Color.White,
        textContentColor = Color.LightGray
    )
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

private fun shareVideo(context: Context, file: File) {
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "اشتراک‌گذاری ویدیو"))
    } catch (e: Exception) {
        Toast.makeText(context, "خطا در اشتراک‌گذاری فایل: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun BorderStroke(width: androidx.compose.ui.unit.Dp, color: Color) = 
    androidx.compose.foundation.BorderStroke(width, color)
