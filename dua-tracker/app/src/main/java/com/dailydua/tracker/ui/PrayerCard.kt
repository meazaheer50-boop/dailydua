package com.dailydua.tracker.ui

import com.dailydua.tracker.data.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import com.dailydua.tracker.data.PrayerTimes
import com.dailydua.tracker.platform.nowMillis
import com.dailydua.tracker.ui.theme.DuaType
import com.dailydua.tracker.ui.theme.Tokens

/** When each prayer begins today in Mauritius, with the next one picked out. */
@Composable
fun PrayerCard(earlyAsr: Boolean) {
    val c = Tokens.colors
    var millis by remember { mutableStateOf(nowMillis()) }
    val life by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val open = life.isAtLeast(Lifecycle.State.STARTED)
    // Moves on with the clock, once a minute, while the app is on the screen.
    LaunchedEffect(open) {
        while (open) {
            millis = nowMillis()
            kotlinx.coroutines.delay(60_000 - millis.mod(60_000L) + 50)
        }
    }
    val (day, minute) = PrayerTimes.now(millis)
    val today = remember(day, earlyAsr) { PrayerTimes.of(day, earlyAsr) }
    val tomorrow = remember(day, earlyAsr) { PrayerTimes.of(day.plusDays(1), earlyAsr) }
    val next = today.all.indexOfFirst { it.second > minute }
    // After Esha begins, the next one is tomorrow's Fajr, so the row shows tomorrow.
    val shown = if (next < 0) tomorrow else today
    val (name, at) = shown.all[next.coerceAtLeast(0)]
    val left = at - minute + if (next < 0) 1440 else 0
    Column(
        Modifier
            .fillMaxWidth()
            .testTag("prayers")
            .glassSurface(shape = RoundedCornerShape(24.dp), variant = GlassVariant.FROST)
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            Text(t("Prayer times in Mauritius, now ${PrayerTimes.clock(minute)}", "Heures de prière à Maurice, il est ${PrayerTimes.clock(minute)}"), style = DuaType.caption, color = c.inkMuted)
            Text(t("$name at ${PrayerTimes.clock(at)}", "$name à ${PrayerTimes.clock(at)}"), style = DuaType.title, color = c.ink)
            Text(if (next < 0) t("Tomorrow, in ${span(left)}", "Demain, dans ${span(left)}") else t("In ${span(left)}", "Dans ${span(left)}"), style = DuaType.caption.copy(fontWeight = FontWeight.SemiBold), color = c.brand)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            shown.all.forEachIndexed { i, (label, time) ->
                val on = i == next.coerceAtLeast(0)
                Column(
                    Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                        .background(if (on) c.brand else Color.Transparent, RoundedCornerShape(16.dp))
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val clock = PrayerTimes.clock(time).split(' ')
                    Text(label, style = DuaType.caption.copy(fontSize = 12.sp), color = if (on) c.onBrand else c.inkMuted, maxLines = 1, softWrap = false)
                    Text(clock[0], style = DuaType.body.copy(fontWeight = FontWeight.Bold), color = if (on) c.onBrand else c.ink, maxLines = 1, softWrap = false)
                    if (clock.size > 1) Text(clock[1], style = DuaType.caption.copy(fontSize = 11.sp), color = if (on) c.onBrand else c.inkMuted, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            t("Sehri ends ${PrayerTimes.clock(shown.sehriEnds)}. Sunrise ${PrayerTimes.clock(shown.sunrise)}.", "Fin du sehri ${PrayerTimes.clock(shown.sehriEnds)}. Lever du soleil ${PrayerTimes.clock(shown.sunrise)}."),
            style = DuaType.caption, color = c.inkMuted, textAlign = TextAlign.Start,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

private fun span(m: Int): String = listOfNotNull(
    (m / 60).takeIf { it > 0 }?.let { "$it h" },
    (m % 60).takeIf { it > 0 || m == 0 }?.let { "$it min" },
).joinToString(" ")
