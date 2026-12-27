package com.dailydua.tracker

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import com.dailydua.tracker.data.DuaRepository
import com.dailydua.tracker.data.SampleDuas
import com.dailydua.tracker.playback.PlayerHub
import com.dailydua.tracker.ui.Film
import com.dailydua.tracker.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/** Every screen of the promo film, each on black and on white so it can be cut out exactly. */
@RunWith(AndroidJUnit4::class)
class FilmShots {
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val device get() = UiDevice.getInstance(inst)
    private val repo by lazy { DuaRepository(inst.targetContext.applicationContext) }

    private fun shell(cmd: String) = inst.uiAutomation.executeShellCommand(cmd).use { pfd -> FileInputStream(pfd.fileDescriptor).use { String(it.readBytes()) } }
    private fun demo(args: String) = shell("am broadcast -a com.android.systemui.demo $args")

    private fun grab(name: String) {
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val f = File(File(inst.targetContext.getExternalFilesDir(null), "film").apply { mkdirs() }, "$name.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shell("mkdir -p /data/local/tmp/film"); shell("cp ${f.absolutePath} /data/local/tmp/film/$name.png"); f.delete()
    }

    private fun shot(name: String, settle: Long = 500) {
        for ((k, col) in listOf("k" to Color.Black, "w" to Color.White)) {
            rule.runOnUiThread { Film.matte = col }
            rule.waitForIdle(); Thread.sleep(if (k == "k") settle else 350)
            grab("${name}_$k")
        }
    }

    private fun part(name: String, block: () -> Unit) {
        try { block(); android.util.Log.w("FilmShots", "ok $name") } catch (t: Throwable) {
            android.util.Log.e("FilmShots", "part $name failed", t); runCatching { grab("ERR_$name") }
            repeat(2) { runCatching { if (rule.onAllNodesWithContentDescription("Settings").fetchSemanticsNodes().isEmpty()) device.pressBack(); Thread.sleep(700) } }
        }
    }

    private fun set(block: suspend DuaRepository.() -> Unit) { runBlocking { repo.block() }; Thread.sleep(500); rule.waitForIdle(); Thread.sleep(500) }
    private fun scrollTo(t: String) = rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(t))
    private fun tab(n: String) { rule.onNodeWithContentDescription(n).performClick(); rule.waitForIdle(); Thread.sleep(1500) }
    private fun back() { device.pressBack(); rule.waitForIdle(); Thread.sleep(700) }
    private fun size(h: Int?) { shell(if (h == null) "wm size reset" else "wm size 1080x$h"); Thread.sleep(3000); demo("-e command clock -e hhmm 0941"); rule.waitForIdle(); Thread.sleep(600) }

