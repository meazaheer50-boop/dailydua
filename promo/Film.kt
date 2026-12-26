import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.*
import com.dailydua.tracker.ui.*
import com.dailydua.tracker.ui.theme.*
import kotlin.math.*

const val W = 1080f; const val H = 1920f; const val DEN = 2.625f
const val DUR = 69.4f
/** Voice time to film time: the pauses added between sections. Must match cut.py. */
fun f(v: Float) = v + when { v < 1.55f -> 0.6f; v < 32.5f -> 1.5f; v < 41.65f -> 2.0f; v < 43.7f -> 3.5f; v < 58.4f -> 3.8f; else -> 4.4f }

fun cl(x: Float) = x.coerceIn(0f, 1f)
fun ease(x: Float): Float { val k = cl(x); return if (k < .5f) 4 * k * k * k else 1 - (-2 * k + 2).pow(3) / 2 }
fun out(x: Float): Float { val k = 1 - cl(x); return 1 - k * k * k * k }
/** Settles with a small overshoot. */
fun snap(x: Float): Float { if (x <= 0f) return 0f; return 1f - exp(-7.5f * x) * cos(9f * x) }
fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
/** Follows keys (time, value), easing over [d] seconds after each. */
fun keys(t: Float, d: Float, vararg k: Pair<Float, Float>): Float { var v = k[0].second; for ((a, b) in k.drop(1)) v = mix(v, b, ease((t - a) / d)); return v }

val pics = HashMap<String, ImageBitmap>()
fun pic(n: String): ImageBitmap = pics.getOrPut(n) { org.jetbrains.skia.Image.makeFromEncoded(java.io.File("/home/claude/film/ui/$n.png").readBytes()).toComposeImageBitmap() }
val jak = FontFamily(listOf(400 to FontWeight.Normal, 500 to FontWeight.Medium, 600 to FontWeight.SemiBold, 700 to FontWeight.Bold, 800 to FontWeight.ExtraBold).map { (w, fw) -> Font("j$w", java.io.File("/home/claude/film/fonts/pjs$w.ttf").readBytes(), fw) })
val salamFont by lazy { FontFamily(Font("sal", java.io.File(System.getenv("SALAM")!!).readBytes())) }

/** Runs a block under a transform, without handing it a second drawing scope. */
fun DrawScope.withT(tr: DrawTransform.() -> Unit, b: () -> Unit) = withTransform(tr) { b() }

class Film(private val s: DrawScope, private val t: Float, private val tm: TextMeasurer, private val caches: HashMap<String, BackdropCache>) : DrawScope by s {
    val ink = Color(0xFFF4FBF8); val soft = Color(0xFFB4CFC5); val mint = Color(0xFF4FE3BE); val gold = Color(0xFFF7C654); val deep = Color(0xFF06120E)
    val darkInk = Color(0xFF0A1F18)

