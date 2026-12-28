package com.dailydua.tracker.ui

import com.dailydua.tracker.data.t
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.dailydua.tracker.platform.Updates
import com.dailydua.tracker.platform.appContext
import com.dailydua.tracker.platform.showMessage
import com.dailydua.tracker.ui.theme.DuaType
import com.dailydua.tracker.ui.theme.Tokens
import kotlinx.coroutines.launch

/** Looks for a new version when the app opens, and again when it comes back after a while. */
@Composable
fun UpdateCheck() {
    if (!Updates.SUPPORTED) return
    val context = appContext()
    val life by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val open = life.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(open) {
        if (open) {
            Updates.check(context)
            com.dailydua.tracker.platform.Posters.check(context)
        }
    }
}

/** The notice at the top of Today. t("Later", "Plus tard") hides it until the version after this one.
 * Settings shows it at the top [always], without t("Later", "Plus tard"). */
@Composable
fun UpdateCard(always: Boolean = false) {
    val info = Updates.available
    val context = appContext()
    val c = Tokens.colors
    var asking by remember { mutableStateOf(false) }
    AnimatedVisibility(
        visible = info != null && (always || info.release > Updates.later),
        enter = fadeIn(tween(260)) + expandVertically(tween(260)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(220)),
    ) {
        // Kept while the card slides away.
        val last = remember { arrayOf(info) }
        if (info != null) last[0] = info
        val shown = last[0] ?: return@AnimatedVisibility
        Column(
            Modifier
                .fillMaxWidth()
                .testTag("updateCard")
                .glassSurface(shape = RoundedCornerShape(24.dp), variant = GlassVariant.ELEVATED)
                .padding(16.dp),
        ) {
            Text(t("A new version is ready", "Une nouvelle version est prête"), style = DuaType.title, color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(shown.notes.firstOrNull() ?: "Version ${shown.version}", style = DuaType.body, color = c.inkMuted)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(t("Update", "Mettre à jour"), filled = true) { asking = true }
                if (!always) Pill(t("Later", "Plus tard"), filled = false) { Updates.notNow(context) }
            }
        }
    }
    if (asking) UpdateDialog { asking = false }
}

/** What is new, and what to do with the download. */
@Composable
fun UpdateDialog(onClose: () -> Unit) {
    val info = Updates.available ?: return
    val context = appContext()
    val c = Tokens.colors
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = c.surface200,
        title = { Text("Version ${info.version}", style = DuaType.title, color = c.ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                info.notes.forEach { Text("\u2022 $it", style = DuaType.body, color = c.ink, modifier = Modifier.padding(bottom = 6.dp)) }
                Spacer(Modifier.height(8.dp))
                Text(
                    t("Your browser downloads it. When it is done, open the file and tap Install or Update. Don\u2019t uninstall the app first. Your reminders, favourites and settings stay.", "Ton navigateur la télécharge. Une fois terminé, ouvre le fichier et touche Installer ou Mettre à jour. Ne désinstalle pas l’application avant. Tes rappels, favoris et réglages restent."),
                    style = DuaType.body, color = c.inkMuted,
                )
            }
        },
        confirmButton = { TextButton(onClick = { Updates.download(context); onClose() }) { Text(t("Download", "Télécharger"), color = c.brand) } },
        dismissButton = { TextButton(onClick = onClose) { Text(t("Not now", "Pas maintenant"), color = c.inkMuted) } },
    )
}

/** The version, in Settings, with a button that looks for a newer one. */
@Composable
fun AppVersion() {
    val info = Updates.available
    val context = appContext()
    val scope = rememberCoroutineScope()
    val c = Tokens.colors
    var asking by remember { mutableStateOf(false) }
    Text("Version ${Updates.version}", style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
    Spacer(Modifier.height(4.dp))
    Text(
        if (info != null) t("Version ${info.version} is ready to download.", "La version ${info.version} est prête à télécharger.") else t("A new version shows here and on the Today page.", "Une nouvelle version s’affiche ici et sur la page Aujourd’hui."),
        style = DuaType.caption, color = c.inkMuted,
    )
    Spacer(Modifier.height(12.dp))
    when {
        info != null -> Pill(t("Update", "Mettre à jour"), filled = true) { asking = true }
        else -> Pill(if (Updates.checking) t("Checking\u2026", "Vérification\u2026") else t("Check for updates", "Chercher une mise à jour"), filled = false) {
            scope.launch {
                val ok = Updates.check(context, force = true)
                if (!ok) showMessage(context, t("Could not check. Is the internet on?", "Vérification impossible. Internet est-il activé ?"))
                else if (Updates.available == null) showMessage(context, t("You have the latest version", "Tu as la dernière version"))
            }
        }
    }
    if (asking) UpdateDialog { asking = false }
}