    /** The Today page with the prayer times, on Sat 26 Dec 2026 at 9:41 in Mauritius (the workflow sets the clock). */
    @Test
    fun prayers() {
        shell("settings put global sysui_demo_allowed 1"); demo("-e command enter"); demo("-e command clock -e hhmm 0941")
        demo("-e command notifications -e visible false"); demo("-e command battery -e level 100 -e plugged false"); demo("-e command network -e wifi show -e level 4 -e mobile hide")
        rule.waitUntil(15000) { rule.onAllNodesWithText("Got it").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Got it").performClick(); rule.waitForIdle()
        set { setTheme(ThemeMode.DARK) }
        shot("today_p", 1500)
        set { setPrayerTimes(false) }
        shot("today_np", 1500)
    }

    @Test
    fun film() {
        shell("settings put global sysui_demo_allowed 1"); demo("-e command enter"); demo("-e command clock -e hhmm 0941")
        demo("-e command notifications -e visible false"); demo("-e command battery -e level 100 -e plugged false"); demo("-e command network -e wifi show -e level 4 -e mobile hide")
        rule.waitUntil(15000) { rule.onAllNodesWithText("Got it").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Got it").performClick(); rule.waitForIdle()

        for (dark in listOf(true, false)) {
            val th = if (dark) "d" else "l"
            set { setTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT) }
            part("today_$th") { shot("today_$th", 1500) }
            part("settings_$th") { tab("Settings"); shot("settings_$th", 1500) }
            part("tabback_$th") { tab("Today") }
        }
        set { setTheme(ThemeMode.DARK) }

        part("colours") {
            for (id in listOf("ocean", "dusk", "twilight", "rose")) {
                set { setBackground(id) }
                shot("today_$id"); tab("Settings"); shot("settings_$id", 1500); tab("Today")
            }
        }
        set { setBackground("emerald") }

        part("designs") {
            tab("Settings")
            for (id in listOf("kaaba", "madinah", "quds", "lanterns", "sakura", "palms")) {
                rule.onNodeWithTag("design_$id").performScrollTo().performClick(); Thread.sleep(900)
                shot("design_$id", 1000)
            }
            set { setDesign("dunes") }
            tab("Today")
        }

        part("sheet") {
            scrollTo("Upon waking up"); rule.onNodeWithText("Upon waking up").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("Mark as done").fetchSemanticsNodes().isNotEmpty() }
            shot("sheet_waking", 1000)
            rule.onNodeWithText("Mark as done").performClick(); rule.waitForIdle(); Thread.sleep(900)
            shot("today_done1", 1000)
        }
        part("done") {
            set { val d = com.dailydua.tracker.data.Day.today(); SampleDuas.all.filter { it.category == null }.drop(1).take(2).forEach { x -> toggleDone(d, x.id) } }
            shot("today_done3", 1000)
        }

        part("reader") {
            scrollTo("Surah Al-Falaq"); shot("today_listen")
            rule.onNodeWithText("Surah Al-Falaq").performClick(); rule.waitForIdle(); shot("falaq_0", 1000)
            val falaq = SampleDuas.all.first { it.id == "falaq" }
            falaq.lines.forEachIndexed { i, l ->
                rule.runOnUiThread { PlayerHub.film(PlayerHub.PState(mediaId = "falaq", isPlaying = true, positionMs = l.startMs + 700, durationMs = 33000, queueIds = listOf("falaq"))) }
                rule.waitForIdle(); Thread.sleep(500)
                shot("falaq_${i + 1}", 700)
            }
            rule.runOnUiThread { PlayerHub.film(PlayerHub.PState()) }
            back()
        }

        part("mushaf") {
            tab("Quran"); shot("quran", 1000)
            rule.onAllNodesWithText("Start reading").onFirst().performClick(); rule.waitForIdle()
            set { setArabicSize(32) }
            shot("text_32", 1500); set { setArabicSize(40) }; shot("text_40"); set { setArabicSize(48) }; shot("text_48"); set { setArabicSize(32) }
            rule.onNodeWithTag("englishToggle").performClick(); shot("text_en", 1000); rule.onNodeWithTag("englishToggle").performClick()
            rule.onNodeWithTag("verseToggle").performClick(); shot("mushaf_1", 1500)
            for (p in 2..3) { rule.onRoot().performTouchInput { swipeRight(startX = width * 0.3f, endX = width * 0.75f) }; Thread.sleep(700); shot("mushaf_$p", 900) }
            rule.onNodeWithTag("pageStyle").performClick(); shot("mushaf_lined", 1500)
            back(); tab("Today")
        }

        part("counter") {
            scrollTo("SubhanAllah"); rule.onAllNodesWithText("SubhanAllah").onFirst().performClick(); rule.waitForIdle()
            shot("count_00", 1000)
            for (n in 1..12) { rule.onNodeWithTag("tapCounter").performClick(); Thread.sleep(500); shot("count_%02d".format(n), 500) }
            rule.onNodeWithText("Close").performClick(); rule.waitForIdle()
        }

        part("reminder") {
            tab("Settings")
            rule.onNodeWithText("+ Add a custom reminder").performScrollTo(); Thread.sleep(500); shot("settings_rem", 800)
            rule.onNodeWithText("+ Add a custom reminder").performClick(); shot("rem_0", 1000)
            rule.onNode(hasSetTextAction()).performTextInput("Before sleeping"); device.pressBack(); Thread.sleep(900); shot("rem_1", 900)
            repeat(14) { rule.onNodeWithContentDescription("Increase hour", useUnmergedTree = false).performClick() }
            shot("rem_2")
        }
        part("reminder2") {
            for (d in listOf("Sa", "Su")) { rule.onNodeWithText(d).performClick() }
            shot("rem_3")
            rule.onNodeWithContentDescription("Choose a dua").performClick(); rule.waitForIdle(); Thread.sleep(500); shot("rem_4")
            rule.onAllNodesWithText("Before sleeping").onLast().performClick(); rule.waitForIdle(); shot("rem_5")
            rule.onNodeWithText("Save").performClick(); rule.waitForIdle(); Thread.sleep(700); shot("rem_saved", 900)
        }
        part("tab2") { tab("Today") }

        // The whole Settings page and the whole Today page on a very tall screen, to scroll through smoothly.
        part("tall") {
            size(5200)
            shot("tall_today", 2500)
            tab("Settings"); shot("tall_settings", 2500)
            set { setArabicSize(26) }; shot("tall_a26"); set { setArabicSize(40) }; shot("tall_a40")
            set { setShowTransliteration(false) }; shot("tall_notrans"); set { setShowTranslation(false) }; shot("tall_nomeaning")
            set { setShowTransliteration(true) }; set { setShowTranslation(true) }
        }
        size(null)
        part("fav") {
            tab("Today"); set { for (id in listOf("falaq", "ayat-kursi", "mulk")) if (SampleDuas.all.any { it.id == id }) toggleFavorite(id) }
            tab("Favourites"); shot("favs", 1000)
        }
    }
}
