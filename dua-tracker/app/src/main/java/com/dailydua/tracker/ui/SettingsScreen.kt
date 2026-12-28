package com.dailydua.tracker.ui

import com.dailydua.tracker.data.t
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.Icons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import com.dailydua.tracker.data.two
import com.dailydua.tracker.platform.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import com.dailydua.tracker.data.Reminder
import com.dailydua.tracker.data.SampleDuas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dailydua.tracker.data.Settings
import com.dailydua.tracker.ui.theme.DuaType
import com.dailydua.tracker.ui.theme.ThemeMode
import com.dailydua.tracker.ui.theme.Tokens

private val sizeOptions get() = listOf(t("Small", "Petit") to 26, t("Medium", "Moyen") to 32, t("Large", "Grand") to 40)

@Composable
fun SettingsScreen(ui: UiState, vm: DuaViewModel) {
    val c = Tokens.colors
    val settings = ui.settings
    var editing by remember { mutableStateOf<Reminder?>(null) }
    val ask = LocalAskNotifications.current
    val animatedArabicSize by animateIntAsState(
        targetValue = settings.arabicSize,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "previewArabicSize",
    )

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 24.dp),
    ) {
        StaggeredEntrance(index = 0) {
            Column {
                Text(t("Make it yours", "À ta façon"), style = DuaType.caption, color = c.inkMuted)
                Text(t("Settings", "Réglages"), style = DuaType.displayMd, color = c.ink)
                if (com.dailydua.tracker.platform.Updates.available != null) Spacer(Modifier.height(16.dp))
                UpdateCard(always = true)
            }
        }

        StaggeredEntrance(index = 1) {
            Column {
                // The names of the languages stay in their own language, so anyone can find theirs.
                Group(t("Language", "Langue")) {
                    Padded {
                        Segmented(
                            listOf(t("Phone", "Téléphone"), "English", "Français"),
                            listOf("", "en", "fr").indexOf(settings.language).coerceAtLeast(0),
                        ) { vm.setLanguage(listOf("", "en", "fr")[it]) }
                    }
                }
                Group(t("Appearance", "Apparence")) {
                    Padded {
                        Text(t("Background", "Arrière-plan"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Spacer(Modifier.height(12.dp))
                        BackgroundPicker(settings.background, vm::setBackground)
                        Spacer(Modifier.height(18.dp))
                        Text(t("Design", "Dessin"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            backgroundDesigns.forEach { (id, label) ->
                                DesignCard(id, label, BackgroundStyle.byId(settings.background), designOrDefault(settings.design) == id) { vm.setDesign(id) }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(t("Theme", "Thème"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Spacer(Modifier.height(10.dp))
                        Segmented(
                            options = listOf(t("System", "Système"), t("Light", "Clair"), t("Dark", "Sombre")),
                            selected = settings.theme.ordinal,
                            onSelect = { vm.setTheme(ThemeMode.entries[it]) },
                        )
                    }
                }
            }
        }

        StaggeredEntrance(index = 2) {
            Column {
        Group(t("Reminders", "Rappels")) {
            SwitchRow(t("Morning reminder", "Rappel du matin"), Reminder.morning.timeText(), settings.morningReminder) { if (it) ask(); vm.setMorningReminder(it) }
            HorizontalDivider(color = c.hairline)
            SwitchRow(t("Evening reminder", "Rappel du soir"), Reminder.evening.timeText(), settings.eveningReminder) { if (it) ask(); vm.setEveningReminder(it) }
            ui.reminders.forEach { r ->
                HorizontalDivider(color = c.hairline)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .clickable { editing = r }
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.label.ifBlank { t("Reminder", "Rappel") }, style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Text("${r.timeText()} \u00b7 ${r.daysText()}", style = DuaType.caption, color = c.inkMuted)
                    }
                    Box(
                        Modifier
                            .toggleable(value = r.enabled, role = Role.Switch, onValueChange = { vm.saveReminder(r.copy(enabled = it)) })
                            .padding(8.dp),
                    ) { SwitchVisual(r.enabled) }
                }
            }
            HorizontalDivider(color = c.hairline)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable {
                        editing = Reminder(
                            id = nowMillis().toString(),
                            label = "",
                            hour = 8,
                            minute = 0,
                        )
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(t("+ Add a custom reminder", "+ Ajouter un rappel"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.brand)
            }
        }
        Text(
            t("Reminders show a notification at the time you choose and open the dua you pick.", "Les rappels affichent une notification à l’heure choisie et ouvrent l’invocation choisie."),
            style = DuaType.caption,
            color = c.inkMuted,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
        )
        ExactAlarmHint()
            }
        }

        StaggeredEntrance(index = 3) {
            Column {
                Group(t("Reading", "Lecture")) {
                    Padded {
                        Text(
                            t("Arabic text size", "Taille du texte arabe"),
                            style = DuaType.body.copy(fontWeight = FontWeight.SemiBold),
                            color = c.ink,
                        )
                        Spacer(Modifier.height(10.dp))
                        Segmented(
                            options = sizeOptions.map { it.first },
                            selected = sizeOptions.indices.minByOrNull { kotlin.math.abs(sizeOptions[it].second - settings.arabicSize) } ?: 0,
                            onSelect = { vm.setArabicSize(sizeOptions[it].second) },
                        )
                    }
                    HorizontalDivider(color = c.hairline)
                    SwitchRow(t("Show transliteration", "Afficher la phonétique"), null, settings.showTransliteration, vm::setShowTransliteration)
                    HorizontalDivider(color = c.hairline)
                    SwitchRow(t("Show translation", "Afficher la traduction"), null, settings.showTranslation, vm::setShowTranslation)
                    HorizontalDivider(color = c.hairline)
                    SwitchRow(t("Keep screen on while reading", "Garder l’écran allumé pendant la lecture"), t("Stops the screen from locking in the readers", "L’écran ne se verrouille pas pendant la lecture"), settings.keepScreenOn, vm::setKeepScreenOn)
                    SwitchRow(t("Salam greeting at start", "Salam à l’ouverture"), t("Writes \u201cAs-salamu alaykum\u201d in Arabic when the app opens", "Écrit « As-salamu alaykum » en arabe à l’ouverture de l’application"), settings.salamIntro, vm::setSalamIntro)
                    HorizontalDivider(color = c.hairline)
                    SwitchRow(t("Daily remembrance", "Rappel quotidien"), t("Shows how many duas you have done, on the Today page", "Montre combien d’invocations tu as faites, sur la page Aujourd’hui"), settings.dailyCard, vm::setDailyCard)
                    HorizontalDivider(color = c.hairline)
                    SwitchRow(t("Prayer times", "Heures de prière"), t("Shows when each prayer starts, on the Today page", "Montre le début de chaque prière, sur la page Aujourd’hui"), settings.prayerTimes, vm::setPrayerTimes)
                    AnimatedVisibility(
                        visible = settings.prayerTimes,
                        enter = fadeIn(tween(240)) + expandVertically(tween(240)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
                    ) {
                        Padded {
                            Text(t("Start of Asr", "Début d’Asr"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                            Text(
                                t("Scholars differ. Shafi\u2019i is earlier. Hanafi is later, and the Jummah Mosque uses it.", "Les savants divergent. Chaféite est plus tôt. Hanafite est plus tard, et la mosquée Jummah l’utilise."),
                                style = DuaType.caption,
                                color = c.inkMuted,
                            )
                            Spacer(Modifier.height(10.dp))
                            Segmented(listOf(t("Shafi\u2019i", "Chaféite"), t("Hanafi", "Hanafite")), if (settings.earlyAsr) 0 else 1) { vm.setEarlyAsr(it == 0) }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                t("Prayer times are worked out for Port Louis and the coast. On high ground such as Curepipe, Maghrib can be a few minutes later. If your mosque gives another time, follow your mosque.", "Les heures sont calculées pour Port-Louis et la côte. En hauteur, comme à Curepipe, Maghrib peut être quelques minutes plus tard. Si ta mosquée donne une autre heure, suis ta mosquée."),
                                style = DuaType.caption,
                                color = c.inkMuted,
                            )
                        }
                    }
                    HorizontalDivider(color = c.hairline)
                    Padded {
                        Text(t("Islamic date", "Date islamique"), style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                        Text(
                            t("Today shows as ${com.dailydua.tracker.data.IslamicDate.text(com.dailydua.tracker.data.Day.today(), settings.hijriAdjust)}. ", "Aujourd’hui s’affiche : ${com.dailydua.tracker.data.IslamicDate.text(com.dailydua.tracker.data.Day.today(), settings.hijriAdjust)}. ") +
                                t("This is the date in Mauritius. If the moon is seen on another day, move it here.", "C’est la date à Maurice. Si la lune est vue un autre jour, change-la ici."),
                            style = DuaType.caption,
                            color = c.inkMuted,
                        )
                        Spacer(Modifier.height(10.dp))
                        Segmented(
                            options = listOf("\u22122", "\u22121", "0", "+1", "+2"),
                            selected = settings.hijriAdjust.coerceIn(-2, 2) + 2,
                            onSelect = { vm.setHijriAdjust(it - 2) },
                        )
                    }
                }
            }
        }

        StaggeredEntrance(index = 4) {
            Column {
                SectionLabel(t("Live preview", "Aperçu"), Modifier.padding(top = 24.dp, bottom = 8.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            shape = RoundedCornerShape(24.dp),
                            variant = GlassVariant.SOFT_EMERALD,
                        )
                        .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
                        .padding(20.dp),
                ) {
                    Text(
                        "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ",
                        style = DuaType.arabic(animatedArabicSize),
                        color = c.ink,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AnimatedVisibility(
                        visible = settings.showTransliteration,
                        enter = fadeIn(tween(240)) + expandVertically(tween(240)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
                    ) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Bismillahir-Rahmanir-Rahim",
                                style = DuaType.body.copy(fontStyle = FontStyle.Italic),
                                color = c.inkMuted,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = settings.showTranslation,
                        enter = fadeIn(tween(240)) + expandVertically(tween(240)),
                        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
                    ) {
                        Column {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                t("In the name of Allah, the Entirely Merciful, the Especially Merciful.", "Au nom d’Allah, le Tout Miséricordieux, le Très Miséricordieux."),
                                style = DuaType.body,
                                color = c.ink,
                            )
                        }
                    }
                }
            }
        }
        if (com.dailydua.tracker.platform.Updates.SUPPORTED) Group(t("About the app", "À propos de l’application")) { Padded { AppVersion() } }
        Text(
            SAVED_NOTE,
            style = DuaType.caption,
            color = c.inkMuted,
            modifier = Modifier.padding(top = 24.dp, start = 4.dp),
        )
        RestoreBackup()
        Text(
            t("Quran text from Tanzil.net (Uthmani). English translation: Saheeh International. The other duas were typed by hand and the recited duas were written down by ear, so check any wording you rely on against a trusted source.", "Texte du Coran : Tanzil.net (Uthmani). Français : Muhammad Hamidullah. Les invocations en français viennent de HadeethEnc.com, des Jardins des vertueux (Rachid Maach), d’IslamWeb.net et de livres d’IslamHouse, comme indiqué sous chacune. Le Qounout et l’invocation du Khatm sont notre traduction. Vérifie auprès d’une source sûre toute formule sur laquelle tu t’appuies."),
            style = DuaType.caption,
            color = c.inkMuted,
            modifier = Modifier.padding(top = 24.dp, start = 4.dp),
        )
    }

    editing?.let { r ->
        ReminderDialog(
            initial = r,
            isNew = ui.reminders.none { it.id == r.id },
            onSave = { ask(); vm.saveReminder(it); editing = null },
            onDelete = { vm.deleteReminder(r); editing = null },
            onDismiss = { editing = null },
        )
    }
}

/** A small picture of a background design, in the chosen colours, with its name below. */
@Composable
private fun DesignCard(id: String, label: String, style: BackgroundStyle, selected: Boolean, onClick: () -> Unit) {
    val c = Tokens.colors
    val shape = RoundedCornerShape(18.dp)
    // The pictures are drawn one after another once the page has slid in, so opening Settings stays quick.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(320L + 30L * backgroundDesigns.indexOfFirst { it.first == id })
        ready = true
    }
    Column(
        Modifier
            .testTag("design_$id")
            .bounceClick(role = androidx.compose.ui.semantics.Role.RadioButton, onClickLabel = t("Use this background", "Utiliser cet arrière-plan"), onClick = onClick)
            .semantics { this.selected = selected },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BackdropPreview(
            id,
            style,
            Modifier
                .size(width = 78.dp, height = 132.dp)
                .clip(shape)
                .border(if (selected) 2.5.dp else 1.dp, if (selected) c.brand else c.border, shape),
            ready = ready,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = DuaType.caption.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) c.brand else c.ink,
            maxLines = 1,
        )
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionLabel(title, Modifier.padding(top = 24.dp, bottom = 8.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .glassSurface(
                shape = RoundedCornerShape(24.dp),
                variant = GlassVariant.FROST,
            ),
    ) { content() }
}

@Composable
private fun Padded(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) { content() }
}

@Composable
private fun SwitchRow(title: String, caption: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = Tokens.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            if (caption != null) Text(caption, style = DuaType.caption, color = c.inkMuted)
        }
        SwitchVisual(checked)
    }
}

@Composable
private fun TimeWheel(value: String, label: String, onUp: () -> Unit, onDown: () -> Unit) {
    val c = Tokens.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(c.hairline).clickable(onClickLabel = t("Increase $label", "Augmenter : $label"), onClick = onUp),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = t("Increase $label", "Augmenter : $label"), tint = c.ink) }
        Text(value, style = DuaType.displayLg, color = c.ink, modifier = Modifier.padding(vertical = 4.dp))
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(c.hairline).clickable(onClickLabel = t("Decrease $label", "Diminuer : $label"), onClick = onDown),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = t("Decrease $label", "Diminuer : $label"), tint = c.ink) }
    }
}

