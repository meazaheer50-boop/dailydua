package com.dailydua.tracker

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Walks through every screen in light and dark mode and saves a screenshot of each step to
 * /data/local/tmp/shots on the device. Used by the UI test workflow for a visual review.
 */
@RunWith(AndroidJUnit4::class)
class ScreenTour {
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private val device get() = UiDevice.getInstance(inst)

    private fun shell(cmd: String) {
        inst.uiAutomation.executeShellCommand(cmd).use { pfd ->
            FileInputStream(pfd.fileDescriptor).use { it.readBytes() }
        }
    }

    /** The slow CI emulator sometimes shows a system "isn't responding" dialog; press Wait. */
    private fun dismissSystemDialogs() {
        repeat(3) {
            val wait = device.findObject(androidx.test.uiautomator.By.text("Wait")) ?: return
            wait.click()
            Thread.sleep(400)
        }
    }

    private fun shot(name: String, settleMs: Long = 900, idle: Boolean = true) {
        dismissSystemDialogs()
        // While a recitation plays, the seek bar keeps moving, and a slow emulator never comes to rest.
        if (idle) rule.waitForIdle()
        Thread.sleep(settleMs)
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val dir = File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
        val f = File(dir, "$name.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shell("mkdir -p /data/local/tmp/shots")
        shell("cp ${f.absolutePath} /data/local/tmp/shots/$name.png")
    }

    private fun step(name: String, block: () -> Unit) {
        try {
            dismissSystemDialogs()
            block()
        } catch (t: Throwable) {
            android.util.Log.e("ScreenTour", "Step $name failed", t)
            shot("ERR_$name", idle = false)
            throw t
        }
    }

    private fun scrollTo(text: String) {
        rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text))
    }

    private fun back() {
        device.pressBack()
        rule.waitForIdle()
        Thread.sleep(500)
    }

    private fun tab(name: String) {
        rule.onNodeWithContentDescription(name).performClick()
        rule.waitForIdle()
    }

    @Test
    fun tour() {
        // The opening salam, caught while it is being written (no idle wait, it is animating).
        for ((name, at) in listOf("00a_salam_writing" to 700L, "00b_salam_written" to 1700L)) {
            Thread.sleep(if (name.endsWith("writing")) at else 1000L)
            inst.uiAutomation.takeScreenshot()?.let { bmp ->
                val f = File(File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }, "$name.png")
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                shell("mkdir -p /data/local/tmp/shots")
                shell("cp ${f.absolutePath} /data/local/tmp/shots/$name.png")
            }
        }
        // Then the first-launch notice about which surahs are included.
        rule.waitUntil(8000) { rule.onAllNodesWithText("Got it").fetchSemanticsNodes().isNotEmpty() }
        shot("00_intro", 600)
        rule.onNodeWithText("Got it").performClick()
        rule.waitForIdle()
        step("today") {
            shot("01_today_light", 1500)
            rule.onNodeWithTag("prayers").assertExists()
            scrollTo("Dua al-Qunoot")
            shot("02_today_recitations")
            scrollTo("Janazah prayer guide")
            shot("03_today_more")
        }
        step("janazah") {
            rule.onNodeWithText("Janazah prayer guide").performClick()
            shot("04_janazah_reader")
            rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
            shot("05_janazah_scrolled")
            back()
        }
        step("short_dua") {
            scrollTo("Upon waking up")
            rule.onNodeWithText("Upon waking up").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("Mark as done").fetchSemanticsNodes().isNotEmpty() }
            shot("06_short_dua_sheet")
            back()
        }
        step("adhkar_counter") {
            scrollTo("SubhanAllah")
            shot("06b_adhkar_section")
            rule.onAllNodesWithText("SubhanAllah").onFirst().performClick()
            rule.waitForIdle()
            repeat(5) { rule.onNodeWithTag("tapCounter").performClick() }
            repeat(3) { device.pressKeyCode(android.view.KeyEvent.KEYCODE_VOLUME_DOWN); Thread.sleep(250) }
            rule.waitForIdle()
            rule.onNodeWithText("8 of 33").assertExists()
            shot("06c_tap_counter", 900)
            // Screen off: the same key still counts.
            device.sleep()
            Thread.sleep(2500)
            // Injected keys skip the media session while asleep, so tools/press_volume.sh, running
            // beside the emulator, presses the hardware key four times when this file appears.
            shell("touch /data/local/tmp/press_volume")
            repeat(30) {
                Thread.sleep(1000)
                val waiting = inst.uiAutomation.executeShellCommand("ls /data/local/tmp").use { pfd ->
                    "press_volume" in String(FileInputStream(pfd.fileDescriptor).use { it.readBytes() })
                }
                if (!waiting) return@repeat
            }
            android.util.Log.w("ScreenTour", "screen still off=${!device.isScreenOn}")
            device.wakeUp()
            Thread.sleep(1000)
            shell("wm dismiss-keyguard")
            Thread.sleep(1500)
            rule.waitUntil(5000) { rule.onAllNodesWithText("12 of 33").fetchSemanticsNodes().isNotEmpty() }
            shot("06c2_after_screen_off", 900)
            back()
        }
        step("long_dua_sheet") {
            // A long dua with large text on a short screen: Close must stay on screen.
            // Bigger dots, not fewer: changing the size itself kills the emulator.
            shell("wm density 525")
            Thread.sleep(2500)
            scrollTo("Ayat al-Kursi")
            rule.onAllNodesWithText("Ayat al-Kursi").onFirst().performClick()
            rule.waitForIdle()
            shot("06d_ayat_kursi_short_screen", 1200)
            val close = rule.onNodeWithText("Close").fetchSemanticsNode()
            check(close.boundsInWindow.height >= close.size.height - 1) { "Close is cut off: ${close.boundsInWindow}" }
            // The top of the sheet must stay below the status bar.
            val res = inst.targetContext.resources
            val bar = res.getDimensionPixelSize(res.getIdentifier("status_bar_height", "dimen", "android"))
            val top = rule.onNodeWithTag("sheetHandle").fetchSemanticsNode().boundsInWindow.top
            check(top >= bar) { "Sheet is under the status bar: $top < $bar" }
            // The sheet says there is more text, a tap moves on, and the hint goes away at the end.
            fun more() = rule.onAllNodesWithTag("moreBelow").fetchSemanticsNodes().isNotEmpty()
            check(more()) { "No sign that the dua continues" }
            var taps = 0
            while (more() && taps < 12) {
                rule.onNodeWithTag("moreBelow").performClick()
                rule.waitForIdle()
                if (++taps == 1) shot("06d2_ayat_kursi_scrolled", 600)
            }
            check(!more()) { "The scroll hint never reaches the end" }
            shot("06d3_ayat_kursi_end", 600)
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()
            check(rule.onAllNodesWithText("Close").fetchSemanticsNodes().isEmpty()) { "Close did not close the sheet" }
            shell("wm density reset")
            Thread.sleep(2500)
            scrollTo("The three Quls")
            rule.onAllNodesWithText("The three Quls").onFirst().performClick()
            rule.waitForIdle()
            shot("06d4_three_quls", 1200)
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()
        }
        step("search") {
            rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("search"))
            rule.onNodeWithTag("search").performTextInput("mosque")
            shot("06d_search", 900)
            rule.onNodeWithContentDescription("Clear search").performClick()
            rule.waitForIdle()
        }
        step("tasbih") {
            scrollTo("Tasbih counter")
            rule.onNodeWithText("Tasbih counter").performClick()
            rule.waitForIdle()
            repeat(3) { rule.onNodeWithTag("tapCounter").performClick() }
            shot("06h_tasbih", 900)
            rule.onNodeWithText("Other").performClick()
            rule.onNodeWithTag("tasbihTarget").performTextInput("70")
            shot("06i_tasbih_own_target", 900)
            rule.onNodeWithText("Set target").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("3 of 70").fetchSemanticsNodes().isNotEmpty() }
            // The count is still there after closing the sheet.
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()
            rule.onNodeWithText("Tasbih counter").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("3 of 70").fetchSemanticsNodes().isNotEmpty() }
            check(inst.targetContext.getSharedPreferences("zikr", 0).getInt("tasbih", 0) == 3) { "Tasbih count was not saved" }
            shot("06j_tasbih_70", 900)
            rule.onNodeWithTag("tasbihReset").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("0 of 70").fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Close").performClick()
            rule.waitForIdle()
        }
        step("topics") {
            shot("06e_topics", 900)
            for ((topic, dua) in listOf("Adhan, wudu & prayer" to "Tashahhud", "Rain, wind & storms" to "When you hear thunder",
                "Illness & loss" to "When you feel pain", "Ramadan" to "Laylatul Qadr", "Success & guidance" to "Istikhara, for a decision")) {
                rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("topics"))
                rule.onAllNodesWithText(topic).onFirst().performScrollTo().performClick()
                rule.waitForIdle()
                shot("06f_" + topic.take(4).trim().lowercase(), 700)
                scrollTo(dua)
                rule.onNodeWithText(dua).performClick()
                rule.waitForIdle()
                shot("06g_" + topic.take(4).trim().lowercase(), 1200)
                rule.onNodeWithText("Close").performClick()
                rule.waitForIdle()
            }
            rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("topics"))
            rule.onNodeWithText("All").performScrollTo().performClick()
            rule.waitForIdle()
        }
        step("recitation") {
            scrollTo("Dua al-Qunoot")
            rule.onNodeWithText("Dua al-Qunoot").performClick()
            shot("07_qunoot_reader")
            rule.onNodeWithTag("play").performClick()
            Thread.sleep(6000)
            shot("08_qunoot_playing", idle = false)
            // The background reads this value to move with the voice.
            val samples = (0 until 40).map {
                Thread.sleep(100)
                val v = rule.runOnUiThread { com.dailydua.tracker.playback.AudioLevel.level }
                v
            }
            val report = "AUDIO_LEVEL max=${samples.max()} min=${samples.min()} avg=${samples.average()}"
            android.util.Log.i("ScreenTour", report)
            val dir = File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
            File(dir, "audio_level.txt").writeText(report)
            shell("mkdir -p /data/local/tmp/shots")
            shell("cp ${dir.absolutePath}/audio_level.txt /data/local/tmp/shots/audio_level.txt")
            back()
            shot("09_today_mini_player")
        }
        step("quran") {
            tab("Quran")
            shot("10_quran_tab")
            rule.onAllNodesWithText("Benefits").onFirst().performClick()
            shot("10b_quran_benefits", 1200)
            rule.onAllNodesWithText("Benefits").onFirst().performClick()
            rule.onAllNodesWithText("Start reading").onFirst().performClick()
            shot("11_text_reader", 2000)
            rule.onNodeWithTag("sizeUp").performClick()
            rule.onNodeWithTag("sizeUp").performClick()
            rule.onNodeWithTag("sizeUp").performClick()
            shot("11c_text_larger", 1200)
            rule.onNodeWithTag("favorite").performClick()
            shot("11d_favourited", 800)
            rule.onNodeWithTag("repeat").performClick()
            shot("11f_repeat_menu", 800)
            back()
            rule.onNodeWithTag("setReminder").performClick()
            shot("11e_reminder_from_reader", 1200)
            rule.onNodeWithText("Cancel").performClick()
            rule.onNodeWithTag("sizeDown").performClick()
            rule.onNodeWithTag("sizeDown").performClick()
            rule.onNodeWithTag("sizeDown").performClick()
            rule.onNodeWithTag("englishToggle").performClick()
            shot("11a_text_english", 1500)
            rule.onNodeWithTag("englishToggle").performClick()
            rule.onNodeWithTag("fullscreen").performClick()
            shot("11b_fullscreen", 1500)
            rule.onNodeWithTag("exitFullscreen").performClick()
            rule.onNodeWithTag("verseToggle").performClick()
            shot("11_mushaf_page1", 2000)
            rule.onRoot().performTouchInput { swipeRight(startX = width * 0.3f, endX = width * 0.75f) }
            shot("12_mushaf_page2", 1500)
            rule.onRoot().performTouchInput { swipeRight(startX = width * 0.3f, endX = width * 0.75f) }
            shot("12b_mushaf_page3", 1500)
            rule.onNodeWithTag("pageStyle").performClick()
            shot("12c_mushaf_lined", 2000)
            // Switching style, however often, must never fall back to the text view.
            repeat(4) {
                rule.onNodeWithTag("pageStyle").performClick()
                Thread.sleep(700)
                rule.onNodeWithTag("pageStyle").assertExists()
                rule.onNodeWithText("English").assertDoesNotExist()
            }
            rule.onNodeWithTag("toneToggle").performClick()
            shot("12d_tone_next", 900)
            rule.onNodeWithTag("toneToggle").performClick()
            shot("12e_tone_next2", 900)
            rule.onNodeWithTag("toneToggle").performClick()
            back()
            shot("13_quran_continue")
            scrollTo("The 99 Names of Allah")
            rule.onNodeWithText("Read the names").performClick()
            shot("13b_names_reader", 1500)
            back()
            tab("Favourites")
            shot("13c_favourites_tab", 1500)
            rule.onNodeWithTag("favFilter").performClick()
            shot("13c1_fav_filter_menu", 700)
            rule.onNodeWithText("Surahs").performClick()
            shot("13c2_fav_surahs", 1000)
            tab("Quran")
            // A surah whose pages are set by tools/mushaf_pages.py.
            scrollTo("Surah Al-Kahf")
            rule.onAllNodesWithText("Surah Al-Kahf").onFirst().performClick()
            // Another surah opens in the same view and style that were left on.
            rule.waitUntil(5000) { rule.onAllNodesWithTag("pageStyle").fetchSemanticsNodes().isNotEmpty() }
            shot("13e_kahf_pages", 2000)
            rule.onNodeWithTag("pageStyle").performClick()
            shot("13f_kahf_clean", 2000)
            rule.onNodeWithTag("verseToggle").performClick()
            rule.waitForIdle()
            // The text view reopens at the verse where reading stopped, in Arabic and with English.
            fun continueLabel() = rule.onAllNodesWithText("Continue · verse", substring = true).fetchSemanticsNodes().firstOrNull()
                ?.config?.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.joinToString("") ?: "none"
            repeat(4) {
                rule.onNodeWithTag("surahText").performTouchInput { swipeUp() }
                Thread.sleep(900)
            }
            shot("13g_kahf_text_left", 900)
            back()
            val left = continueLabel()
            rule.onNodeWithText("Continue · verse", substring = true).performScrollTo()
            shot("13h_continue_verse", 900)
            rule.onNodeWithText("Continue · verse", substring = true).performClick()
            shot("13i_kahf_text_resumed", 1800)
            rule.onNodeWithTag("englishToggle").performClick()
            shot("13j_kahf_english_same_verse", 1500)
            rule.onNodeWithTag("englishToggle").performClick()
            Thread.sleep(1500)
            back()
            val again = continueLabel()
            android.util.Log.w("ScreenTour", "continue label: $left then $again")
            check(left != "none" && left == again) { "Reading place moved: $left then $again" }
            // The short surahs, in both page styles and with their audio.
            for ((id, name) in listOf("fatihah" to "Surah Al-Fatihah", "baqarah" to "Last verses of Al-Baqarah", "kafirun" to "Surah Al-Kafirun", "falaq" to "Surah Al-Falaq")) {
                scrollTo(name)
                rule.onAllNodesWithText(name).onFirst().performScrollTo().performClick()
                shot("13k_${id}_text", 1500)
                rule.onNodeWithTag("verseToggle").performClick()
                rule.waitUntil(5000) { rule.onAllNodesWithTag("pageStyle").fetchSemanticsNodes().isNotEmpty() }
                shot("13l_${id}_clean", 1500)
                rule.onNodeWithTag("pageStyle").performClick()
                shot("13m_${id}_lined", 1500)
                rule.onNodeWithTag("pageStyle").performClick()
                rule.onNodeWithTag("verseToggle").performClick()
                back()
            }
        }
        step("playlist") {
            tab("Playlist")
            shot("14_playlist_empty")
            rule.onNodeWithText("Add all").performClick()
            shot("15_playlist_filled")
            rule.onNodeWithText("Play all", substring = true).performClick()
            Thread.sleep(2500)
            shot("16_playlist_playing")
        }
        step("notification") {
            device.openNotification()
            Thread.sleep(2500)
            shot("17_notification_shade", 300)
            back()
        }
        step("settings") {
            // A new version: the notice on Today, what it says, and the row in Settings.
            tab("Today")
            android.util.Log.w("ScreenTour", "Update check answered: ${kotlinx.coroutines.runBlocking { com.dailydua.tracker.platform.Updates.check(inst.targetContext, force = true) }}")
            val next = com.dailydua.tracker.platform.Updates.parse(
                """{"release":999,"version":"9.9","notes":["Three more surahs to read and listen to.","Small fixes."],"url":"https://github.com/meazaheer50-boop/dailydua/releases/download/dua-tracker-latest/DailyDua.apk"}""",
            )
            check(next != null && com.dailydua.tracker.platform.Updates.parse("{\"release\":999,\"version\":\"9\",\"notes\":[],\"url\":\"https://example.com/x.apk\"}") == null)
            rule.runOnUiThread { com.dailydua.tracker.platform.Updates.available = next }
            rule.waitForIdle()
            rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag("updateCard"))
            rule.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeDown() }
            shot("17u_update_notice", 1200)
            rule.onNodeWithText("Update").performClick()
            shot("17v_update_dialog")
            rule.onNodeWithText("Not now").performClick()
            rule.onNodeWithText("Later").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithTag("updateCard").fetchSemanticsNodes().isEmpty() }
            tab("Settings")
            rule.onNodeWithTag("updateCard").performScrollTo()
            shot("17w0_settings_top_notice")
            rule.onNodeWithText("Version 9.9 is ready to download.").performScrollTo()
            shot("17w_update_settings")
            rule.runOnUiThread { com.dailydua.tracker.platform.Updates.available = null }
            rule.waitForIdle()
            shot("17x_settings_version")
            // A poster fetched from the download page, as people would get one. Closed once, it stays away.
            val posters = com.dailydua.tracker.platform.Posters
            repeat(2) { n ->
                kotlinx.coroutines.runBlocking { posters.check(inst.targetContext, "poster-test.json", force = true) }
                if (n == 0) {
                    rule.waitUntil(20_000) { rule.onAllNodesWithTag("poster").fetchSemanticsNodes().isNotEmpty() }
                    shot("17y_poster", 1200)
                    rule.onNodeWithText("Close").performClick()
                    rule.waitForIdle()
                }
                check(posters.current == null) { "The poster came back" }
            }
            rule.onNodeWithText("Appearance").performScrollTo()
            shot("18_settings_light")
            scrollTo("+ Add a custom reminder")
            shot("19_settings_reminders")
            rule.onNodeWithText("+ Add a custom reminder").performClick()
            shot("20_reminder_dialog")
            rule.onNodeWithContentDescription("Choose a dua").performClick()
            shot("20b_reminder_dropdown", 1000)
            back()
            rule.onNodeWithText("Cancel").performClick()
            // Shafi'i is chosen until the user picks Hanafi.
            check(com.dailydua.tracker.data.Settings().earlyAsr) { "Asr should start at the Shafi'i time" }
            rule.onNodeWithText("Hanafi").performScrollTo()
            shot("20b2_asr_setting", 700)
            rule.onNodeWithText("Hanafi").performClick()
            shot("20b2_asr_hanafi", 700)
            rule.onNodeWithText("Shafi\u2019i").performScrollTo().performClick()
            // The switch takes the prayer times off Today and brings them back.
            rule.onNodeWithText("Prayer times").performScrollTo().performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("Hanafi").fetchSemanticsNodes().isEmpty() }
            shot("20b3_prayers_off", 700)
            tab("Today")
            rule.waitUntil(5000) { rule.onAllNodesWithTag("prayers").fetchSemanticsNodes().isEmpty() }
            shot("20b4_today_without_prayers", 700)
            // So does the switch for the "Daily remembrance" card, and it is still off after both are gone.
            tab("Settings")
            rule.onNodeWithText("Daily remembrance").performScrollTo().performClick()
            shot("20b5_remembrance_switch", 700)
            tab("Today")
            rule.waitUntil(5000) { rule.onAllNodesWithText("duas done", substring = true).fetchSemanticsNodes().isEmpty() }
            shot("20b6_today_only_duas", 700)
            tab("Settings")
            rule.onNodeWithText("Daily remembrance").performScrollTo().performClick()
            tab("Today")
            rule.waitUntil(5000) { rule.onAllNodesWithText("duas done", substring = true).fetchSemanticsNodes().isNotEmpty() }
            tab("Settings")
            rule.onNodeWithText("Prayer times").performScrollTo().performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithText("Hanafi").fetchSemanticsNodes().isNotEmpty() }
            // Moving the Islamic date in Settings shows on Today.
            scrollTo("Islamic date")
            rule.onNodeWithText("\u22121").performScrollTo().performClick()
            shot("20c_islamic_date", 900)
            tab("Today")
            rule.waitForIdle()
            shot("20d_today_islamic_date", 900)
            val expected = com.dailydua.tracker.data.IslamicDate.text(com.dailydua.tracker.data.Day.today(), -1)
            rule.onAllNodesWithText(expected, substring = true).onFirst().assertExists()
            for (n in -40000L..40000L step 37) {
                val real = java.time.LocalDate.ofEpochDay(n)
                val day = com.dailydua.tracker.data.Day(n)
                check(day.toString() == real.toString() && com.dailydua.tracker.data.Day.parse(real.toString()) == day) { "Wrong date: $day, $real" }
                check(day.short() == real.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH))) { "Wrong date: ${day.short()}" }
            }
            check(com.dailydua.tracker.data.IslamicDate.text(com.dailydua.tracker.data.Day.of(2026, 6, 17), 0) == "1 Muharram 1448")
            // The month starts given by the Mauritius Hilaal Committee, and one worked out.
            for ((d, want) in listOf(
                Triple(2026, 7, 16) to "1 Safar 1448", Triple(2026, 9, 13) to "1 Rabi\u2019 al-Thani 1448", Triple(2026, 11, 11) to "1 Jumada al-Akhirah 1448",
                Triple(2026, 12, 11) to "1 Rajab 1448", Triple(2026, 12, 27) to "17 Rajab 1448", Triple(2027, 2, 9) to "1 Ramadan 1448",
            )) com.dailydua.tracker.data.IslamicDate.text(com.dailydua.tracker.data.Day.of(d.first, d.second, d.third), 0).let { check(it == want) { "$it, not $want" } }
            // Start times against the Jummah Mosque's website: all of 27 Dec 2026, sehri and iftar of 29 Nov.
            val pt = com.dailydua.tracker.data.PrayerTimes
            fun hm(h: Int, m: Int) = h * 60 + m
            pt.of(com.dailydua.tracker.data.Day.of(2026, 12, 27)).let {
                check(it == com.dailydua.tracker.data.PrayerDay(hm(4, 4), hm(4, 14), hm(5, 30), hm(12, 17), hm(16, 50), hm(18, 54), hm(20, 13))) { "Prayer times: $it" }
            }
            pt.of(com.dailydua.tracker.data.Day.of(2026, 12, 27), earlyAsr = true).asr.let { check(it in hm(15, 30)..hm(15, 50)) { "Shafi'i Asr: $it" } }
            pt.of(com.dailydua.tracker.data.Day.of(2026, 11, 29)).let { check(it.sehriEnds == hm(3, 56) && it.maghrib == hm(18, 38)) { "Prayer times: $it" } }
            for (n in 0L..4000L) pt.of(com.dailydua.tracker.data.Day(20800 + n)).let { p ->
                val t = listOf(p.sehriEnds, p.fajr, p.sunrise, p.zohr, p.asr, p.maghrib, p.esha)
                check(t == t.sorted() && p.fajr in 240..345 && p.maghrib in 1055..1145) { "Day $n: $p" }
            }
            tab("Settings")
            rule.onNodeWithText("0").performScrollTo().performClick()
        }
        step("dark") {
            scrollTo("Dark")
            rule.onNodeWithText("Dark").performClick()
            shot("21_settings_dark", 1200)
            // Every background design, seen behind the Today page. The previews sit in a row inside the
            // page, so bring the row into view first, then the design within it.
            for ((id, name) in com.dailydua.tracker.ui.backgroundDesigns) {
                rule.onNodeWithText("Appearance").performScrollTo()
                rule.onNodeWithTag("design_$id").performScrollTo().performClick()
                rule.waitForIdle()
                // The choice is saved first and shown after that.
                rule.waitUntil(5000) { runCatching { rule.onNodeWithTag("design_$id").assertIsSelected() }.isSuccess }
                if (id == "dunes") shot("21b_design_previews", 900)
                tab("Today")
                shot("d_" + name.lowercase().replace(' ', '_'), 700)
                tab("Settings")
            }
            // A few in the light theme, where a dark picture could hide dark text.
            rule.onNodeWithText("Light").performScrollTo().performClick()
            for (id in listOf("kaaba", "quds", "sakura", "layl", "hilal", "hilal0", "plain")) {
                rule.onNodeWithText("Appearance").performScrollTo()
                rule.onNodeWithTag("design_$id").performScrollTo().performClick()
                rule.waitUntil(5000) { runCatching { rule.onNodeWithTag("design_$id").assertIsSelected() }.isSuccess }
                tab("Today")
                shot("e_light_$id", 700)
                tab("Settings")
            }
            rule.onNodeWithText("Dark").performScrollTo().performClick()
            for (gone in listOf("Silk", "Dome", "Embers", "Veil", "Contour")) check(rule.onAllNodesWithText(gone).fetchSemanticsNodes().isEmpty()) { "$gone is still in the list" }
            rule.onNodeWithText("Appearance").performScrollTo()
            rule.onNodeWithTag("design_dunes").performScrollTo().performClick()
            rule.waitForIdle()
            tab("Today")
            shot("22_today_dark", 1500)
            scrollTo("Surah Al-Mulk")
            rule.onNodeWithText("Surah Al-Mulk").performClick()
            shot("23_mulk_reader_dark")
            back()
            tab("Quran")
            shot("24_quran_dark")
            rule.onAllNodesWithText("Surah Al-Waqi’ah").onFirst().performClick()
            shot("25_mushaf_dark", 2000)
            back()
            tab("Playlist")
            shot("26_playlist_dark")
        }
        step("close_player") {
            rule.onNodeWithContentDescription("Close player").performClick()
            rule.waitUntil(5000) { rule.onAllNodesWithContentDescription("Close player").fetchSemanticsNodes().isEmpty() }
            check(com.dailydua.tracker.playback.PlayerHub.state.value.mediaId == null) { "The player still holds a track" }
            shot("27_player_closed")
            device.openNotification()
            Thread.sleep(2500)
            shot("27b_notification_gone", 300)
            back()
            // It plays again after being closed.
            tab("Today")
            scrollTo("Surah Al-Falaq")
            rule.onNodeWithText("Surah Al-Falaq").performClick()
            rule.onNodeWithTag("play").performClick()
            rule.waitUntil(8000) { com.dailydua.tracker.playback.PlayerHub.state.value.isPlaying }
            back()
            shot("28_player_again")
        }
        step("name_and_icon") {
            // The icon and name as Android draws them on the home screen.
            val pm = inst.targetContext.packageManager
            val info = inst.targetContext.applicationInfo
            check(pm.getApplicationLabel(info).toString() == "Tam\u0101m") { "The app is called " + pm.getApplicationLabel(info) }
            val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            pm.getApplicationIcon(info).apply { setBounds(0, 0, 512, 512); draw(android.graphics.Canvas(bmp)) }
            val dir = File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }
            val f = File(dir, "29_app_icon.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            shell("cp ${f.absolutePath} /data/local/tmp/shots/29_app_icon.png")
        }
    }
}