    fun rotate(d: Float, p: Offset, b: () -> Unit) = s.withT({ rotate(d, p) }, b)
    fun scale(x: Float, y: Float, p: Offset, b: () -> Unit) = s.withT({ scale(x, y, p) }, b)
    fun translate(x: Float, y: Float, b: () -> Unit) = s.withT({ translate(x, y) }, b)
    fun clipPath(p: Path, b: () -> Unit) = s.withT({ clipPath(p) }, b)
    fun clipRect(l: Float, t: Float, r: Float, b: Float, f: () -> Unit) = s.withT({ clipRect(l, t, r, b) }, f)
    fun shadow(l: Float, t: Float, r: Float, b: Float, rad: Float, a: Float, blur: Float) = org.jetbrains.skia.Paint().use { p ->
        p.color = org.jetbrains.skia.Color.makeARGB((a * 255).toInt(), 0, 0, 0); p.maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, blur)
        s.drawContext.canvas.nativeCanvas.drawRRect(org.jetbrains.skia.RRect.makeLTRB(l, t, r, b, rad), p); Unit
    }

    // ---- the app's own moving backgrounds
    fun backdrop(id: String, style: String, dark: Boolean, x: Float, y: Float, w: Float, vw: Float, vh: Float, time: Float = t, softened: Boolean = false) {
        val st = BackgroundStyle.byId(style); val c = if (dark) DarkDuaColors else LightDuaColors
        val b = if (dark) st.darkBase else st.lightBase; val k = w / vw
        val cache = caches.getOrPut("$id$style$dark$vw") { BackdropCache() }
        translate(x, y) { scale(k, k, Offset.Zero) {
            drawRect(Brush.verticalGradient(listOf(b ?: c.surface100, b ?: c.bgMid, b ?: c.surface200), 0f, vh), Offset.Zero, Size(vw, vh))
            Backdrop(s, vw, vh, (24000 + time * 1000).toLong(), 0f, 0f, st, c, tm, cache).run { draw(id); if (softened) soften(id, b ?: c.bgMid) }
        } }
    }
    fun ground(id: String, style: String = "emerald", dark: Boolean = true, dim: Float = .42f, a: Float = 1f) {
        if (a <= 0f) return
        layer(a) {
            backdrop(id, style, dark, 0f, 0f, W, W, H)
            val base = if (dark) (BackgroundStyle.byId(style).darkBase ?: deep) else (BackgroundStyle.byId(style).lightBase ?: Color(0xFFE9F6F0))
            drawRect(base.copy(alpha = dim))
            drawRect(Brush.verticalGradient(listOf(base.copy(alpha = .80f), base.copy(alpha = 0f)), 0f, 560f), Offset.Zero, Size(W, 560f))
        }
    }
    fun layer(a: Float, block: () -> Unit) {
        if (a <= 0f) return; if (a >= .999f) { block(); return }
        s.drawContext.canvas.saveLayer(Rect(-2000f, -4000f, 4000f, 6000f), Paint().apply { alpha = a }); block(); s.drawContext.canvas.restore()
    }

    // ---- type
    fun measure(str: String, px: Float, w: Int, col: Color, fam: FontFamily = jak, ls: Float = -.02f) =
        tm.measure(AnnotatedString(str), TextStyle(color = col, fontSize = (px / DEN).sp, fontWeight = FontWeight(w), fontFamily = fam, letterSpacing = ls.em))
    fun text(str: String, cx: Float, y: Float, px: Float, w: Int = 800, col: Color = ink, a: Float = 1f, left: Boolean = false) {
        if (a <= 0f) return; val m = measure(str, px, w, col); drawText(m, topLeft = Offset(if (left) cx else cx - m.size.width / 2f, y), alpha = cl(a))
    }
    /** A headline whose words come up one after another; [at] gives each word its own time. */
    fun head(str: String, y: Float, from: Float, to: Float, px: Float = 88f, col: Color = ink, gap: Float = .07f, at: List<Float>? = null) {
        if (t < from || t > to + .3f) return
        val words = str.split(" "); val ms = words.map { measure(it, px, 800, col) }; val sp = px * .25f
        val total = ms.sumOf { it.size.width } + sp * (words.size - 1); var x = (W - total.toFloat()) / 2
        val gone = cl((t - to) / .25f)
        ms.forEachIndexed { i, m ->
            val k = (t - (at?.getOrNull(i) ?: (from + i * gap))) / .55f
            if (k > 0) clipRect(x - 12, y - 10, x + m.size.width + 12, y + m.size.height + 14) {
                drawText(m, topLeft = Offset(x, y + (1 - out(k)) * px * 1.15f - gone * gone * px * 1.3f), alpha = cl(k * 3) * (1 - gone))
            }
            x += m.size.width + sp
        }
    }
    fun sub(str: String, y: Float, from: Float, to: Float, px: Float = 40f, col: Color = soft) {
        val a = cl((t - from) / .35f) * (1 - cl((t - to) / .25f)); if (a > 0) text(str, W / 2, y + (1 - out((t - from) / .5f)) * 18, px, 600, col, a)
    }

    // ---- the phone. Its screen is 1080 x 2400, like the captures.
    inner class Cam(val cx: Float, val cy: Float, val w: Float)
    fun phone(cam: Cam, a: Float = 1f, rot: Float = 0f, dark: Boolean = true, screen: () -> Unit) {
        if (a <= 0f) return
        val k = cam.w / 1080f; val h = 2400 * k; val l = cam.cx - cam.w / 2; val tp = cam.cy - h / 2; val bz = 24 * k; val r = 104 * k
        layer(a) { rotate(rot, Offset(cam.cx, cam.cy)) {
            shadow(l - bz, tp - bz + 34, l + cam.w + bz, tp + h + bz + 34, r + bz, if (dark) .55f else .28f, 34f)
            // side keys
            for ((y0, y1) in listOf(520f to 720f, 760f to 900f)) drawRoundRect(Color(0xFF26352F), Offset(l + cam.w + bz - 3 * k, tp + y0 * k), Size(11 * k, (y1 - y0) * k), CornerRadius(5 * k))
            drawRoundRect(Color(0xFF0A100E), Offset(l - bz, tp - bz), Size(cam.w + 2 * bz, h + 2 * bz), CornerRadius(r + bz))
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFF9DB9AF), Color(0xFF33443D), Color(0xFF7F998F)), Offset(l, tp), Offset(l + cam.w, tp + h)), Offset(l - bz, tp - bz), Size(cam.w + 2 * bz, h + 2 * bz), CornerRadius(r + bz), style = Stroke(3.4f * k + 1))
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(l, tp, l + cam.w, tp + h), CornerRadius(r))) }) { translate(l, tp) { scale(k, k, Offset.Zero) { screen() } } }
            drawCircle(Color.Black, 26 * k, Offset(cam.cx, tp + 62 * k))
        } }
    }
    fun ui(n: String, a: Float = 1f, y: Float = 0f, x: Float = 0f) { if (a > 0f) drawImage(pic(n), dstOffset = IntOffset(x.roundToInt(), y.roundToInt()), dstSize = IntSize(pic(n).width, pic(n).height), alpha = cl(a), filterQuality = FilterQuality.Medium, srcOffset = IntOffset.Zero, srcSize = IntSize(pic(n).width, pic(n).height)) }
    fun bg(id: String, style: String = "emerald", dark: Boolean = true) = backdrop(id, style, dark, 0f, 0f, 1080f, 1080f, 2400f, softened = true)
    /** Shows screen n[i] from its time on, crossing over quickly. */
    fun steps(d: Float, vararg n: Pair<Float, String>) {
        val i = n.indexOfLast { t >= it.first }.coerceAtLeast(0); val k = ease((t - n[i].first) / d)
        if (i > 0 && k < 1f) { ui(n[i - 1].second, 1f - k * k); ui(n[i].second, 1f - (1 - k) * (1 - k)) } else ui(n[i].second)
    }
    /** A finger: comes in, presses at [at], leaves. Screen coordinates. */
    fun tap(x: Float, y: Float, at: Float, fromX: Float = 160f, fromY: Float = 320f) {
        val d = t - at; if (d < -.45f || d > .5f) return
        val go = out((d + .45f) / .42f); val a = cl((d + .45f) / .15f) * (1 - cl((d - .22f) / .25f)); val press = 1 - .22f * exp(-(d / .09f) * (d / .09f))
        val px = x + (1 - go) * fromX; val py = y + (1 - go) * fromY
        if (d > 0) drawCircle(Color.White.copy(alpha = .55f * (1 - cl(d / .45f))), 60f + 130f * out(d / .45f), Offset(x, y), style = Stroke(9f))
        drawCircle(Color.Black.copy(alpha = .28f * a), 62f * press, Offset(px, py + 10)); drawCircle(Color.White.copy(alpha = .86f * a), 56f * press, Offset(px, py))
        drawCircle(Color(0xFF0A6B57).copy(alpha = .5f * a), 56f * press, Offset(px, py), style = Stroke(5f))
    }
    /** One finger that goes from press to press. */
    fun finger(vararg p: Pair<Float, Offset>) {
        val i = p.indexOfLast { t >= it.first - .02f }; val first = p.first(); val last = p.last()
        if (t < first.first - .45f || t > last.first + .5f) return
        val a = cl((t - first.first + .45f) / .15f) * (1 - cl((t - last.first - .22f) / .25f))
        val pos = if (i < 0) first.second + Offset(160f, 320f) * (1 - out((t - first.first + .45f) / .42f)) else if (i == p.size - 1) last.second
            else { val gap = p[i + 1].first - p[i].first; val mv = minOf(gap * .7f, .4f); p[i].second + (p[i + 1].second - p[i].second) * ease((t - (p[i + 1].first - .03f - mv)) / mv) }
        var press = 1f
        for ((at, o) in p) { val d = t - at; if (d in 0f..0.45f) drawCircle(Color.White.copy(alpha = .55f * (1 - d / .45f)), 60f + 130f * out(d / .45f), o, style = Stroke(9f)); press -= .22f * exp(-(d / .08f) * (d / .08f)) }
        drawCircle(Color.Black.copy(alpha = .28f * a), 58f * press, pos + Offset(0f, 10f)); drawCircle(Color.White.copy(alpha = .84f * a), 52f * press, pos); drawCircle(Color(0xFF0A6B57).copy(alpha = .5f * a), 52f * press, pos, style = Stroke(5f))
    }
    /** Darkens the top of the frame when the phone has come close, so the headline stays readable. */
    fun veil(k: Float) { if (k > 0) drawRect(Brush.verticalGradient(0f to deep.copy(alpha = .97f * k), .62f to deep.copy(alpha = .90f * k), 1f to deep.copy(alpha = 0f), endY = 470f), Offset.Zero, Size(W, 470f)) }
    /** A bright frame that settles around part of the screen. */
    fun ring(r: Rect, from: Float, to: Float, rad: Float = 40f) {
        val a = cl((t - from) / .15f) * (1 - cl((t - to) / .2f)); if (a <= 0) return; val g = (1 - out((t - from) / .4f)) * 46
        drawRoundRect(gold.copy(alpha = a), Offset(r.left - g, r.top - g), Size(r.width + 2 * g, r.height + 2 * g), CornerRadius(rad + g), style = Stroke(8f)); drawRoundRect(gold.copy(alpha = .10f * a), Offset(r.left - g, r.top - g), Size(r.width + 2 * g, r.height + 2 * g), CornerRadius(rad + g))
    }

    fun icon(cx: Float, cy: Float, size: Float, k: Float) {
        if (k <= 0) return; val z = size * k; val l = cx - z / 2; val tp = cy - z / 2
        shadow(l, tp + 22, l + z, tp + z + 22, z * .235f, .45f, 26f)
        clipPath(Path().apply { addRoundRect(RoundRect(Rect(l, tp, l + z, tp + z), CornerRadius(z * .235f))) }) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF14967C), Color(0xFF053B30)), Offset(l - z * .25f, tp - z * .25f), Offset(l + z * .65f, tp + z * 1.25f)), Offset(l, tp), Size(z, z))
            drawRect(Brush.radialGradient(listOf(Color(0x47FFFFFF), Color(0x00FFFFFF)), Offset(cx, tp + z * .39f), z * .66f), Offset(l, tp), Size(z, z))
            // the launcher shows the middle 72 of the icon's 108 units
            val u = z / 72f; translate(l - 18 * u, tp - 18 * u) { scale(u, u, Offset.Zero) {
                val gr = Brush.verticalGradient(listOf(Color(0xFFFFE08A), Color(0xFFE9A817)), 30f, 78f)
                fun p(d: String) = PathParser().parsePathString(d).toPath()
                drawPath(p("M33,78 L33,51 A21,21 0 0 1 75,51 L75,78"), gr, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p("M38.5,78 L38.5,52 A15.5,15.5 0 0 1 69.5,52 L69.5,78"), Color(0x73FFFFFF), style = Stroke(1.3f, cap = StrokeCap.Round))
                drawPath(p("M55.99,40.69 A10.5,10.5 0 1 0 63.26,55.96 A8.6,8.6 0 1 1 55.99,40.69 Z"), gr)
                drawPath(p("M64.5,38.8 Q64.5,42 67.7,42 Q64.5,42 64.5,45.2 Q64.5,42 61.3,42 Q64.5,42 64.5,38.8 Z"), Color(0xFFFFF3C4))
            } }
        }
    }
    fun pill(str: String, cx: Float, cy: Float, at: Float, to: Float, px: Float = 42f, on: Boolean = false) {
        val k = snap(t - at); val a = cl((t - at) / .12f) * (1 - cl((t - to) / .25f)); if (a <= 0) return
        val m = measure(str, px, 700, if (on) Color(0xFF04221A) else ink); val w = m.size.width + px * 1.7f; val h = px * 2.25f
        layer(a) { scale(.7f + .3f * k, .7f + .3f * k, Offset(cx, cy)) {
            drawRoundRect(if (on) mint else Color(0xE6173B30), Offset(cx - w / 2, cy - h / 2), Size(w, h), CornerRadius(h / 2)); drawRoundRect(Color.White.copy(alpha = .30f), Offset(cx - w / 2, cy - h / 2), Size(w, h), CornerRadius(h / 2), style = Stroke(2.5f))
            drawText(m, topLeft = Offset(cx - m.size.width / 2f, cy - m.size.height / 2f))
        } }
    }

    fun draw() {
        val a0 = f(9.4f); val aSheet = f(13.25f); val aListen = f(16.68f); val aRead = f(21.5f); val aCount = f(26.55f); val aOff = f(30.5f); val aYours = f(32.62f)
        val aSet = f(34.45f); val aBg = f(37.1f); val aWall = f(38.5f); val aFull = f(40.45f); val aLight = f(41.7f); val aRem = f(43.75f); val aText = f(48.6f); val aSaved = f(53.6f); val aEnd = f(58.45f)
        val bob = sin(t * 1.1f) * 7

        when {
            // 1. The salam, written from right to left
            t < f(1.6f) -> {
                ground("hilal", dim = .18f)
                val m = tm.measure(AnnotatedString("السلام عليكم"), TextStyle(color = ink, fontSize = (190 / DEN).sp, fontFamily = salamFont)); val k = ease((t - .35f) / 1.65f)
                val x = (W - m.size.width) / 2; val y = 800f; val go = 1 - cl((t - f(1.6f) + .28f) / .28f); val edge = x + m.size.width * (1 - k) - 60
                layer(go) {
                    s.drawContext.canvas.saveLayer(Rect(0f, 0f, W, H), Paint()); drawText(m, topLeft = Offset(x, y))
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), edge - 70, edge + 70), Offset.Zero, Size(W, H), blendMode = BlendMode.DstIn); s.drawContext.canvas.restore()
                    text("Peace be upon you", W / 2, y + m.size.height + 10, 44f, 600, soft, cl((t - 1.5f) / .5f))
                }
            }
            // 2. The name, and what is inside
            t < a0 -> {
                ground("hilal", dim = .18f); val t0 = f(1.68f)
                val up = ease((t - f(6.95f)) / .8f)
                val y0 = mix(610f, 168f, up); icon(W / 2, y0, mix(300f, 140f, up), snap(t - t0))
                val name = cl((t - f(2.1f)) / .2f)
                text("Daily Dua", W / 2, y0 + mix(200f, 84f, up) + (1 - out((t - f(2.1f)) / .5f)) * 40, mix(132f, 88f, up), 800, ink, name)
                pill("Duas", 262f, 1100f, f(3.72f), f(6.95f), 50f); pill("Surahs", 530f, 1100f, f(4.85f), f(6.95f), 50f); pill("Tasbih", 822f, 1100f, f(5.98f), f(6.95f), 50f)
                val r = out((t - f(6.95f)) / 1.1f)
                phone(Cam(W / 2, mix(2700f, 1168f, r) + bob, 660f)) { bg("hilal"); ui("today_d") }
            }
            // 3. Today and one dua
            t < aListen -> {
                ground("hilal")
                val z = ease((t - aSheet) / .7f) * (1 - ease((t - aListen + .35f) / .35f))
                phone(Cam(W / 2, mix(1168f, 900f, z) + bob, mix(660f, 900f, z))) {
                    bg("hilal"); steps(.28f, 0f to "today_d", aSheet to "sheet_waking"); tap(500f, 1490f, aSheet - .08f)
                    ring(Rect(60f, 1262f, 1020f, 1662f), f(13.45f), f(14.4f)); ring(Rect(78f, 1702f, 1002f, 1846f), f(14.42f), f(15.75f), 28f); ring(Rect(78f, 1850f, 930f, 1986f), f(15.78f), f(16.5f), 28f)
                }
                veil(z); head("Your day, ready", 168f, a0 + .1f, aSheet - .1f); head("Read, say, understand", 168f, aSheet + .05f, aListen - .25f, 80f)
            }
            // 4. Listening
            t < aRead -> {
                ground("quds"); head("Listen and follow", 168f, aListen + .05f, aRead - .25f)
                val z = ease((t - f(18.7f)) / .7f) * (1 - ease((t - aRead + .35f) / .35f))
                phone(Cam(W / 2, mix(1168f, 1300f, z) + bob, mix(660f, 830f, z))) {
                    bg("quds"); steps(.22f, 0f to "falaq_0", f(18.05f) to "falaq_1", f(18.85f) to "falaq_2", f(19.55f) to "falaq_3", f(20.2f) to "falaq_4", f(20.85f) to "falaq_5"); tap(540f, 2135f, f(18.02f), 200f, 200f)
                }
            }
            // 5. Reading: the pages turn from left to right
            t < aCount -> {
                ground("mushaf"); val sw = f(24.55f)
                head("Turn the pages", 168f, aRead + .05f, sw - .2f); head("Or make it bigger", 168f, sw - .02f, aCount - .2f)
                phone(Cam(W / 2, 1168f + bob, 660f)) {
                    drawRect(Color.Black, size = Size(1080f, 2400f)); val p1 = ease((t - f(22.55f)) / .5f); val p2 = ease((t - f(23.45f)) / .5f)
                    if (t < sw) {
                        ui(if (p2 > .5f) "mushaf_3" else if (p1 > .5f) "mushaf_2" else "mushaf_1")
                        if ((p1 > 0 && p1 < 1) || (p2 > 0 && p2 < 1)) clipRect(0f, 338f, 1080f, 1985f) { val (n, k) = if (p2 > 0) 2 to p2 else 1 to p1; drawRect(Color.Black, size = Size(1080f, 2400f)); ui("mushaf_$n", x = 1080 * k); ui("mushaf_${n + 1}", x = -1080 * (1 - k)) }
                    } else steps(.2f, sw to "text_32", f(25.3f) to "text_40", f(25.8f) to "text_48")
                    finger(f(25.28f) to Offset(972f, 2062f), f(25.78f) to Offset(972f, 2062f))
                }
            }
            // 6. Counting
            t < aYours -> {
                ground("tasbih")
                val n = ((t - f(27.85f)) / .27f).let { if (it < 0) 0 else floor(it).toInt() + 1 }.coerceAtMost(if (t < aOff) 9 else 9)
                val z = ease((t - f(27.2f)) / .7f) * (1 - ease((t - aOff + .5f) / .6f)); val off = ease((t - aOff - .05f) / .22f) * (1 - ease((t - f(31.75f)) / .25f))
                val vol = t > f(29.05f) && t < aOff - .15f; val shake = if (off > .9f) sin(t * 95) * 2.2f * (if (((t * 2.6f) % 1f) < .28f) 1f else 0f) else 0f
                val cam = Cam(W / 2 - 60 * z + shake, mix(1168f, 860f, z) + bob, mix(660f, 880f, z))
                phone(cam) {
                    bg("tasbih"); val m = if (t > f(31.75f)) 12 else n; ui("count_%02d".format(m))
                    if (t < f(29.05f)) for (i in 0 until 5) { val at = f(27.85f) + i * .27f; if (abs(t - at) < .3f) { val d = t - at; if (d > 0) drawCircle(Color.White.copy(alpha = .5f * (1 - d / .3f)), 70f + 120f * d / .3f, Offset(185f, 1960f), style = Stroke(8f)) } }
                    if (t < f(29.05f) && t > f(27.5f)) { val b = abs(sin((t - f(27.85f)) / .27f * PI.toFloat())); drawCircle(Color.White.copy(alpha = .8f), 48f + 10f * b, Offset(185f, 1960f + 0f)) ; drawCircle(Color(0xFF0A6B57), 48f + 10f * b, Offset(185f, 1960f), style = Stroke(5f)) }
                    if (off > 0) drawRect(Color.Black.copy(alpha = off), size = Size(1080f, 2400f))
                }
                veil(z); head("Count your zikr", 168f, aCount + .05f, aOff - .25f); head("Even with the screen off", 168f, aOff, aYours - .2f, 76f)
                // the volume key, pressed
                if (vol || off > .5f) { val k = cam.w / 1080; val b = if (vol) abs(sin((t - f(27.85f)) / .27f * PI.toFloat())) else (if (((t * 2.6f) % 1f) < .28f) 1f else 0f); val x = cam.cx + cam.w / 2 + 24 * k; val y = cam.cy - 1200 * k + 830 * k
                    drawRoundRect(gold, Offset(x - 2 - 5 * b, y - 72 * k), Size(14 * k, 144 * k), CornerRadius(7 * k))
                    for (i in 0..1) { val q = ((t / .54f + i * .5f) % 1f); drawArc(gold.copy(alpha = .75f * (1 - q)), -50f, 100f, false, Offset(x - 20 + 40 * q - 40, y - 50 - 40 * q), Size(100 + 80 * q, 100 + 80 * q), style = Stroke(6f, cap = StrokeCap.Round)) } }
            }
            // 7. Make it yours
            t < aSet -> {
                val ids = listOf("sakura", "ocean", "dusk", "twilight"); val i = ((t - aYours) / .46f).toInt().coerceIn(0, 3)
                ground(listOf("lanterns", "layl", "minarets", "sakura")[i], listOf("emerald", "ocean", "dusk", "rose")[i], dim = .20f)
                head("Now, make it", 800f, aYours, aSet - .22f, 116f, at = listOf(f(32.66f), f(33.2f), f(33.42f))); head("yours.", 936f, f(33.58f), aSet - .22f, 190f)
            }
            // 8. Colours, then the background
            t < aWall -> {
                val cs = listOf(f(35.65f) to "ocean", f(36.0f) to "dusk", f(36.35f) to "twilight", f(36.7f) to "rose", f(37.1f) to "emerald"); val st = cs.lastOrNull { t >= it.first }?.second ?: "emerald"
                val ds = listOf(f(37.55f) to "kaaba", f(37.95f) to "madinah", f(38.3f) to "quds"); val de = ds.lastOrNull { t >= it.first }?.second ?: "dunes"
                ground(de, st); head("Choose your colour", 168f, aSet + .1f, aBg - .15f, 84f); head("Choose your background", 168f, aBg + .05f, aWall - .1f, 74f)
                val z = ease((t - f(35.1f)) / .6f)
                phone(Cam(W / 2, mix(1168f, 1390f, z) + (1 - out((t - aSet) / .7f)) * 1500 + bob, mix(660f, 890f, z))) {
                    bg(de, st)
                    steps(.14f, 0f to "settings_d", cs[0].first to "settings_ocean", cs[1].first to "settings_dusk", cs[2].first to "settings_twilight", cs[3].first to "settings_rose", cs[4].first to "settings_d", ds[0].first to "design_kaaba", ds[1].first to "design_madinah", ds[2].first to "design_quds")
                    if (st != "emerald") clipPath(Path().apply { addRoundRect(RoundRect(Rect(766f, 893f, 963f, 1232f), CornerRadius(45f))) }) { backdrop("moon", st, true, 766f, 893f, 197f, 998f, 1717f, 7f) }
                    finger(*(cs.take(4).mapIndexed { i, c -> c.first to Offset(346f + 182f * i, 638f) } + ds.map { it.first to Offset(865f, 1060f) }).toTypedArray())
                }
            }
            // 9. Every design, moving
            t < aFull -> {
                drawRect(deep); val ids = backgroundDesigns.filter { it.first != "plain" }; val tw = 232f; val th = 306f; val z = ease((t - aFull + .5f) / .5f)
                scale(1f + z * 3.4f, 1f + z * 3.4f, Offset(540f - 0f, 1330f)) {
                    ids.forEachIndexed { i, (id, label) ->
                        val c = i % 4; val r = i / 4; val k = snap((t - aWall - (c + r) * .055f) * 1.1f); if (k > 0) {
                            val x = 40f + c * 256f; val y = 330f + r * 312f + (1 - k) * 90; val vw = 560f
                            layer(cl((t - aWall - (c + r) * .055f) / .15f)) {
                                clipPath(Path().apply { addRoundRect(RoundRect(Rect(x, y, x + tw, y + th - 16), CornerRadius(34f))) }) { backdrop(id, "emerald", true, x, y, tw, vw, vw * (th - 16) / tw, t)
                                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC04100C)), y + th - 100, y + th - 16), Offset(x, y + th - 100), Size(tw, 84f)) }
                                drawRoundRect(Color.White.copy(alpha = .22f), Offset(x, y), Size(tw, th - 16), CornerRadius(34f), style = Stroke(2f)); text(label, x + tw / 2, y + th - 58, 25f, 700)
                            }
                        }
                    }
                }
                drawRect(Brush.verticalGradient(listOf(deep, deep.copy(alpha = 0f)), 200f, 330f), Offset.Zero, Size(W, 330f), alpha = 1 - z)
                val n = (20 * out((t - aWall) / .7f)).roundToInt(); text("$n designs", W / 2, 118f, 104f, 800, ink, cl((t - aWall) / .12f) * (1 - z)); text("and every one of them moves", W / 2, 246f, 42f, 600, soft, cl((t - f(39.7f)) / .3f) * (1 - z))
            }
            t < aLight -> {
                val seq = listOf("sakura", "madinah", "lanterns", "moon"); val d = (aLight - aFull) / seq.size; val i = ((t - aFull) / d).toInt().coerceIn(0, 3); val id = seq[i]
                ground(id, dim = .16f); head(backgroundDesigns.first { it.first == id }.second, 168f, aFull + i * d, aFull + (i + 1) * d - .02f, 96f)
                phone(Cam(W / 2, 1168f + bob, 660f * (1 + .05f * (1 - out((t - aFull - i * d) / .4f))))) { bg(id); ui("today_done3") }
            }
            // 10. Light and dark
            t < aRem -> {
                val on = f(41.98f); val back = f(43.0f); val k = ease((t - on) / .55f); val b = ease((t - back) / .55f); val r0 = 2300f
                ground("moon"); val lt = { ground("moon", dark = false, dim = .20f) }
                val c0 = Offset(W / 2, 1168f)
                if (k > 0 && b < 1) { clipPath(Path().apply { fillType = PathFillType.EvenOdd; addOval(Rect(c0, r0 * k)); if (b > 0) addOval(Rect(c0, r0 * b)) }) { lt() } }
                val lit = k > .41f && b < .41f
                head("Go light", 168f, on - .02f, back - .05f, 104f, if (lit) darkInk else ink); head("Go dark", 168f, back + .22f, aRem - .15f, 104f)
                phone(Cam(W / 2, 1168f + bob, 660f), dark = !lit) { bg("moon"); ui("settings_d")
                    if (k > 0 && b < 1) clipPath(Path().apply { fillType = PathFillType.EvenOdd; val c1 = Offset(540f, 1420f); addOval(Rect(c1, 2700f * k)); if (b > 0) addOval(Rect(c1, 2700f * b)) }) { bg("moon", dark = false); ui("settings_l")
                        clipPath(Path().apply { addRoundRect(RoundRect(Rect(766f, 893f, 963f, 1232f), CornerRadius(45f))) }) { backdrop("moon", "emerald", false, 766f, 893f, 197f, 998f, 1717f, 7f) } }
                    finger(on - .05f to Offset(540f, 1485f), back - .05f to Offset(840f, 1485f)) }
            }
            // 11. Reminders
            t < aText -> {
                ground("minarets")
                val z = ease((t - f(44.2f)) / .6f) * (1 - ease((t - f(48.0f)) / .45f))
                phone(Cam(W / 2, mix(1168f, 1330f, z) + bob, mix(660f, 880f, z))) {
                    bg("minarets"); steps(.2f, 0f to "settings_rem", f(44.2f) to "rem_0", f(44.75f) to "rem_1", f(46.0f) to "rem_2", f(47.05f) to "rem_3", f(47.55f) to "rem_5", f(48.0f) to "rem_saved")
                    tap(330f, 1810f, f(44.15f)); ring(Rect(172f, 688f, 908f, 866f), f(44.95f), f(45.9f), 30f); ring(Rect(340f, 878f, 740f, 1302f), f(46.02f), f(46.95f)); ring(Rect(166f, 1384f, 914f, 1514f), f(47.07f), f(47.9f), 50f)
                }
                veil(z); head("Set your reminders", 168f, aRem + .05f, aText - .2f, 84f)
            }
            // 12. Reading settings, with the live preview
            t < aSaved -> {
                ground("mihrab"); head("Read it your way", 168f, aText + .05f, aSaved - .2f, 90f)
                val z = ease((t - f(48.9f)) / .6f)
                phone(Cam(W / 2, mix(1168f, 1185f, z) + bob, mix(660f, 700f, z))) {
                    bg("mihrab"); val top = 2848f
                    val st = listOf(0f to "tall_settings", f(49.55f) to "tall_a40", f(50.65f) to "tall_notrans", f(51.8f) to "tall_nomeaning"); val i = st.indexOfLast { t >= it.first }; val k = ease((t - st[i].first) / .22f)
                    fun part(n: String, a: Float) {
                        if (a <= 0) return; val im = pic(n); fun p(sy: Int, h: Int, dy: Int) = drawImage(im, IntOffset(0, sy), IntSize(1080, h), IntOffset(0, dy), IntSize(1080, h), alpha = a, filterQuality = FilterQuality.Medium)
                        p(0, 130, 0); p(top.toInt(), 1985, 130); p(4930, 270, 2130)
                    }
                    if (i > 0 && k < 1) { part(st[i - 1].second, 1 - k * k); part(st[i].second, 1 - (1 - k) * (1 - k)) } else part(st[i].second, 1f)
                    val dy = 130f - top; finger(f(49.5f) to Offset(880f, 2922f + dy), f(50.6f) to Offset(905f, 3126f + dy), f(51.75f) to Offset(905f, 3303f + dy))
                }
            }
            // 13. What stays saved
            t < aEnd -> {
                ground("kaaba"); head("Saved on your phone", 168f, aSaved + .05f, aEnd - .25f, 82f); val o = ease((t - aEnd + .4f) / .4f) * 1700
                fun one(n: String, at: Float, cx: Float, cy: Float, w: Float, rot: Float, d: String) { val k = out((t - at) / .7f); if (t > at) phone(Cam(cx, cy + (1 - k) * 1500 + o + sin(t * 1.1f + cx) * 7, w), rot = rot * k) { bg(d); ui(n) } }
                one("favs", f(53.95f), 270f, 1120f, 470f, -7f, "sakura"); one("rem_saved", f(54.85f), 810f, 1120f, 470f, 7f, "minarets"); one("today_done3", f(56.0f), 540f, 1230f, 560f, 0f, "kaaba")
            }
            // 14. The end
            else -> {
                ground("quds", dim = .10f); val g = cl((t - aEnd) / .3f); drawRect(deep.copy(alpha = .25f * g))
                icon(W / 2, 520f, 290f, snap(t - aEnd - .12f)); text("Daily Dua", W / 2, 715f + (1 - out((t - f(58.7f)) / .5f)) * 40, 140f, 800, ink, cl((t - f(58.7f)) / .2f))
                sub("A little remembrance, every day", 918f, f(59.95f), 99f, 50f, ink)
            }
        }
        // cut flashes stay soft: a short dip between chapters
        for (c in listOf(aListen, aRead, aCount, aSet, aRem, aText, aSaved, aEnd)) { val d = abs(t - c); if (d < .12f) drawRect(deep.copy(alpha = .55f * (1 - d / .12f))) }
        if (t < .3f) drawRect(deep.copy(alpha = 1 - t / .3f)); if (t > DUR - .5f) drawRect(deep.copy(alpha = cl((t - DUR + .5f) / .45f)))
    }
}

