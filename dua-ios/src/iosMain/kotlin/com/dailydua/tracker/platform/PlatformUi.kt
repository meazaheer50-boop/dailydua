package com.dailydua.tracker.platform

import com.dailydua.tracker.data.t
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import com.dailydua.tracker.playback.ZikrCounter

val COUNTER_HINT get() = t("Tap the circle for each one. The screen stays on while you count.", "Touche le cercle à chaque fois. L’écran reste allumé pendant que tu comptes.")

// iPhone backups include the app's saved settings, so there is no backup file to manage.
val SAVED_NOTE get() = t("Your reminders, favourites, playlist and settings are saved on this phone. If you use iCloud Backup, they are part of it.", "Tes rappels, favoris, liste et réglages sont enregistrés sur ce téléphone. Si tu utilises la sauvegarde iCloud, ils en font partie.")

/** Sheets reach the bottom edge, behind the home bar, as iPhone sheets do. */
const val SHEET_TO_EDGE = true

fun backupNeedsAccess(): Boolean = false

@Composable
fun BackupAccessPrompt() = Unit

@Composable
fun ExactAlarmHint() = Unit

@Composable
fun RestoreBackup() = Unit

@Composable
fun LightIconsOverSheet() = DisposableEffect(Unit) {
    StatusBar.sheet(true)
    onDispose { StatusBar.sheet(false) }
}

/** iPhones do not give apps the volume button, or let them count with the screen off, so only the reset is kept. */
@Composable
fun ScreenOffCounting(id: String, title: String, total: Int) = DisposableEffect(id, total) {
    if (ZikrCounter.count(id) >= total) ZikrCounter.reset(id)
    onDispose { }
}

/** The screen stays on while counting; taps do the counting. */
@Composable
fun VolumeDownCounts(onPress: () -> Unit) = KeepScreenOn(true)
