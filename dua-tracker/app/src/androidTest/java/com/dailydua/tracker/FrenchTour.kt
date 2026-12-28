package com.dailydua.tracker

import android.Manifest
import android.graphics.Bitmap
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import androidx.test.uiautomator.UiDevice
import com.dailydua.tracker.data.DuaRepository
import com.dailydua.tracker.data.Lang
import com.dailydua.tracker.data.Mushaf
import com.dailydua.tracker.data.PrayerTimes
import com.dailydua.tracker.data.SampleDuas
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/** Chooses French in Settings, walks through the screens, and goes back to English. Runs after [ScreenTour]. */
@RunWith(AndroidJUnit4::class)
class FrenchTour {
    @get:Rule(order = 0)
    val notifications: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS)

    @get:Rule(order = 1)
    val rule = createAndroidComposeRule<MainActivity>()

    private val inst get() = InstrumentationRegistry.getInstrumentation()

    private fun shell(cmd: String) = inst.uiAutomation.executeShellCommand(cmd).use { p -> FileInputStream(p.fileDescriptor).use { it.readBytes() } }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1200)
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        val f = File(File(inst.targetContext.getExternalFilesDir(null), "shots").apply { mkdirs() }, "$name.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shell("mkdir -p /data/local/tmp/shots")
        shell("cp ${f.absolutePath} /data/local/tmp/shots/$name.png")
    }

    private fun tab(name: String) { rule.onNodeWithContentDescription(name).performClick(); rule.waitForIdle() }
    private fun scrollTo(text: String) = rule.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText(text))
    private fun back() { UiDevice.getInstance(inst).pressBack(); rule.waitForIdle(); Thread.sleep(500) }

    @Test
    fun french() {
        val english = SampleDuas.all
        val surahs = Mushaf.all
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithContentDescription("Settings").assertExists() }.isSuccess }
        Thread.sleep(5000) // the opening salam
        try {
            rule.waitUntil(15_000) { tab("Settings"); rule.onAllNodesWithText("Français").fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) { shot("ERR_french"); throw e }
        rule.onAllNodesWithText("Français").onFirst().performClick()
        rule.waitUntil(8000) { Lang.french && rule.onAllNodesWithText("Réglages").fetchSemanticsNodes().isNotEmpty() }
        try {
            // Every dua is there in French, in the same order, with the same Arabic and sound.
            val none = setOf("rizq-halal", "ease-hardship", "protect-children", "newlyweds", "house-enter", "rain", "too-much-rain", "thunder", "break-fast", "toilet-leave")
            check(SampleDuas.all.size == english.size && Mushaf.all.map { it.id } == surahs.map { it.id })
            SampleDuas.all.zip(english).forEach { (f, e) ->
                check(f.id == e.id && f.arabic == e.arabic && f.audioAsset == e.audioAsset && f.repeat == e.repeat) { f.id }
                check(f.lines.map { it.arabic to it.startMs } == e.lines.map { it.arabic to it.startMs }) { "Lines of ${f.id}" }
                check(f.title.isNotBlank() && (f.lines.isNotEmpty() || f.translation.isBlank() == (f.id in none))) { "French of ${f.id}" }
                check(f.lines.count { it.translation.isBlank() } <= if (f.id == "khatm") 1 else 0) { "Lines without French in ${f.id}" }
            }
            check(PrayerTimes.clock(15 * 60 + 33) == "15:33")
            shot("fr_settings")
            scrollTo("Lecture"); shot("fr_settings2")
            scrollTo("À propos de l’application"); shot("fr_settings3")
            tab("Aujourd’hui"); shot("fr_today")
            scrollTo("Au réveil"); rule.onNodeWithText("Au réveil").performClick(); shot("fr_dua"); back()
            scrollTo("Dou’a à la fin du Coran"); shot("fr_today2")
            rule.onNodeWithText("Dou’a à la fin du Coran").performClick(); shot("fr_khatm"); back()
            scrollTo("À la rupture du jeûne"); rule.onNodeWithText("À la rupture du jeûne").performClick(); shot("fr_no_french_yet"); back()
            tab("Coran"); shot("fr_quran")
            tab("Favoris"); shot("fr_favourites")
            tab("Liste"); shot("fr_playlist")
        } finally {
            runBlocking { DuaRepository(inst.targetContext).setLanguage("en") }
        }
        rule.waitUntil(8000) { !Lang.french && rule.onAllNodesWithText("Playlist").fetchSemanticsNodes().isNotEmpty() }
        shot("fr_back_to_english")
    }
}
