package com.dailydua.tracker.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** Minutes after midnight, Mauritius time. */
data class PrayerDay(
    val sehriEnds: Int, val fajr: Int, val sunrise: Int, val zohr: Int, val asr: Int, val maghrib: Int, val esha: Int,
) {
    val all get() = listOf("Fajr" to fajr, "Zohr" to zohr, "Asr" to asr, "Maghrib" to maghrib, "Esha" to esha)
}

/**
 * When each prayer begins in Mauritius, worked out from the sun over Port Louis, so it needs no internet.
 * The angles and safety minutes give the same start times as the Jummah Mosque shows on its website
 * (checked against 27 Dec 2026, and sehri and iftar of 29 Nov 2026). Starts are rounded up and the end of
 * sehri is rounded down, so a doubtful minute always falls on the safe side.
 */
object PrayerTimes {
    private const val LAT = -20.1625
    private const val LON = 57.5025
    private const val ZONE = 4.0

    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI

    /** The sun's declination (radians) and the equation of time (hours). */
    private fun sun(day: Double): Pair<Double, Double> {
        val n = day - 10957.5 // days since noon on 1 January 2000
        val g = rad((357.529 + 0.98560028 * n).mod(360.0))
        val q = (280.459 + 0.98564736 * n).mod(360.0)
        val l = rad((q + 1.915 * sin(g) + 0.020 * sin(2 * g)).mod(360.0))
        val e = rad(23.439 - 0.00000036 * n)
        val ra = (deg(atan2(cos(e) * sin(l), cos(l))) / 15).mod(24.0)
        return asin(sin(e) * sin(l)) to ((q / 15 - ra + 12).mod(24.0) - 12)
    }

    fun of(day: Day, earlyAsr: Boolean = false): PrayerDay {
        fun at(h: Double) = sun(day.epoch + (h - ZONE) / 24)
        fun noon(h: Double) = 12 + ZONE - LON / 15 - at(h).second
        /** The hour when the sun stands at the altitude [alt] gives, before ([side] -1) or after noon. */
        fun whenAt(start: Double, side: Int, alt: (Double) -> Double): Double {
            var h = start
            repeat(5) {
                val dec = at(h).first
                val c = (sin(rad(alt(dec))) - sin(rad(LAT)) * sin(dec)) / (cos(rad(LAT)) * cos(dec))
                h = noon(h) + side * deg(acos(c.coerceIn(-1.0, 1.0))) / 15
            }
            return h
        }
        fun up(h: Double, extra: Double) = ceil(h * 60 + extra).toInt()
        val shadow = if (earlyAsr) 1.0 else 2.0
        val sehri = floor(whenAt(5.0, -1) { -18.0 } * 60 - 2).toInt()
        return PrayerDay(
            sehriEnds = sehri,
            fajr = sehri + 10,
            sunrise = floor(whenAt(6.0, -1) { -0.833 } * 60).toInt(),
            zohr = up(noon(12.0), 6.0),
            asr = up(whenAt(16.0, 1) { dec -> deg(atan(1 / (shadow + tan(abs(rad(LAT) - dec))))) }, 0.5),
            maghrib = up(whenAt(18.0, 1) { -0.833 }, 2.0),
            esha = up(whenAt(19.0, 1) { -17.0 }, 2.0),
        )
    }

    /** The day and the minute it is in Mauritius, wherever the phone is. The island has no summer time. */
    fun now(millis: Long): Pair<Day, Int> {
        val minutes = millis.floorDiv(60_000L) + 240
        return Day(minutes.floorDiv(1440L)) to minutes.mod(1440L).toInt()
    }

    fun clock(m: Int): String = if (Lang.french) "${two(m / 60 % 24)}:${two(m % 60)}" else "${if (m / 60 % 12 == 0) 12 else m / 60 % 12}:${two(m % 60)} ${if (m < 720) "AM" else "PM"}"
}