@Composable
internal fun ReminderDialog(
    initial: Reminder,
    isNew: Boolean,
    onSave: (Reminder) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Tokens.colors
    var label by remember { mutableStateOf(initial.label) }
    var hour by remember { mutableIntStateOf(initial.hour) }
    var minute by remember { mutableIntStateOf(initial.minute) }
    var days by remember { mutableIntStateOf(initial.days) }
    var duaIndex by remember { mutableIntStateOf(SampleDuas.all.indexOfFirst { it.id == initial.duaId }) } // -1 = none
    val dayNames = listOf(t("Mo", "Lu"), t("Tu", "Ma"), t("We", "Me"), t("Th", "Je"), t("Fr", "Ve"), t("Sa", "Sa"), t("Su", "Di"))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface200,
        title = { Text(if (isNew) t("New reminder", "Nouveau rappel") else t("Edit reminder", "Modifier le rappel"), style = DuaType.title, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    label = { Text(t("Name, e.g. Dua for success", "Nom, par ex. Invocation du matin")) },
                    singleLine = true,
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeWheel(two(hour), t("hour", "heure"), { hour = (hour + 1) % 24 }, { hour = (hour + 23) % 24 })
                    Text(":", style = DuaType.displayLg, color = c.inkMuted, modifier = Modifier.padding(horizontal = 10.dp))
                    TimeWheel(two(minute), t("minute", "minute"), { minute = (minute + 5) % 60 }, { minute = (minute + 55) % 60 })
                }
                Text(
                    Reminder("", "", hour, minute).timeText(),
                    style = DuaType.caption.copy(fontWeight = FontWeight.SemiBold),
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    dayNames.forEachIndexed { i, n ->
                        val on = days and (1 shl i) != 0
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (on) c.brand else c.hairline)
                                .clickable { days = days xor (1 shl i) },
                            contentAlignment = Alignment.Center,
                        ) { Text(n, style = DuaType.caption.copy(fontWeight = FontWeight.Bold), color = if (on) c.onBrand else c.ink) }
                    }
                }
                val duaTitle = SampleDuas.all.getOrNull(duaIndex)?.title ?: t("None, just open the app", "Aucune, ouvrir seulement l’application")
                var menuOpen by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.hairline)
                            .clickable(role = androidx.compose.ui.semantics.Role.DropdownList) { menuOpen = true }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t("Opens", "Ouvre"), style = DuaType.label.copy(letterSpacing = 0.1.sp), color = c.inkMuted)
                            Text(duaTitle, style = DuaType.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 1)
                        }
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = t("Choose a dua", "Choisir une invocation"), tint = c.inkMuted)
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        modifier = Modifier.heightIn(max = 320.dp).background(c.surface200),
                    ) {
                        DropdownMenuItem(
                            text = { Text(t("None, just open the app", "Aucune, ouvrir seulement l’application"), color = c.ink) },
                            onClick = { duaIndex = -1; menuOpen = false },
                        )
                        SampleDuas.all.forEachIndexed { i, d ->
                            DropdownMenuItem(
                                text = { Text(d.title, color = if (i == duaIndex) c.brand else c.ink, fontWeight = if (i == duaIndex) FontWeight.Bold else FontWeight.Normal) },
                                onClick = { duaIndex = i; menuOpen = false },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = days and 127 != 0,
                onClick = {
                    onSave(
                        initial.copy(
                            label = label.trim(),
                            hour = hour,
                            minute = minute,
                            days = days,
                            duaId = SampleDuas.all.getOrNull(duaIndex)?.id,
                            enabled = true,
                        ),
                    )
                },
            ) { Text(t("Save", "Enregistrer"), color = c.brand) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(onClick = onDelete) { Text(t("Delete", "Supprimer"), color = c.ink) }
                TextButton(onClick = onDismiss) { Text(t("Cancel", "Annuler"), color = c.inkMuted) }
            }
        },
    )
}


@Composable
private fun BackgroundPicker(selected: String, onSelect: (String) -> Unit) {
    val c = Tokens.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        BackgroundStyle.all.forEach { st ->
            val on = st.id == selected
            Column(
                Modifier.bounceClick(role = Role.RadioButton, onClickLabel = st.shown) { onSelect(st.id) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(
                            if (st.waves) Brush.linearGradient(listOf(st.a, st.c, st.b))
                            else Brush.linearGradient(listOf(c.surface100, c.surface200)),
                        )
                        .border(if (on) 3.dp else 1.dp, if (on) c.brand else c.hairline, CircleShape),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    st.shown, style = DuaType.caption,
                    color = if (on) c.brand else c.inkMuted,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}
