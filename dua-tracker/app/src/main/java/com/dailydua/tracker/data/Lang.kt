package com.dailydua.tracker.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dailydua.tracker.platform.phoneLanguage

/** The app's language: the phone's, until English or French is chosen in Settings. */
object Lang {
    var french by mutableStateOf(phoneLanguage() == "fr")
        private set

    /** [choice] is "en", "fr", or empty to follow the phone. */
    fun use(choice: String) {
        val fr = choice.ifEmpty { phoneLanguage() } == "fr"
        if (fr != french) french = fr
    }
}

/** The text in the app's language. */
fun t(en: String, fr: String): String = if (Lang.french) fr else en

/** The same duas with French titles, meanings and notes. The Arabic, sounds and times stay. */
internal fun Dua.inFrench(): Dua {
    val f = FrenchData.duas.getValue(id)
    val texts = FrenchData.lines[id]
    return copy(
        title = f.title,
        tag = f.tag ?: tag,
        translation = f.translation,
        source = f.source,
        category = category?.let { FrenchData.categories.getValue(it) },
        lines = if (texts == null) lines else lines.mapIndexed { i, l ->
            l.copy(translation = texts[i], heading = l.heading?.let { h ->
                when {
                    id == "janazah" -> FrenchData.janazahHeadings[i]
                    h == "Opening" -> "Ouverture"
                    else -> h.replace(" of ", " sur ")
                }
            })
        },
    )
}

internal fun MushafSurah.inFrench(): MushafSurah {
    val f = FrenchData.mushaf.getValue(id)
    return copy(nameEn = f.name, meaning = f.meaning, whenToRead = f.whenToRead, benefits = f.benefits, benefitNote = f.note)
}
