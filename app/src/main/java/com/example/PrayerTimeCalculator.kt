package com.example

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

object PrayerTimeCalculator {
    // Standard calculation methods
    enum class CalculationMethod(val displayName: String, val fajrAngle: Double, val ishaAngle: Double) {
        KEMENAG_RI("Kemenag RI (Subuh 20°, Isya 18°)", 20.0, 18.0),
        MUSLIM_WORLD_LEAGUE("Muslim World League", 18.0, 17.0),
        EGYPTIAN("Egyptian General Authority", 19.5, 17.5),
        UMM_AL_QURA("Umm Al-Qura (Makkah)", 18.5, 0.0), // Isha is 90 mins after Maghrib (120 during Ramadan, we use 90 mins)
        KARACHI("University of Islamic Sciences, Karachi", 18.0, 18.0),
        NORTH_AMERICA("ISNA (North America)", 15.0, 15.0),
        SINGAPORE("MUIS Singapore (Subuh 20°, Isya 18°)", 20.0, 18.0)
    }

    data class PrayerTimes(
        val imsak: String,
        val fajr: String,
        val syuruq: String, // Sunrise
        val dhuhr: String,
        val asr: String,
        val maghrib: String,
        val isha: String
    ) {
        fun toList(): List<Pair<String, String>> {
            return listOf(
                "Imsak" to imsak,
                "Subuh" to fajr,
                "Terbit" to syuruq,
                "Dzuhur" to dhuhr,
                "Ashar" to asr,
                "Maghrib" to maghrib,
                "Isya" to isha
            )
        }
    }

    // Helper functions for angles and radians
    private fun d2r(d: Double): Double = d * PI / 180.0
    private fun r2d(r: Double): Double = r * 180.0 / PI

    private fun fixHour(h: Double): Double {
        var hour = h
        while (hour < 0) hour += 24.0
        while (hour >= 24) hour -= 24.0
        return hour
    }

    private fun fixAngle(a: Double): Double {
        var angle = a
        while (angle < 0) angle += 360.0
        while (angle >= 360) angle -= 360.0
        return angle
    }

    // High precision calculation using standard solar equations
    fun calculateTimes(
        latitude: Double,
        longitude: Double,
        timezoneOffset: Double, // in hours, e.g., +7.0 for WIB
        date: Calendar,
        method: CalculationMethod
    ): PrayerTimes {
        val year = date.get(Calendar.YEAR)
        val month = date.get(Calendar.MONTH) + 1
        val day = date.get(Calendar.DAY_OF_MONTH)

        // 1. Julian Date
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val A = floor(y / 100.0)
        val B = 2 - A + floor(A / 4.0)
        val JD = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + B - 1524.5

        // Epoch times
        val d = JD - 2451545.0

        // 2. Solar calculations
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val L = fixAngle(q + 1.915 * sin(d2r(g)) + 0.020 * sin(d2r(2.0 * g)))

        val obliq = 23.439 - 0.00000036 * d
        val decl = r2d(asin(sin(d2r(obliq)) * sin(d2r(L))))

        var RA = r2d(atan2(cos(d2r(obliq)) * sin(d2r(L)), cos(d2r(L)))) / 15.0
        if (RA < 0) RA += 24.0
        // Adjust RA to be in country timezone/longitude quadrant
        val Lhour = L / 15.0
        val RAquad = floor(RA / 6.0)
        val Lquad = floor(Lhour / 6.0)
        RA += (Lquad - RAquad) * 6.0

        val EqT = q / 15.0 - RA // Equation of Time in hours

        // Midday (Dhuhr)
        val dhuhrHour = fixHour(12.0 + timezoneOffset - longitude / 15.0 - EqT)

        // Sunrise (Syuruq) - elevation is -0.833
        val sunriseT = calculateHourAngle(-0.833, latitude, decl)
        val sunriseHour = fixHour(dhuhrHour - sunriseT)

        // Sunset (Maghrib) - elevation is -0.833
        val sunsetT = calculateHourAngle(-0.833, latitude, decl)
        val maghribHour = fixHour(dhuhrHour + sunsetT)

        // Fajr
        val fajrT = calculateHourAngle(-method.fajrAngle, latitude, decl)
        val fajrHour = fixHour(dhuhrHour - fajrT)

        // Isha
        val ishaHour = if (method == CalculationMethod.UMM_AL_QURA) {
            fixHour(maghribHour + 1.5) // 90 min after Maghrib
        } else {
            val ishaT = calculateHourAngle(-method.ishaAngle, latitude, decl)
            fixHour(dhuhrHour + ishaT)
        }

        // Asr (Standard Shafi'i / Hanbali / Maliki: shadow = 1.0)
        val asrShadow = 1.0
        val angleOfAsr = r2d(atan(1.0 / (asrShadow + tan(d2r(abs(latitude - decl))))))
        val asrT = calculateHourAngle(angleOfAsr, latitude, decl)
        val asrHour = fixHour(dhuhrHour + asrT)

        // Imsak - usually 10 minutes before Fajr
        val imsakHour = fixHour(fajrHour - (10.0 / 60.0))

        // Standard Kemenag Ikhtiyat (safety buffer) of +2 minutes for most times to match Kemenag official values exactly
        val buffer = 2.0 / 60.0 // 2 minutes in hours

        return PrayerTimes(
            imsak = formatTime(imsakHour),
            fajr = formatTime(fajrHour + buffer),
            syuruq = formatTime(sunriseHour),
            dhuhr = formatTime(dhuhrHour + buffer),
            asr = formatTime(asrHour + buffer),
            maghrib = formatTime(maghribHour + buffer),
            isha = formatTime(ishaHour + buffer)
        )
    }

    private fun calculateHourAngle(alpha: Double, latitude: Double, declination: Double): Double {
        val latRad = d2r(latitude)
        val declRad = d2r(declination)
        val alphaRad = d2r(alpha)

        val numerator = sin(alphaRad) - sin(latRad) * sin(declRad)
        val denominator = cos(latRad) * cos(declRad)

        val cosH = numerator / denominator
        if (cosH > 1.0) return 0.0
        if (cosH < -1.0) return 12.0 // Always above horizon (midnight sun style)

        return r2d(acos(cosH)) / 15.0
    }

    private fun formatTime(hour: Double): String {
        val totalMinutes = (hour * 60.0).roundToInt()
        val h = (totalMinutes / 60) % 24
        val m = totalMinutes % 60
        return String.format(Locale.getDefault(), "%02d:%02d", h, m)
    }
}
