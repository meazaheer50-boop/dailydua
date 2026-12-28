package com.dailydua.tracker.data

import com.dailydua.tracker.platform.hijri

/**
 * Islamic date for Mauritius. The months from Muharram to Rajab 1448 start on the days the Mauritius Hilaal
 * Committee (Jummah Mosque) gave. Later ones are worked out from when the new moon can be seen from the
 * island (Yallop's rule), which gives the same day for all seven of those. People sight the moon, so a later
 * month can still turn out a day different; [text]'s adjust moves it.
 */
object IslamicDate {
    private val months = listOf(
        "Muharram", "Safar", "Rabi\u2019 al-Awwal", "Rabi\u2019 al-Thani", "Jumada al-Ula", "Jumada al-Akhirah",
        "Rajab", "Sha\u2019ban", "Ramadan", "Shawwal", "Dhul Qa\u2019dah", "Dhul Hijjah",
    )

    private val mois = listOf(
        "Mouharram", "Safar", "Rabi\u2019 al-Awwal", "Rabi\u2019 al-Thani", "Joumada al-Oula", "Joumada al-Akhira",
        "Rajab", "Chaabane", "Ramadan", "Chawwal", "Dhoul Qi\u2019da", "Dhoul Hijja",
    )

    /** 1 Muharram 1448 in Mauritius, then the length of each month after it: 0 is 29 days, 1 is 30. */
    private val first = Day.of(2026, 6, 17).epoch
    private const val LENGTHS = "001101111010000101111100100010111101001001011101010101010101010110" +
        "10101001011011010100101101101010010101110100100101111010100010110"
    private val starts: LongArray = LongArray(LENGTHS.length + 1).also { s ->
        s[0] = first
        for (i in LENGTHS.indices) s[i + 1] = s[i] + 29 + (LENGTHS[i] - '0')
    }

    /** Year, month and day of the month. */
    private fun mauritius(epoch: Long): Triple<Int, Int, Int>? {
        if (epoch < starts.first() || epoch >= starts.last()) return hijri(epoch)
        val i = starts.indexOfLast { it <= epoch }
        return Triple(1448 + i / 12, i % 12 + 1, (epoch - starts[i]).toInt() + 1)
    }

    fun text(day: Day, adjust: Int): String {
        val (y, m, d) = mauritius(day.epoch + adjust) ?: return "" // outside the years the calendar covers
        return "$d ${(if (Lang.french) mois else months)[m - 1]} $y"
    }
}