/** args: stills t1,t2,... | video start end out.mp4 */
fun film(a: List<String>) {
    var now by mutableStateOf(0f); val caches = HashMap<String, BackdropCache>()
    val sc = ImageComposeScene(W.toInt(), H.toInt(), Density(DEN)) { val m = rememberTextMeasurer(256); Canvas(Modifier.fillMaxSize()) { Film(this, now, m, caches).draw() } }
    var n = 0L; fun shot(t: Float): org.jetbrains.skia.Image { now = t; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); n++; return sc.render(n * 33_333_333L) }
    if (a[0] == "stills") { java.io.File("/home/claude/film/st").mkdirs(); for (x in a[1].split(",")) { val s0 = System.nanoTime(); shot(x.toFloat()); val im = shot(x.toFloat()); java.io.File("/home/claude/film/st/t%05.2f.png".format(x.toFloat())).writeBytes(im.encodeToData(org.jetbrains.skia.EncodedImageFormat.JPEG, 92)!!.bytes); println("$x ${(System.nanoTime() - s0) / 2_000_000} ms") } }
    else {
        val f0 = (a[1].toFloat() * 30).roundToInt(); val f1 = (a[2].toFloat() * 30).roundToInt(); val tmp = a[3].replace(".mp4", ".part.mp4")
        val p = ProcessBuilder("ffmpeg", "-y", "-v", "error", "-f", "rawvideo", "-pix_fmt", "bgra", "-s", "1080x1920", "-r", "30", "-i", "-", "-c:v", "libx264", "-preset", "medium", "-crf", "14", "-pix_fmt", "yuv420p", "-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-vf", "scale=out_color_matrix=bt709:out_range=tv", "-threads", "1", tmp).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        val o = p.outputStream; val info = org.jetbrains.skia.ImageInfo(1080, 1920, org.jetbrains.skia.ColorType.BGRA_8888, org.jetbrains.skia.ColorAlphaType.PREMUL); val bm = org.jetbrains.skia.Bitmap().apply { allocPixels(info) }
        shot(f0 / 30f)
        for (i in f0 until f1) { val im = shot(i / 30f); im.readPixels(bm); o.write(bm.readPixels()!!); im.close(); if (i % 60 == 0) println("${i / 30}s") }
        o.close(); if (p.waitFor() == 0) java.io.File(tmp).renameTo(java.io.File(a[3]))
    }
}
