package com.dailydua.tracker.platform

import com.dailydua.tracker.data.t
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dailydua.tracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val release: Int, val version: String, val notes: List<String>, val url: String)

/**
 * Looks for a newer version. The build publishes update.json beside the APK, and a higher "release" number
 * there means a new version is out. Nothing about the person or the phone is sent; it only reads that file.
 */
object Updates {
    const val SUPPORTED = true
    val version: String get() = BuildConfig.VERSION_NAME

    /** The newer version, or null when this one is the latest. */
    var available by mutableStateOf<UpdateInfo?>(null)
    /** "Later" was pressed for this release, so Today no longer shows it. Settings still does. */
    var later by mutableStateOf(0)
        private set
    var checking by mutableStateOf(false)
        private set

    private const val SOURCE = "https://github.com/meazaheer50-boop/tamam/releases/download/dua-tracker-latest/latest.json"
    /** Downloads may only come from Zaheer's own GitHub, whatever the file says. */
    private const val TRUSTED = "https://github.com/meazaheer50-boop/"
    private const val EVERY = 3 * 60 * 60 * 1000L
    private var lastCheck = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun parse(text: String): UpdateInfo? = runCatching {
        val o = JSONObject(text)
        val notes = (if (com.dailydua.tracker.data.Lang.french) o.optJSONArray("notes_fr") else null) ?: o.getJSONArray("notes")
        UpdateInfo(o.getInt("release"), o.getString("version"), List(notes.length()) { notes.getString(it) }, o.getString("url"))
            .takeIf { it.url.startsWith(TRUSTED) }
    }.getOrNull()

    /** Returns false when the file could not be read. Without [force] it asks at most every three hours. */
    suspend fun check(context: AppContext, force: Boolean = false): Boolean {
        val p = prefs(context)
        later = p.getInt("later", 0)
        // What was found last time shows straight away, also without internet.
        if (available == null) available = p.getString("latest", null)?.let(::parse)?.takeIf { it.release > BuildConfig.RELEASE }
        val now = System.currentTimeMillis()
        if (checking || (!force && now - lastCheck < EVERY)) return true
        checking = true
        try {
            val text = withContext(Dispatchers.IO) { runCatching { read() }.onFailure { Log.w("Updates", "No answer: $it") }.getOrNull() }
            val info = text?.let(::parse) ?: return false
            Log.w("Updates", "Latest release ${info.release}, this one is ${BuildConfig.RELEASE}")
            lastCheck = now
            p.edit().putString("latest", text).apply()
            available = info.takeIf { it.release > BuildConfig.RELEASE }
            return true
        } finally {
            checking = false
        }
    }

    private fun read(): String {
        val c = URL(SOURCE).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 10_000
        c.useCaches = false
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            // The file is well under a kilobyte. Anything big is not ours.
            val buffer = ByteArray(20_000)
            var n = 0
            c.inputStream.use { s -> while (n < buffer.size) { val r = s.read(buffer, n, buffer.size - n); if (r < 0) break; n += r } }
            return String(buffer, 0, n, Charsets.UTF_8)
        } finally {
            c.disconnect()
        }
    }

    fun notNow(context: AppContext) {
        later = available?.release ?: return
        prefs(context).edit().putInt("later", later).apply()
    }

    /** The phone's browser downloads the APK; opening it installs over this version. */
    fun download(context: AppContext) {
        val url = available?.url ?: return
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { showMessage(context, t("No browser found to download with", "Aucun navigateur trouvé pour télécharger")) }
    }
}
