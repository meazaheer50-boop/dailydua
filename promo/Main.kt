import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.dailydua.tracker.ui.*
import com.dailydua.tracker.ui.theme.*
fun main(a: Array<String>) {
    if (a.isNotEmpty() && a[0] in listOf("stills", "video")) { film(a.toList()); return }
    val W = 540; val H = 1170
    val only = a.getOrNull(0)?.takeIf { it != "all" }?.split(","); val styleId = a.getOrNull(1) ?: "emerald"; val time = a.getOrNull(2)?.toLong() ?: 31000L
    val out = java.io.File("/home/claude/bd").apply { mkdirs() }
    for ((id, _) in backgroundDesigns) if (only == null || id in only) for (dark in listOf(true, false)) {
        var took = 0L
        val sc = ImageComposeScene(W, H, Density(1.5f)) {
            DuaTheme(if (dark) ThemeMode.DARK else ThemeMode.LIGHT) {
                val c = Tokens.colors; val m = rememberTextMeasurer(64); val st = BackgroundStyle.byId(styleId); val cache = BackdropCache()
                Canvas(Modifier.fillMaxSize()) {
                    val b = if (dark) st.darkBase else st.lightBase
                    drawRect(Brush.verticalGradient(listOf(b ?: c.surface100, b ?: c.bgMid, b ?: c.surface200)))
                    Backdrop(this, size.width, size.height, time, 0f, 0f, st, c, m, cache).draw(id)
                    val n = System.nanoTime(); repeat(20) { Backdrop(this, size.width, size.height, time, 0f, 0f, st, c, m, cache) }; took = System.nanoTime() - n
                }
            }
        }
        sc.render(); val img = sc.render(16_000_000)
        java.io.File(out, "$id-${if (dark) "d" else "l"}.png").writeBytes(img.encodeToData()!!.bytes); sc.close()
    }
}
