package com.dailydua.tracker.platform

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.dailydua.tracker.data.Day
import com.dailydua.tracker.data.PrayerTimes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** [text] says what the picture says, for people who use a screen reader. */
data class Poster(val id: String, val text: String, val picture: ImageBitmap)

/**
 * A picture for everyone, such as an Eid greeting, shown once without a new version of the app. It lives beside
 * the download page: poster.json names the picture and the days it is for. An empty id means there is none.
 */
object Posters {
    var current by mutableStateOf<Poster?>(null)

    /** Only pictures from Zaheer's own page are shown. */
    private const val HOME = "https://meazaheer50-boop.github.io/dailydua/dua/"
    private const val EVERY = 3 * 60 * 60 * 1000L
    private var lastCheck = 0L

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)

    /** Looks at most every three hours. [file] is another one only in the tests. */
    suspend fun check(context: AppContext, file: String = "poster.json", force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (current != null || (!force && now - lastCheck < EVERY)) return
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val o = JSONObject(String(read(HOME + file, 20_000)))
                lastCheck = now
                val id = o.getString("id")
                if (id.isEmpty() || id == prefs(context).getString("poster", "")) return@runCatching null
                val today = PrayerTimes.now(now).first.epoch
                val from = Day.parse(o.getString("from"))!!.epoch
                val until = Day.parse(o.getString("until"))!!.epoch
                if (today !in from..until) return@runCatching null
                val name = o.getString("picture")
                require(name.matches(Regex("[A-Za-z0-9_-]+\\.(jpg|png|webp)"))) { "Bad picture name" }
                val bytes = read(HOME + name, 4_000_000)
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
                var by = 1
                while (size.outWidth / by > 2160 || size.outHeight / by > 3840) by *= 2
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = by })
                Poster(id, o.getString("text"), checkNotNull(bitmap) { "Not a picture" }.asImageBitmap())
            }.onFailure { Log.w("Posters", "No poster: $it") }.getOrNull()
        }
        if (found != null) current = found
    }

    private fun read(address: String, most: Int): ByteArray {
        val c = URL(address).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.useCaches = false
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16_384)
            c.inputStream.use { s -> while (true) { val r = s.read(buffer); if (r < 0) break; out.write(buffer, 0, r); check(out.size() <= most) { "Too big" } } }
            return out.toByteArray()
        } finally {
            c.disconnect()
        }
    }

    /** Closed, so this one never comes back on this phone. */
    fun seen(context: AppContext) {
        val id = current?.id ?: return
        prefs(context).edit().putString("poster", id).apply()
        current = null
    }
}
