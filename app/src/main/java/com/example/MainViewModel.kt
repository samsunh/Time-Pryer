package com.example

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.PrayerAlarmScheduler
import com.example.data.AppDatabase
import com.example.data.PrayerLog
import com.example.data.PrayerRepository
import com.example.location.LocationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.atan2
import com.example.data.Hadith
import com.example.data.HadithRepository
import com.example.alarm.AdhanSynthesizer

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val PREFS_NAME = "waktu_sholat_prefs"
    private val sharedPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val db = AppDatabase.getDatabase(context)
    private val repository = PrayerRepository(db.prayerLogDao())

    // UI state flows
    private val _latitude = MutableStateFlow(sharedPrefs.getFloat("latitude", -6.2000f).toDouble())
    val latitude: StateFlow<Double> = _latitude.asStateFlow()

    private val _longitude = MutableStateFlow(sharedPrefs.getFloat("longitude", 106.8167f).toDouble())
    val longitude: StateFlow<Double> = _longitude.asStateFlow()

    private val _cityName = MutableStateFlow(sharedPrefs.getString("city_name", "Jakarta (Default)") ?: "Jakarta")
    val cityName: StateFlow<String> = _cityName.asStateFlow()

    private val _calculationMethod = MutableStateFlow(
        try {
            PrayerTimeCalculator.CalculationMethod.valueOf(
                sharedPrefs.getString("calculation_method", PrayerTimeCalculator.CalculationMethod.KEMENAG_RI.name) ?: "KEMENAG_RI"
            )
        } catch (e: Exception) {
            PrayerTimeCalculator.CalculationMethod.KEMENAG_RI
        }
    )
    val calculationMethod: StateFlow<PrayerTimeCalculator.CalculationMethod> = _calculationMethod.asStateFlow()

    // Alarm preferences state map
    private val _notificationSettingsForPrayers = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val notificationSettingsForPrayers: StateFlow<Map<String, Boolean>> = _notificationSettingsForPrayers.asStateFlow()

    // Current prayer times today
    private val _prayerTimes = MutableStateFlow<PrayerTimeCalculator.PrayerTimes?>(null)
    val prayerTimes: StateFlow<PrayerTimeCalculator.PrayerTimes?> = _prayerTimes.asStateFlow()

    // Countdown and next prayer representation
    private val _nextPrayerName = MutableStateFlow("")
    val nextPrayerName: StateFlow<String> = _nextPrayerName.asStateFlow()

    private val _nextPrayerTimeStr = MutableStateFlow("")
    val nextPrayerTimeStr: StateFlow<String> = _nextPrayerTimeStr.asStateFlow()

    private val _countdownStr = MutableStateFlow("")
    val countdownStr: StateFlow<String> = _countdownStr.asStateFlow()

    private val _isLocating = MutableStateFlow(false)
    val isLocating: StateFlow<Boolean> = _isLocating.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    // Qibla direction angle from north
    private val _qiblaAngle = MutableStateFlow(0.0)
    val qiblaAngle: StateFlow<Double> = _qiblaAngle.asStateFlow()

    // Daily Hadith state flow
    private val _currentHadith = MutableStateFlow(HadithRepository.getHadithOfTheDay())
    val currentHadith: StateFlow<Hadith> = _currentHadith.asStateFlow()

    // Sound preview state flow
    private val _isPlayingAdhanPreview = MutableStateFlow(false)
    val isPlayingAdhanPreview: StateFlow<Boolean> = _isPlayingAdhanPreview.asStateFlow()

    // Room prayer logs reactively observed for current date
    private val todayString: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    val todayLogs: StateFlow<List<PrayerLog>> = repository.getLogsForDate(todayString)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var tickerJob: Job? = null

    init {
        loadSettings()
        recalculateTimes()
        startTicker()
        // Ensure alarms scheduled on init
        viewModelScope.launch {
            PrayerAlarmScheduler.scheduleAllAlarms(context)
        }
    }

    private fun loadSettings() {
        val prefs = mutableMapOf<String, Boolean>()
        listOf("Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya").forEach { prayer ->
            prefs[prayer] = sharedPrefs.getBoolean("notify_$prayer", true)
        }
        _notificationSettingsForPrayers.value = prefs
    }

    fun recalculateTimes() {
        val lat = _latitude.value
        val lng = _longitude.value
        val method = _calculationMethod.value

        val calendar = Calendar.getInstance()
        val tz = TimeZone.getDefault()
        val offset = tz.getOffset(System.currentTimeMillis()) / (1000.0 * 60.0 * 60.0)

        val computed = PrayerTimeCalculator.calculateTimes(lat, lng, offset, calendar, method)
        _prayerTimes.value = computed

        // Compute Qibla
        _qiblaAngle.value = calculateQiblaDirection(lat, lng)

        updateNextPrayerAndCountdown()
    }

    private fun calculateQiblaDirection(lat: Double, lng: Double): Double {
        val makkahLat = Math.toRadians(21.422478)
        val makkahLng = Math.toRadians(39.826207)
        val myLat = Math.toRadians(lat)
        val myLng = Math.toRadians(lng)

        val deltaLng = makkahLng - myLng

        val y = sin(deltaLng)
        val x = cos(myLat) * tan(makkahLat) - sin(myLat) * cos(deltaLng)

        val qiblaRad = atan2(y, x)
        return (Math.toDegrees(qiblaRad) + 360.0) % 360.0
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (true) {
                updateNextPrayerAndCountdown()
                delay(1000)
            }
        }
    }

    private fun updateNextPrayerAndCountdown() {
        val times = _prayerTimes.value ?: return

        val now = Calendar.getInstance()
        val nowMs = now.timeInMillis

        // Prayers of today and tomorrow Fajr/etc
        val prayers = listOf(
            "Subuh" to times.fajr,
            "Dzuhur" to times.dhuhr,
            "Ashar" to times.asr,
            "Maghrib" to times.maghrib,
            "Isya" to times.isha
        )

        var foundNext = false
        for ((name, timeStr) in prayers) {
            val parts = timeStr.split(":")
            val prayerTime = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                set(Calendar.MINUTE, parts[1].toInt())
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (prayerTime.timeInMillis > nowMs) {
                _nextPrayerName.value = name
                _nextPrayerTimeStr.value = timeStr
                _countdownStr.value = formatCountdown(prayerTime.timeInMillis - nowMs)
                foundNext = true
                break
            }
        }

        if (!foundNext) {
            // First prayer of tomorrow (Subuh)
            val parts = times.fajr.split(":")
            val tomorrowSubuh = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                set(Calendar.MINUTE, parts[1].toInt())
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            _nextPrayerName.value = "Subuh (Esok)"
            _nextPrayerTimeStr.value = times.fajr
            _countdownStr.value = formatCountdown(tomorrowSubuh.timeInMillis - nowMs)
        }
    }

    private fun formatCountdown(diffMs: Long): String {
        val totalSecs = diffMs / 1000
        val hr = totalSecs / 3600
        val min = (totalSecs % 3600) / 60
        val sec = totalSecs % 60
        return String.format(Locale.getDefault(), "%02d:%02d:%02d", hr, min, sec)
    }

    fun requestLocationUpdate(context: Context) {
        _isLocating.value = true
        _errorMessage.value = null
        LocationHelper.getCurrentLocation(context, object : LocationHelper.LocationCallback {
            override fun onSuccess(latitude: Double, longitude: Double, cityName: String) {
                _latitude.value = latitude
                _longitude.value = longitude
                _cityName.value = cityName
                _isLocating.value = false

                sharedPrefs.edit().apply {
                    putFloat("latitude", latitude.toFloat())
                    putFloat("longitude", longitude.toFloat())
                    putString("city_name", cityName)
                    apply()
                }

                recalculateTimes()
                PrayerAlarmScheduler.scheduleAllAlarms(context)
            }

            override fun onFailure(errorMessage: String) {
                _errorMessage.value = errorMessage
                _isLocating.value = false
            }
        })
    }

    fun setCalculationMethod(method: PrayerTimeCalculator.CalculationMethod) {
        _calculationMethod.value = method
        sharedPrefs.edit().putString("calculation_method", method.name).apply()
        recalculateTimes()
        PrayerAlarmScheduler.scheduleAllAlarms(context)
    }

    fun toggleNotification(prayerName: String) {
        val currentMap = _notificationSettingsForPrayers.value.toMutableMap()
        val isCurrentlyEnabled = currentMap[prayerName] ?: true
        val targetState = !isCurrentlyEnabled
        currentMap[prayerName] = targetState
        _notificationSettingsForPrayers.value = currentMap

        sharedPrefs.edit().putBoolean("notify_$prayerName", targetState).apply()

        // Reschedule alarms
        PrayerAlarmScheduler.scheduleAllAlarms(context)
    }

    // Room update: Log daily prayer
    fun setPrayerLogStatus(prayerName: String, status: String) {
        viewModelScope.launch {
            val log = PrayerLog(
                date = todayString,
                prayerName = prayerName,
                status = status,
                timestamp = System.currentTimeMillis()
            )
            repository.saveLog(log)
        }
    }

    // Refresh Hadith content
    fun randomizeHadith() {
        _currentHadith.value = HadithRepository.getRandomHadith(_currentHadith.value)
    }

    // Adhan audio preview trigger
    fun playAdhanPreview() {
        _isPlayingAdhanPreview.value = true
        AdhanSynthesizer.play(viewModelScope) {
            _isPlayingAdhanPreview.value = false
        }
    }

    fun stopAdhanPreview() {
        AdhanSynthesizer.stop()
        _isPlayingAdhanPreview.value = false
    }

    override fun onCleared() {
        tickerJob?.cancel()
        AdhanSynthesizer.stop()
        super.onCleared()
    }
}
