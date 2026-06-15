package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.MyApplicationTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("main_scaffold"),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        PrayerDashboard()
                    }
                }
            }
        }
    }
}

@Composable
fun PrayerDashboard(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // ViewModel states
    val latitude by viewModel.latitude.collectAsState()
    val longitude by viewModel.longitude.collectAsState()
    val cityName by viewModel.cityName.collectAsState()
    val calculationMethod by viewModel.calculationMethod.collectAsState()
    val notificationSettings by viewModel.notificationSettingsForPrayers.collectAsState()
    val prayerTimes by viewModel.prayerTimes.collectAsState()
    val nextPrayerName by viewModel.nextPrayerName.collectAsState()
    val nextPrayerTimeStr by viewModel.nextPrayerTimeStr.collectAsState()
    val countdownStr by viewModel.countdownStr.collectAsState()
    val isLocating by viewModel.isLocating.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val qiblaAngle by viewModel.qiblaAngle.collectAsState()
    val todayLogs by viewModel.todayLogs.collectAsState()
    val currentHadith by viewModel.currentHadith.collectAsState()
    val isPlayingAdhanPreview by viewModel.isPlayingAdhanPreview.collectAsState()

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopAdhanPreview()
        }
    }

    // Device angle (Compass sensor)
    var deviceAzimuth by remember { mutableFloatStateOf(0f) }

    // Dropdown open state for calculation method
    var isMethodDropdownOpen by remember { mutableStateOf(false) }

    // Register simple magnetometer/accelerometer sensors for live Qibla compass
    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magnetometer = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val mGravity = FloatArray(3)
        val mGeomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeomagnetic = false

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    System.arraycopy(event.values, 0, mGravity, 0, event.values.size)
                    hasGravity = true
                }
                if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    System.arraycopy(event.values, 0, mGeomagnetic, 0, event.values.size)
                    hasGeomagnetic = true
                }
                if (hasGravity && hasGeomagnetic) {
                    val rMatrix = FloatArray(9)
                    val iMatrix = FloatArray(9)
                    val success = SensorManager.getRotationMatrix(rMatrix, iMatrix, mGravity, mGeomagnetic)
                    if (success) {
                        val orientation = FloatArray(3)
                        SensorManager.getOrientation(rMatrix, orientation)
                        val azimuthRad = orientation[0]
                        var azimuthDeg = Math.toDegrees(azimuthRad.toDouble()).toFloat()
                        azimuthDeg = (azimuthDeg + 360) % 360
                        deviceAzimuth = azimuthDeg
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(sensorListener, accelerometer, SensorManager.SENSOR_DELAY_UI)
        sensorManager.registerListener(sensorListener, magnetometer, SensorManager.SENSOR_DELAY_UI)

        onDispose {
            sensorManager.unregisterListener(sensorListener)
        }
    }

    // Permission contract
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { permissions ->
            val isFineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
            val isCoarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
            
            if (isFineLocationGranted || isCoarseLocationGranted) {
                viewModel.requestLocationUpdate(context)
            } else {
                Toast.makeText(context, "Izin lokasi ditolak, menggunakan lokasi default.", Toast.LENGTH_LONG).show()
            }
        }
    )

    // Trigger initial permission check or get location on launch if location details are not default
    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        
        // Also request notification permission for Android 13+
        if (Build.VERSION.SDK_INT >= 33) {
            val hasNotification = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!hasNotification) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                )
            } else if (!hasFine && !hasCoarse) {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        } else if (!hasFine && !hasCoarse) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.95f)
                    )
                )
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- 1. HERO BAR HEADER: TITLE & DATES ---
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Waktu Sholat",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = getGregorianDateString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }

            // Hijri Date estimation chip
            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = getHijriDateString(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 2. NEXT PRAYER COUNTDOWN TIMER ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_countdown_card"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "MENDEKATI SHOLAT",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 2.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = nextPrayerName,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.secondary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Pukul $nextPrayerTimeStr WIB/Lokal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Beautiful timer clock container
                Box(
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = countdownStr,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 3. DYNAMIC LOCATION QUICK ACCESS BAR ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location Icon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = cityName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "Lat: %.4f, Lng: %.4f", latitude, longitude),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        
                        if (hasPermission) {
                            viewModel.requestLocationUpdate(context)
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                            shape = CircleShape
                        )
                        .testTag("get_location_button")
                ) {
                    if (isLocating) {
                        Text(
                            text = "...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Location GPS",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        errorMessage?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = it,
                    color = Color.Red,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 3.5. DAILY HADITH INTERACTIVE WIDGET ---
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hadith_daily_card"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                // Widget Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Hadist Hari Ini",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = currentHadith.theme,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        )
                    }

                    // Interactive Rotate Action
                    IconButton(
                        onClick = { viewModel.randomizeHadith() },
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                shape = CircleShape
                            )
                            .testTag("hadith_randomize_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Ganti Hadits",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Original Arabic rendering with rich styling, RTL alignment, and elegant display typography
                Text(
                    text = currentHadith.arabic,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 34.sp,
                        fontFamily = FontFamily.Serif
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Professional Indonesian translation
                Text(
                    text = "“${currentHadith.translation}”",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 22.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Narrators authenticity metadata footer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = currentHadith.source,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 4. TODAY'S PRAYER TIMES LIST (WITH JOURNAL TRACKING & NOTIFS) ---
        Text(
            text = "Jadwal Sholat & Jurnal Harian",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            textAlign = TextAlign.Start
        )

        val namesOfPrayers = listOf("Imsak", "Subuh", "Terbit", "Dzuhur", "Ashar", "Maghrib", "Isya")

        if (prayerTimes != null) {
            val listTimes = prayerTimes!!.toList()
            listTimes.forEach { (pName, pTime) ->
                val logForPrayer = todayLogs.find { it.prayerName == pName }
                val status = logForPrayer?.status ?: "BELUM"

                val isPrimaryPrayer = pName != "Imsak" && pName != "Terbit"
                val isNotified = notificationSettings[pName] ?: true

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (nextPrayerName.startsWith(pName)) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = if (nextPrayerName.startsWith(pName)) {
                        androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                    } else null
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = pName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (nextPrayerName.startsWith(pName)) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(
                                            text = "SEKARANG/BERIKUTNYA",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = pTime,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            )
                        }

                        // Right UI element: Controls
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // 1. Notification Toggle (sound bell icon, only for 5 main prayers)
                            if (isPrimaryPrayer) {
                                IconButton(
                                    onClick = { viewModel.toggleNotification(pName) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("notification_switch_$pName")
                                ) {
                                    Icon(
                                        imageVector = if (isNotified) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                                        contentDescription = "Notification Toggle for $pName",
                                        tint = if (isNotified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }

                            // 2. Journal Tracker Status Toggle (Only for 5 main prayers)
                            if (isPrimaryPrayer) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            color = when (status) {
                                                "BERJAMAAH" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                                "MUNFARID_TEPAT_WAKTU" -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)
                                                "MUNFARID_TERENDAT" -> Color(0xFFFFF3E0)
                                                "TERLEWAT" -> Color(0xFFFFEBEE)
                                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = when (status) {
                                                "BERJAMAAH" -> MaterialTheme.colorScheme.primary
                                                "MUNFARID_TEPAT_WAKTU" -> MaterialTheme.colorScheme.secondary
                                                "MUNFARID_TERENDAT" -> Color(0xFFFFB74D)
                                                "TERLEWAT" -> Color(0xFFEF5350)
                                                else -> Color.Transparent
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            // Rotate through statuses: BELUM -> BERJAMAAH -> MUNFARID_TEPAT_WAKTU -> MUNFARID_TERENDAT -> TERLEWAT -> BELUM
                                            val nextStatus = when (status) {
                                                "BELUM" -> "BERJAMAAH"
                                                "BERJAMAAH" -> "MUNFARID_TEPAT_WAKTU"
                                                "MUNFARID_TEPAT_WAKTU" -> "MUNFARID_TERENDAT"
                                                "MUNFARID_TERENDAT" -> "TERLEWAT"
                                                else -> "BELUM"
                                            }
                                            viewModel.setPrayerLogStatus(pName, nextStatus)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("prayer_done_checkbox_$pName"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val textStatus = when (status) {
                                        "BERJAMAAH" -> "Berjamaah 🕌"
                                        "MUNFARID_TEPAT_WAKTU" -> "Munfarid 🧍"
                                        "MUNFARID_TERENDAT" -> "Terlambat ⏳"
                                        "TERLEWAT" -> "Lewat ❌"
                                        else -> "Selesaikan"
                                    }
                                    val colorText = when (status) {
                                        "BERJAMAAH" -> MaterialTheme.colorScheme.primary
                                        "MUNFARID_TEPAT_WAKTU" -> MaterialTheme.colorScheme.primary
                                        "MUNFARID_TERENDAT" -> Color(0xFFE65100)
                                        "TERLEWAT" -> Color(0xFFC62828)
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                    }
                                    Text(
                                        text = textStatus,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = colorText
                                    )
                                }
                            } else {
                                // Imsak / Terbit helper - simple decorative visual spacer
                                Text(
                                    text = "Pembatas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 5. COMPASS CARD (KIBLAT / QIBLA DIRECTIONS WIDGET) ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Kompas Kiblat",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Text(
                    text = "Putar ponsel Anda agar panah emas lurus mengarah ke simbol Ka'bah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 16.dp),
                    textAlign = TextAlign.Start
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Arah Ka'bah",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Text(
                            text = String.format(Locale.getDefault(), "%.1f°", qiblaAngle),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        )
                        Text(
                            text = "Northwest dari Utara",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }

                    // The Animated Rotating Compass View
                    Box(
                        modifier = Modifier
                            .size(150.dp)
                            .aspectRatio(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        CompassWidget(
                            deviceAzimuth = deviceAzimuth,
                            qiblaAngle = qiblaAngle.toFloat(),
                            primaryColor = MaterialTheme.colorScheme.primary,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            surfaceTint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // --- 6. CONFIGURATIONS & SETTINGS MENU CARD ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Konfigurasi Metode Perhitungan",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { isMethodDropdownOpen = !isMethodDropdownOpen }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("setting_method_selector")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = calculationMethod.displayName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = if (isMethodDropdownOpen) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Expand methods dropdown",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    DropdownMenu(
                        expanded = isMethodDropdownOpen,
                        onDismissRequest = { isMethodDropdownOpen = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        PrayerTimeCalculator.CalculationMethod.values().forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method.displayName) },
                                onClick = {
                                    viewModel.setCalculationMethod(method)
                                    isMethodDropdownOpen = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Info Icon",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Metode Kemenag RI direkomendasikan untuk seluruh wilayah Republik Indonesia.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Lantunan Adzan Merdu (Uji Coba)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 6.dp)
                )

                Text(
                    text = "Putar sampel suara adzan pendek yang merdu dan syahdu, dirancang offline menggunakan tangga nada spiritual Hijaz dengan efek gema ruang masjid.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Button(
                    onClick = {
                        if (isPlayingAdhanPreview) {
                            viewModel.stopAdhanPreview()
                        } else {
                            viewModel.playAdhanPreview()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("preview_adhan_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlayingAdhanPreview) Color(0xFFE53935) else MaterialTheme.colorScheme.primary
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isPlayingAdhanPreview) Icons.Default.Refresh else Icons.Default.PlayArrow,
                            contentDescription = "Tombol putar adzan",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPlayingAdhanPreview) "Hentikan Adzan Merdu" else "Putar Adzan Merdu (Pendek)",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun CompassWidget(
    deviceAzimuth: Float,
    qiblaAngle: Float,
    primaryColor: Color,
    accentColor: Color,
    surfaceTint: Color
) {
    // Smooth compass orientation rotation animation
    val animAzimuth by animateFloatAsState(
        targetValue = -deviceAzimuth,
        animationSpec = tween(durationMillis = 150),
        label = "compassRotation"
    )

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .testTag("qibla_compass_canvas")
    ) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width / 2 - 8.dp.toPx()

        // 1. Draw outer circle ring
        drawCircle(
            color = surfaceTint.copy(alpha = 0.1f),
            radius = radius + 4.dp.toPx(),
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.2f),
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )

        // Rotate everything based on phone direction relative to north
        rotate(degrees = animAzimuth, pivot = center) {
            // 2. Draw North, South, East, West ticks
            val textPaint = android.graphics.Paint().apply {
                color = surfaceTint.copy(alpha = 0.5f).hashCode()
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isFakeBoldText = true
            }

            drawContext.canvas.nativeCanvas.drawText("U", center.x, center.y - radius + 14.dp.toPx(), textPaint)
            drawContext.canvas.nativeCanvas.drawText("S", center.x, center.y + radius - 6.dp.toPx(), textPaint)
            drawContext.canvas.nativeCanvas.drawText("T", center.x + radius - 10.dp.toPx(), center.y + 4.dp.toPx(), textPaint)
            drawContext.canvas.nativeCanvas.drawText("B", center.x - radius + 10.dp.toPx(), center.y + 4.dp.toPx(), textPaint)

            // Draw North pointer tick mark (Red triangle)
            val northPath = Path().apply {
                moveTo(center.x, center.y - radius + 18.dp.toPx())
                lineTo(center.x - 6.dp.toPx(), center.y - radius + 30.dp.toPx())
                lineTo(center.x + 6.dp.toPx(), center.y - radius + 30.dp.toPx())
                close()
            }
            drawPath(path = northPath, color = Color.Red)

            // 3. Draw Gold Qibla pointer line & arrow pointing to Kaabah
            rotate(degrees = qiblaAngle, pivot = center) {
                // Gold Line to target
                drawLine(
                    color = accentColor,
                    start = center,
                    end = Offset(center.x, center.y - radius + 32.dp.toPx()),
                    strokeWidth = 3.dp.toPx()
                )

                // Gold Mosque Dome/Kiblat Symbol Arrow
                val arrowPath = Path().apply {
                    moveTo(center.x, center.y - radius + 12.dp.toPx())
                    lineTo(center.x - 8.dp.toPx(), center.y - radius + 32.dp.toPx())
                    lineTo(center.x + 8.dp.toPx(), center.y - radius + 32.dp.toPx())
                    close()
                }
                drawPath(path = arrowPath, color = accentColor)

                // Circle centered dot representing Earth to Kaabah
                drawCircle(
                    color = accentColor,
                    radius = 4.dp.toPx(),
                    center = center
                )
            }
        }
    }
}

// Gregorian conversion helper
fun getGregorianDateString(): String {
    val formatter = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
    return formatter.format(Date())
}

// Algorithmic offline approximate Hijri Date string helper
fun getHijriDateString(): String {
    val cal = Calendar.getInstance()
    
    // Julian Day computation
    var year = cal.get(Calendar.YEAR)
    var month = cal.get(Calendar.MONTH) + 1
    val day = cal.get(Calendar.DAY_OF_MONTH)
    
    if (month <= 2) {
        year -= 1
        month += 12
    }
    val aComp = floor(year / 100.0)
    val bComp = 2.0 - aComp + floor(aComp / 4.0)
    val julianDay = floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + day + bComp - 1524.5

    // Tabular Islamic Calendar algorithm
    val lVal = julianDay.toInt() - 1948440 + 10632
    val nVal = floor((lVal - 1) / 10631.0).toInt()
    val remainder = lVal - 10631 * nVal
    val jVal = floor((30 * remainder + 11) / 10631.0).toInt()
    val hYear = 30 * nVal + jVal
    val r2 = remainder - floor((10631 * jVal + 14) / 30.0).toInt()
    
    var hMonth = floor((r2 - 29) / 29.5).toInt() + 1
    if (hMonth < 1) hMonth = 1
    if (hMonth > 12) hMonth = 12
    
    val hDay = r2 - floor(29.501 * (hMonth - 1) + 0.5).toInt() - 1
    val finalDay = if (hDay <= 0) 1 else hDay

    val hijriMonths = listOf(
        "Muharram", "Safar", "Rabi'ul Awwal", "Rabi'ul Akhir",
        "Jumadil Awwal", "Jumadil Akhir", "Rajab", "Sya'ban",
        "Ramadhan", "Syawwal", "Dzulqa'dah", "Dzulhijjah"
    )
    val finalMonthLabel = hijriMonths[hMonth - 1]
    return "$finalDay $finalMonthLabel $hYear H"
}
