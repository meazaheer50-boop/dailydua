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
/** Time added in the opening (none now), and for the prayer times scene. */
const val NEWL = 0f; const val PRAY = 0f
const val DUR = 69.2f + NEWL + .5f + PRAY
/** Voice time to film time: the pauses added between sections. Must match cut.py. */
fun f(v: Float) = v + when { v < 1.55f -> 0.6f; v < 3.3f -> 1.5f; v < 16.5f -> 1.5f + NEWL; v < 32.5f -> 1.5f + NEWL + PRAY; v < 41.65f -> 1.75f + NEWL + PRAY; v < 43.7f -> 3.25f + NEWL + PRAY; v < 58.4f -> 3.55f + NEWL + PRAY; else -> 4.15f + NEWL + PRAY }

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
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0F8A74), Color(0xFF03302A)), tp, tp + z), Offset(l, tp), Size(z, z))
            drawRect(Brush.radialGradient(listOf(Color(0x6158E0C4), Color(0x0058E0C4)), Offset(l + z * .58f, tp + z * .40f), z * .56f), Offset(l, tp), Size(z, z))
            // the same shapes as the launcher icon, on a square of 100 units
            val u = z / 100f; translate(l, tp) { scale(u, u, Offset.Zero) {
                fun p(d: String, eo: Boolean = false) = PathParser().parsePathString(d).toPath().apply { if (eo) fillType = PathFillType.EvenOdd }
                rotate(32f, Offset(48f, 52f)) { drawPath(p("M15.86,29.91A39,39 0 1 0 80.14,29.91A34,34 0 1 1 15.86,29.91Z"), Brush.linearGradient(0f to Color(0xFFFFE9A0), .45f to Color(0xFFFFC63F), 1f to Color(0xFFE08E12), start = Offset(20f, 16f), end = Offset(70f, 92f))) }
                rotate(14f, Offset(48f, 52f)) { drawPath(p("M11.73,53.95A36.27,36.27 0 0 0 59.70,86.32"), Color(0xCCFFF6D6), style = Stroke(1.1f, cap = StrokeCap.Round)) }
                translate(-6.2f, -8f) { scale(1.06f, 1.06f, Offset.Zero) {
                    val gr = Brush.verticalGradient(listOf(Color.White, Color(0xFFFFF1CC)), 28f, 66f)
                    drawPath(p("M49.72,31.49L54.65,30.39V53.67H60V58.61H51.1Q49.72,58.61 49.72,57.4Z M71,53.67H76.16V47.71L81.1,46.62V57.4Q81.1,58.61 79.7,58.61H71ZM61.800000000000004,50.4Q64.7,48.8 65.4,45.8Q66.10000000000001,48.8 69.0,50.4ZM38.0,50.4Q40.9,48.8 41.6,45.8Q42.300000000000004,48.8 45.2,50.4Z"), gr)
                    drawPath(p("M58.7,55.4A6.7,6.7 0 1 1 72.10000000000001,55.4A6.7,6.7 0 1 1 58.7,55.4ZM63.35000000000001,55.4A2.05,2.05 0 1 0 67.45,55.4A2.05,2.05 0 1 0 63.35000000000001,55.4Z", true), gr)
                    drawPath(p("M34.9,55.4A6.7,6.7 0 1 1 48.300000000000004,55.4A6.7,6.7 0 1 1 34.9,55.4ZM39.550000000000004,55.4A2.05,2.05 0 1 0 43.65,55.4A2.05,2.05 0 1 0 39.550000000000004,55.4Z", true), gr)
                    drawPath(p("M34.9,55.4H37A4.6,4.6 0 0 0 40,59.699999999999996V66.89999999999999L34.9,68.6Z"), gr)
                    drawPath(p("M73.7,34.2 Q74.668,37.632 78.10000000000001,38.6 Q74.668,39.568000000000005 73.7,43.0 Q72.732,39.568000000000005 69.3,38.6 Q72.732,37.632 73.7,34.2 ZM83.7,34.2 Q84.668,37.632 88.10000000000001,38.6 Q84.668,39.568000000000005 83.7,43.0 Q82.732,39.568000000000005 79.3,38.6 Q82.732,37.632 83.7,34.2 Z"), Color(0xFFFFD25A))
                } }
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

    // ---- the app's own motions, rebuilt from pieces of the captured screens
    /** A piece of a screen, moved, scaled about its middle (or [pv]) or faded. */
    fun part(n: String, r: Rect, dx: Float = 0f, dy: Float = 0f, sx: Float = 1f, sy: Float = sx, a: Float = 1f, pv: Offset? = null) {
        if (a <= 0f || r.width < 1f || r.height < 1f) return
        val o = IntOffset(r.left.roundToInt(), r.top.roundToInt()); val z = IntSize(r.width.roundToInt(), r.height.roundToInt())
        translate(dx, dy) { scale(sx, sy, pv ?: r.center) { drawImage(pic(n), o, z, o, z, alpha = cl(a), filterQuality = FilterQuality.Medium) } }
    }
    fun rr(r: Rect, rad: Float) = Path().apply { addRoundRect(RoundRect(r, CornerRadius(rad))) }
    /** Draws without the given shapes, so they can be drawn on their own. */
    fun hole(vararg h: Path, b: () -> Unit) { if (h.isEmpty()) b() else s.withT({ for (p in h) clipPath(p, ClipOp.Difference) }, b) }
    inner class Press(val r: Rect, val rad: Float, val at: Float, val amt: Float = .06f)
    /** The app's liquid press: the button swells, wobbles back, and light blooms under the finger. */
    fun swell(at: Float): Float { val d = t - at; return if (d < -.1f || d > .6f) 0f else if (d < .04f) ease((d + .1f) / .14f) else exp(-8.6f * (d - .04f)) * cos(18.6f * (d - .04f)) }
    fun scr(n: String, a: Float = 1f, vararg ps: Press) {
        val on = ps.filter { t > it.at - .1f && t < it.at + .55f }
        if (on.isEmpty()) { ui(n, a); return }
        hole(*on.map { rr(it.r, it.rad) }.toTypedArray()) { ui(n, a) }
        for (q in on) { val k = maxOf(0f, swell(q.at)); val sx = 1 + q.amt * k; val sy = 1 + q.amt * .45f * k
            scale(sx, sy, q.r.center) { clipPath(rr(q.r, q.rad)) { part(n, q.r, a = a); if (k > .01f) { val g = maxOf(q.r.width * .5f, q.r.height * .9f); drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .42f * k * a), Color.Transparent), q.r.center, g), g, q.r.center) } } } }
    }
    /** Changes screens the way [steps] does, with buttons that answer the finger. */
    fun live(d: Float, n: List<Pair<Float, String>>, vararg ps: Press) {
        val i = n.indexOfLast { t >= it.first }.coerceAtLeast(0); val k = ease((t - n[i].first) / d)
        if (i > 0 && k < 1f) { scr(n[i - 1].second, 1f - k * k, *ps); scr(n[i].second, 1f - (1 - k) * (1 - k), *ps) } else scr(n[i].second, 1f, *ps)
    }
    /** Cards that come up one after another, as when a tab opens. The bar at the bottom stays. */
    fun stagger(n: String, cuts: List<Float>, from: Float, bar: Boolean = true) {
        if (t > from + 1.3f) { ui(n); return }
        part(n, Rect(0f, 0f, 1080f, cuts[0]))
        for (i in 0 until cuts.size - 1) { val d = t - from - i * .06f; val lift = if (d <= 0) 74f else 74f * exp(-6.5f * d) * cos(7.5f * d); clipRect(0f, cuts[0], 1080f, cuts.last()) { part(n, Rect(0f, cuts[i], 1080f, cuts[i + 1]), dy = lift, a = ease(d / .34f)) } }
        if (bar) part(n, Rect(0f, cuts.last(), 1080f, 2400f))
    }
    val pageInk get() = page32
    // ---- the Settings screen as one long page. [sc] is how far it is scrolled; [q] 0..1 lets the saved reminder in.
    val row0 = 2073f; val rowH = 176f
    fun page(n: String, sc: Float, q: Float = 1f, a: Float = 1f) {
        if (a <= 0f) return; val im = pic(n)
        fun band(y0: Float, y1: Float, dy: Float) { val o = IntOffset(0, y0.roundToInt()); val z = IntSize(1080, (y1 - y0).roundToInt()); translate(0f, dy) { drawImage(im, o, z, o, z, alpha = cl(a), filterQuality = FilterQuality.Medium) } }
        band(0f, 130f, 0f)
        clipRect(0f, 130f, 1080f, 2115f) {
            if (q >= 1f) band(maxOf(0f, floor(sc) + 128f), minOf(4925f, floor(sc) + 2118f), -sc)
            else { clipRect(0f, -sc, 1080f, row0 + rowH * q - sc) { band(0f, row0 + rowH, -sc) }; band(row0 + rowH, 4925f, -sc - rowH * (1 - q)) }
        }
        band(4930f, 5200f, -2800f)
    }
    /** A flick: the page follows the finger for the first part, then runs on and slows down. */
    val flickEnd = .35f
    fun flick(x: Float): Float { val k = cl(x); val p = flickEnd; val v = 1 / (p / 2 + (1 - p) / 3); return if (k < p) v * k * k / (2 * p) else 1 - v * (1 - p) / 3 * ((1 - k) / (1 - p)).pow(3) }
    /** The finger of a flick. It comes over from [from], or fades in where it starts. */
    fun flickFinger(at: Float, d: Float, start: Offset, dist: Float, from: Pair<Float, Offset>? = null) {
        val t0 = from?.first ?: (at - .2f); val up = at + d * flickEnd; if (t < t0 || t > up + .18f) return
        val a = (if (from == null) cl((t - t0) / .15f) else 1f) * (1 - cl((t - up) / .18f)); val go = ease((t - t0) / (at - t0)); val s0 = from?.second ?: start
        val pos = s0 + (start - s0) * go - Offset(0f, dist * flick((t - at) / d)); val pr = 1 - .12f * ease((t - at + .1f) / .1f)
        drawCircle(Color.Black.copy(alpha = .28f * a), 58f * pr, pos + Offset(0f, 10f)); drawCircle(Color.White.copy(alpha = .84f * a), 52f * pr, pos); drawCircle(Color(0xFF0A6B57).copy(alpha = .5f * a), 52f * pr, pos, style = Stroke(5f))
    }
    val todayCuts = listOf(126f, 430f, 930f, 1402f, 1577f, 1757f, 1848f, 2089f, 2131f); val setCuts = listOf(126f, 418f, 1620f, 2131f)
    val card = Rect(42f, 1868f, 1038f, 2073f)
    /** The highlight in the tab bar slides from Today to Settings, stretching like a drop. */
    fun tabBar(at: Float) {
        val k = (t - at) / .42f; val l = Rect(0f, 2131f, 540f, 2400f); val r = Rect(540f, 2131f, 1080f, 2400f); val all = Rect(0f, 2131f, 1080f, 2400f)
        if (k <= 0f) { part("today_d", all); return }; if (k >= 1.25f) { part("settings_d", all); return }
        part("settings_d", l); part("today_d", r); val x0 = mix(52f, 702f, ease(k * .92f - .08f)); val x1 = mix(378f, 1027f, ease(k * 1.15f)); val h = 126f - 14f * sin(cl(k) * PI.toFloat())
        val q = Rect(x0, 2226f - h / 2, x1, 2226f + h / 2); drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8DF0D8), Color(0xFF45C4A4)), q.top, q.bottom), q.topLeft, q.size, CornerRadius(h / 2))
        val lab = ease((k - .75f) / .5f); clipPath(rr(Rect(702f, 2163f, 1027f, 2289f), 63f)) { part("settings_d", Rect(702f, 2163f, 1027f, 2289f), a = lab) }
    }
    /** A sheet that rises over the page while the page dims. */
    fun sheet(n: String, under: () -> Unit, top: Float, at: Float) {
        val k = (t - at) / .46f; if (k >= 1f) { ui(n); return }; under(); if (k <= 0f) return
        drawRect(Color.Black.copy(alpha = .52f * ease(k * 1.4f)), size = Size(1080f, 2400f)); part(n, Rect(0f, top, 1080f, 2400f), dy = (1 - out(k)) * (2400f - top))
    }
    /** The list glides from verse to verse, the way it follows the recitation. */
    fun verses(ns: List<Pair<Float, String>>, by: List<Float>, vararg ps: Press) {
        val list = Rect(0f, 491f, 1080f, 1949f); val i = ns.indexOfLast { t >= it.first }.coerceAtLeast(0); val k = ease((t - ns[i].first) / .42f)
        hole(Path().apply { addRect(list) }) { live(.18f, ns, *ps) }
        if (i == 0 || k >= 1f) { part(ns[i].second, list); return }
        val d = by[i - 1]; clipRect(0f, list.top, 1080f, list.bottom) { part(ns[i - 1].second, list, dy = -d * k, a = 1 - k * k); part(ns[i].second, list, dy = d * (1 - k), a = 1 - (1 - k) * (1 - k)) }
    }

    /** One design in the wall. As [grow] goes to 1 it turns into the full-screen background. */
    fun tile(id: String, label: String, r: Rect, rad: Float, la: Float, grow: Float = 0f) {
        clipPath(Path().apply { addRoundRect(RoundRect(r, CornerRadius(rad))) }) {
            val vw = mix(560f, W, grow); val st = BackgroundStyle.byId("emerald"); val c = DarkDuaColors; val vh = vw * r.height / r.width; val k = r.width / vw
            translate(r.left, r.top) { scale(k, k, Offset.Zero) {
                drawRect(Brush.verticalGradient(listOf(c.surface100, c.bgMid, c.surface200), 0f, vh), Offset.Zero, Size(vw, vh))
                Backdrop(s, vw, vh, (24000 + t * 1000).toLong(), 0f, 0f, st, c, tm, caches.getOrPut("tile$id") { BackdropCache() }).draw(id)
            } }
            if (grow > 0) { drawRect(deep.copy(alpha = .16f * grow), r.topLeft, r.size); drawRect(Brush.verticalGradient(listOf(deep.copy(alpha = .80f * grow), deep.copy(alpha = 0f)), 0f, 560f), Offset.Zero, Size(W, 560f)) }
            val q = r.width / 232f; if (la > 0) drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF04100C).copy(alpha = .8f * la)), r.bottom - 84 * q, r.bottom), Offset(r.left, r.bottom - 84 * q), Size(r.width, 84 * q))
        }
        if (grow < 1) drawRoundRect(Color.White.copy(alpha = .22f * (1 - grow)), r.topLeft, r.size, CornerRadius(rad), style = Stroke(2f))
        val q = r.width / 232f; if (la > 0) text(label, r.center.x, r.bottom - 42 * q, 25f * q, 700, a = la)
    }

    fun draw() {
        val a0 = f(9.4f); val aSheet = f(13.25f); val aListen = f(16.68f); val aPray = aListen - PRAY; val aRead = f(21.5f); val aCount = f(26.55f); val aOff = f(30.5f); val aYours = f(32.62f)
        val aSet = f(34.45f); val aBg = f(37.1f); val aWall = f(38.5f); val aFull = f(41.0f); val aLight = f(41.7f); val aRem = f(43.75f); val aText = f(48.6f); val aSaved = f(53.6f); val aEnd = f(58.45f)
        val scRem = 1400f; val scD = .8f; val sc1 = f(43.0f) + .48f; val sc2 = aText + .02f; val aRem1 = sc1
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
                val y0 = mix(610f, 168f, up) - 40f * ease((t - a0 + .3f) / .3f); layer(1 - ease((t - a0 + .3f) / .3f)) { icon(W / 2, y0, mix(300f, 140f, up), snap(t - t0))
                val name = cl((t - f(2.1f)) / .2f)
                text("Tam\u0101m", W / 2, y0 + mix(200f, 84f, up) + (1 - out((t - f(2.1f)) / .5f)) * 40, mix(132f, 88f, up), 800, ink, name) }
                pill("Duas", 262f, 1100f, f(3.72f), f(6.95f), 50f); pill("Surahs", 530f, 1100f, f(4.85f), f(6.95f), 50f); pill("Tasbih", 822f, 1100f, f(5.98f), f(6.95f), 50f)
                val r = out((t - f(6.95f)) / 1.1f)
                phone(Cam(W / 2, mix(2700f, 1168f, r) + bob, 660f)) { bg("hilal"); stagger("today_p", todayCuts, f(6.95f) + .38f) }
            }
            // 3. Today and one dua
            t < aPray -> {
                ground("hilal", dim = .18f)
                val z = ease((t - aSheet) / .7f) * (1 - ease((t - aPray + .35f) / .35f))
                phone(Cam(W / 2, mix(1168f, 900f, z) + bob, mix(660f, 900f, z))) {
                    bg("hilal"); val done = f(16.45f)
                    if (t < aSheet + .47f) sheet("sheet_waking_p", { scr("today_p", 1f, Press(card, 63f, aSheet - .08f, .035f)) }, 815f, aSheet) else scr("sheet_waking_p", 1f, Press(Rect(443f, 2142f, 1030f, 2283f), 70f, done, .05f))
                    tap(500f, 2002f, aSheet - .08f); tap(736f, 2212f, done)
                    ring(Rect(60f, 1262f, 1020f, 1662f), f(13.45f), f(14.4f)); ring(Rect(78f, 1702f, 1002f, 1846f), f(14.42f), f(15.75f), 28f); ring(Rect(78f, 1850f, 930f, 1986f), f(15.78f), f(16.28f), 28f)
                }
                veil(z); head("Your day, ready", 168f, a0 - .02f, aSheet - .1f); head("Read, say, understand", 168f, aSheet + .05f, aPray - .25f, 80f)
            }
            // 3b. The prayer times: the card drops in and moves the rest of the page down
            t < aListen -> {
                ground("madinah"); val dr = aPray + .55f; val u = snap((t - dr) * 1.05f); val card = Rect(42f, 436f, 1038f, 918f); val all = f(16.35f) + 2.7f
                head("Prayer times", 150f, aPray + .05f, aListen - .25f, 100f); sub("for Mauritius, every day", 282f, aPray + .5f, aListen - .25f, 46f)
                val z = ease((t - aPray - 1.0f) / .8f) * (1 - ease((t - aListen + .35f) / .35f))
                phone(Cam(W / 2, mix(1200f, 1560f, z) + bob, mix(660f, 930f, z))) {
                    bg("madinah")
                    if (t < dr) ui("today_d") else {
                        part("today_d", Rect(0f, 0f, 1080f, 430f))
                        clipRect(0f, 430f, 1080f, 2112f) {
                            if (u < .97f || t < dr + .5f) part("today_d", Rect(0f, 430f, 1080f, 2112f), dy = 512f * u) else part("today_p", Rect(0f, 942f, 1080f, 2112f), dy = 512f * (u - 1))
                            val v = snap((t - dr - .1f) * 1.05f); part("today_p", card, dy = (1 - v) * -90f, sx = mix(.94f, 1f, v), a = cl((t - dr - .1f) / .2f))
                        }
                        part("today_d", Rect(0f, 2112f, 1080f, 2400f))
                    }
                    // the five times light up one after another
                    for (i in 0..4) { val x = 137f + 187f * i; ring(Rect(x - 86f, 643f, x + 86f, 812f), all - 1.5f + i * .2f, all - 1.3f + i * .2f, 40f) }
                    ring(card, all - .25f, aListen - .35f, 54f)
                }
            }
            // 4. Listening
            t < aRead -> {
                ground("quds"); head("Listen and follow", 168f, aListen + .05f, aRead - .25f)
                val z = ease((t - f(18.7f)) / .7f) * (1 - ease((t - aRead + .35f) / .35f))
                phone(Cam(W / 2, mix(1168f, 1300f, z) + bob, mix(660f, 830f, z))) {
                    bg("quds"); val op = aListen + .42f; val k = (t - op) / .38f; val pl = f(18.02f)
                    if (k < 1f) scr("today_listen", 1 - cl(k * 1.3f), Press(Rect(42f, 1765f, 1038f, 1970f), 63f, op - .1f, .035f))
                    if (k > 0f) layer(cl(k * 1.25f)) { translate(0f, (1 - out(k)) * 600f) { scale(mix(.94f, 1f, out(k)), mix(.94f, 1f, out(k)), Offset(540f, 1200f)) {
                        val ns = listOf(0f to "falaq_0", pl + .05f to "falaq_1", f(18.85f) to "falaq_2", f(19.55f) to "falaq_3", f(20.2f) to "falaq_4", f(20.85f) to "falaq_5")
                        val i = ns.indexOfLast { t >= it.first }; val bars = i in 2..4 && t > ns[i].first + .42f; val eq = Rect(787f, 682f, 830f, 762f)
                        hole(*(if (bars) arrayOf(Path().apply { addRect(eq) }) else arrayOf())) { verses(ns, listOf(127f, 537f, 474f, 474f, 189f), Press(Rect(467f, 2132f, 613f, 2278f), 73f, pl, .13f)) }
                        if (bars) for ((b, z) in listOf(Triple(.35f, 1f, .38f), Triple(1f, .30f, .31f), Triple(.45f, .95f, .44f)).withIndex()) { val u = ease(abs(((t / z.third) % 2f) - 1f)); val h = 37f * mix(z.first, z.second, u); drawRoundRect(mint, Offset(788.5f + b * 14.5f, 722f - h / 2), Size(8f, h), CornerRadius(4f)) }
                        if (t > pl + .1f) { val u = 1 + .22f * ease(abs((((t - pl) / 1.2f) % 2f) - 1f).let { 1 - it }); hole(rr(Rect(467f, 2132f, 613f, 2278f), 73f)) { drawCircle(mint.copy(alpha = .28f), 73f * u, Offset(540f, 2205f)) } }
                    } } }
                    tap(330f, 1865f, op - .1f); tap(540f, 2205f, pl, 200f, 200f)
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
                    } else {
                        val ts = listOf(sw to "text_32", f(25.3f) to "text_40", f(25.8f) to "text_48"); val i = ts.indexOfLast { t >= it.first }.coerceAtLeast(0); val k = out((t - ts[i].first) / .32f); val body = Rect(0f, 640f, 1080f, 1975f)
                        val ps = arrayOf(Press(Rect(912f, 2002f, 1036f, 2114f), 56f, f(25.28f), .16f), Press(Rect(912f, 2002f, 1036f, 2114f), 56f, f(25.78f), .16f))
                        if (i == 0) live(.2f, listOf(0f to "mushaf_3") + ts.take(1)) else {
                            hole(Path().apply { addRect(body) }) { scr(ts[i].second, 1f, *ps) }
                            clipRect(0f, 640f, 1080f, 1975f) { drawRect(pageInk, body.topLeft, body.size); val c = Offset(1040f, 640f); val g = 1.18f; part(ts[i - 1].second, body, sx = mix(1f, g, k), a = 1 - cl(k * 1.6f), pv = c); part(ts[i].second, body, sx = mix(1 / g, 1f, k), a = cl(k * 1.6f), pv = c) }
                        }
                    }
                    finger(f(25.28f) to Offset(972f, 2062f), f(25.78f) to Offset(972f, 2062f))
                }
            }
            // 6. Counting
            t < aYours -> {
                ground("tasbih")
                val n = ((t - f(27.85f)) / .27f).let { if (it < 0) 0 else floor(it).toInt() + 1 }.coerceAtMost(if (t < aOff) 9 else 9)
                val z = ease((t - f(27.2f)) / .7f) * (1 - ease((t - aOff + .5f) / .6f)); val wake = f(32.06f); val leave = ((t - aYours + .36f) / .36f).coerceIn(0f, 1f).pow(3); val dark = listOf(f(30.95f), f(31.3f), f(31.65f)); val pulse = dark.maxOf { exp(-((t - it) / .075f).pow(2)) }
                val off = ease((t - aOff - .08f) / .2f) * (1 - ease((t - wake) / .22f))
                val vol = t > f(29.05f) && t < aOff - .15f; val shake = if (off > .9f) sin(t * 95) * 2.4f * pulse else 0f
                val cam = Cam(W / 2 - 60 * z + shake, mix(1168f, 860f, z) + bob + 1750f * leave, mix(660f, 880f, z))
                phone(cam) {
                    bg("tasbih"); val m = if (t > wake) (10 + ((t - wake - .06f) / .1f).toInt()).coerceIn(10, 12) else n; val at0 = aCount + .1f; val ring = Rect(88f, 1861f, 302f, 2075f)
                    if (t < at0 + .47f) sheet("count_00", { val y = 2658f; part("tall_today", Rect(0f, 0f, 1080f, 126f)); clipRect(0f, 126f, 1080f, 2131f) { part("tall_today", Rect(0f, y, 1080f, y + 2005f), dy = 126f - y) }; part("today_d", Rect(0f, 2131f, 1080f, 2400f)) }, 815f, at0)
                    else { val last = if (m in 1..9) f(27.85f) + (m - 1) * .27f else if (m >= 10) wake + .28f else -9f; scr("count_%02d".format(m), 1f, Press(ring, 107f, last + .02f, if (m <= 5) .13f else .08f)) }
                    if (t < f(29.05f)) for (i in 0 until 5) { val at = f(27.85f) + i * .27f; if (abs(t - at) < .3f) { val d = t - at; if (d > 0) drawCircle(Color.White.copy(alpha = .5f * (1 - d / .3f)), 70f + 120f * d / .3f, Offset(195f, 1968f), style = Stroke(8f)) } }
                    if (t < f(29.05f) && t > f(27.5f)) { val b = abs(sin((t - f(27.85f)) / .27f * PI.toFloat())); drawCircle(Color.White.copy(alpha = .8f), 48f + 10f * b, Offset(195f, 1968f)) ; drawCircle(Color(0xFF0A6B57), 48f + 10f * b, Offset(195f, 1968f), style = Stroke(5f)) }
                    if (off > 0) drawRect(Color.Black.copy(alpha = off), size = Size(1080f, 2400f))
                }
                veil(z); head("Count your zikr", 168f, aCount + .05f, aOff - .25f); head("Even with the screen off", 168f, aOff, aYours - .24f, 76f)
                // the volume key, pressed
                if (vol || (off > .5f && t > dark[0] - .15f && t < dark[2] + .3f)) { val k = cam.w / 1080; val b = if (vol) abs(sin((t - f(27.85f)) / .27f * PI.toFloat())) else pulse; val x = cam.cx + cam.w / 2 + 24 * k; val y = cam.cy - 1200 * k + 830 * k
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
                    val tb = aSet + .42f; val go = (t - tb) / .3f; val at = ds.map { it.first }; val row = Rect(88f, 885f, 992f, 1300f); val sw = listOf(696f, 226f, 226f)
                    if (t < tb + 1.35f && t < cs[0].first) {
                        if (go < .5f) { val a = 1 - cl(go * 2.5f); clipRect(0f, 0f, 1080f, 2131f) { translate(-34f * cl(go), 0f) { ui("today_p", a) } } }
                        if (go > .08f) clipRect(0f, 0f, 1080f, 2131f) { translate(67f * (1 - out(go - .08f)), 0f) { stagger("settings_d", setCuts, tb + .05f, false) } }
                        tabBar(tb)
                    } else {
                        val di = at.indexOfFirst { t < it }.let { if (it < 0) 3 else it }; val sl = if (di < 3) ease((t - at[di] + .36f) / .30f) else 0f
                        val c4 = Rect(763f, 892f, 967f, 1236f); val ps = (cs.take(4).mapIndexed { i, c -> val x = 346f + 182f * i; Press(Rect(x - 72f, 566f, x + 72f, 710f), 72f, c.first, .16f) } + at.map { Press(c4, 47f, it, .06f) }).toTypedArray()
                        val names = listOf(0f to "settings_d", cs[0].first to "settings_ocean", cs[1].first to "settings_dusk", cs[2].first to "settings_twilight", cs[3].first to "settings_rose", cs[4].first to "settings_d", at[0] to "design_kaaba", at[1] to "design_madinah", at[2] to "design_quds")
                        if (sl > 0f) { val a = if (di == 0) "settings_d" else names[5 + di].second; val b = names[6 + di].second; val d = sw[di]
                            hole(Path().apply { addRect(row) }) { ui(a) }; val edge = row.right - d * sl
                            clipRect(row.left, row.top, row.right, row.bottom) { clipRect(row.left, row.top, edge, row.bottom) { part(a, row, dx = -d * sl) }; clipRect(edge, row.top, row.right, row.bottom) { part(b, row, dx = d * (1 - sl)) } } }
                        else if (t >= at[0]) scr(names.last { t >= it.first }.second, 1f, *ps)
                        else live(.2f, names, *ps)
                    }
                    if (st != "emerald") clipPath(Path().apply { addRoundRect(RoundRect(Rect(766f, 893f, 963f, 1232f), CornerRadius(45f))) }) { backdrop("moon", st, true, 766f, 893f, 197f, 998f, 1717f, 7f) }
                    tap(864f, 2226f, aSet + .42f); finger(*(cs.take(4).mapIndexed { i, c -> c.first to Offset(346f + 182f * i, 638f) } + ds.map { it.first to Offset(865f, 1060f) }).toTypedArray())
                }
            }
            // 9. Every design, moving
            t < aFull -> {
                drawRect(deep); val ids = backgroundDesigns.filter { it.first != "plain" }; val tw = 232f; val th = 290f
                fun at(i: Int) = Offset(40f + (i % 4) * 256f, 330f + (i / 4) * 312f)
                // The Sakura picture itself grows until it is the next scene; its neighbours are pushed out and fade.
                val hero = ids.indexOfFirst { it.first == "sakura" }; val z = ease((t - aFull + .85f) / .85f); val o = at(hero)
                val r = Rect(mix(o.x, 0f, z), mix(o.y, 0f, z), mix(o.x + tw, W, z), mix(o.y + th, H, z)); val kx = r.width / tw; val ky = r.height / th
                val away = 1 - cl(z * 2.2f)
                ids.forEachIndexed { i, (id, label) -> if (i != hero && away > 0f) {
                    val d = (i % 4 + i / 4) * .055f; val k = snap((t - aWall - d) * 1.1f); if (k > 0) layer(cl((t - aWall - d) / .15f) * away) {
                        val g = at(i); val x = r.left + (g.x - o.x) * kx; val y = r.top + (g.y - o.y) * ky + (1 - k) * 90; tile(id, label, Rect(x, y, x + tw * kx, y + th * kx), 34f * kx, 1f)
                    }
                } }
                val d = (hero % 4 + hero / 4) * .055f; val k = snap((t - aWall - d) * 1.1f)
                if (k > 0) layer(cl((t - aWall - d) / .15f)) { tile("sakura", "Sakura", r.translate(0f, (1 - k) * 90), 34f * (1 - z), 1 - cl(z * 2.5f), z) }
                val n = (20 * out((t - aWall) / .7f)).roundToInt(); val ta = 1 - cl(z * 4f)
                text("$n designs", W / 2, 118f, 104f, 800, ink, cl((t - aWall) / .12f) * ta); text("and every one of them moves", W / 2, 246f, 42f, 600, soft, cl((t - f(39.4f)) / .3f) * ta)
            }
            t < aLight -> {
                val seq = listOf("sakura", "madinah", "lanterns", "moon"); val d = (aLight - aFull) / seq.size; val i = ((t - aFull) / d).toInt().coerceIn(0, 3); val id = seq[i]
                ground(id, dim = .16f); head(backgroundDesigns.first { it.first == id }.second, 168f, aFull + i * d, aFull + (i + 1) * d - .02f, 96f)
                val rise = (1 - out((t - aFull + .05f) / .6f)) * 1700
                phone(Cam(W / 2, 1168f + bob + rise, 660f * (if (i == 0) 1f else 1 + .05f * (1 - out((t - aFull - i * d) / .4f))))) { bg(id); ui("today_done3_p") }
            }
            // 10-12. Settings: one screen that scrolls from Theme to Reminders to Reading
            t < aRem1 -> {
                val on = f(41.98f); val back = f(43.0f); val k = ease((t - on) / .55f); val b = ease((t - back) / .55f); val r0 = 2300f
                ground("moon"); val lt = { ground("moon", dark = false, dim = .20f) }
                val c0 = Offset(W / 2, 1168f)
                if (k > 0 && b < 1) { clipPath(Path().apply { fillType = PathFillType.EvenOdd; addOval(Rect(c0, r0 * k)); if (b > 0) addOval(Rect(c0, r0 * b)) }) { lt() } }
                val lit = k > .41f && b < .41f
                head("Go light", 168f, on - .02f, back - .05f, 104f, if (lit) darkInk else ink); head("Go dark", 168f, back + .22f, aRem - .15f, 104f)
                phone(Cam(W / 2, 1168f + bob, 660f), dark = !lit) { bg("moon"); scr("settings_d", 1f, Press(Rect(396f, 1427f, 685f, 1542f), 57f, on - .05f, .05f), Press(Rect(694f, 1427f, 983f, 1542f), 57f, back - .05f, .05f))
                    if (k > 0 && b < 1) clipPath(Path().apply { fillType = PathFillType.EvenOdd; val c1 = Offset(540f, 1420f); addOval(Rect(c1, 2700f * k)); if (b > 0) addOval(Rect(c1, 2700f * b)) }) { bg("moon", dark = false); ui("settings_l")
                        clipPath(Path().apply { addRoundRect(RoundRect(Rect(766f, 893f, 963f, 1232f), CornerRadius(45f))) }) { backdrop("moon", "emerald", false, 766f, 893f, 197f, 998f, 1717f, 7f) } }
                    if (t < back + .2f) finger(on - .05f to Offset(540f, 1485f), back - .05f to Offset(840f, 1485f)) else flickFinger(sc1, scD, Offset(700f, 1560f), scRem, back + .2f to Offset(840f, 1485f)) }
            }
            t < aText -> {
                ground("moon"); val back = f(43.0f); val sc = scRem * flick((t - sc1) / scD)
                head("Go dark", 168f, back + .22f, aRem - .15f, 104f)
                val z = ease((t - f(44.2f)) / .6f) * (1 - ease((t - f(48.0f)) / .45f))
                val mm = ease((t - f(44.93f) - .02f) / .32f) * (1 - ease((t - f(45.5f) - .18f) / .38f))
                phone(Cam(W / 2, mix(1168f, 1330f, z) + bob - 370f * mm, mix(660f, 880f, z))) {
                    bg("moon"); val add = f(44.12f); val op = add + .08f; val sv = f(47.95f); val cl0 = sv + .1f; val dlg = Rect(118f, 521f, 962f, 1937f)
                    val opens = Rect(183f, 1539f, 897f, 1689f); val menu = Rect(183f, 1505f, 917f, 2334f); val mo = f(44.93f); val mc = f(45.5f); val hr = f(46.05f); val sa = f(47.1f); val su = f(47.38f)
                    val k = if (t < cl0) (t - op) / .34f else 1 - (t - cl0) / .16f
                    val q = ease((t - cl0 - .06f) / .34f); val row = Rect(70f, 2092f - sc, 760f, 2218f - sc); val sw = maxOf(0f, swell(add))
                    if (sw > .001f) { hole(rr(row, 40f)) { page("tall_settings", sc, q) }; scale(1 + .05f * sw, 1 + .022f * sw, row.center) { clipPath(rr(row, 40f)) { page("tall_settings", sc, q); drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .42f * sw), Color.Transparent), row.center, 345f), 345f, row.center) } } } else page("tall_settings", sc, q)
                    if (k > 0f) { drawRect(Color.Black.copy(alpha = .60f * ease(k)), size = Size(1080f, 2400f)); val z = if (t < cl0) .82f + .18f * snap((t - op) * 1.25f) else mix(.9f, 1f, cl(k))
                        layer(cl(k * 2f)) { scale(z, z, dlg.center) { clipPath(rr(dlg, 74f)) {
                            val hour = Rect(366f, 1034f, 502f, 1140f); val up = Press(Rect(373f, 890f, 499f, 1016f), 63f, hr, .10f); val typed = cl((t - f(44.5f)) / .34f)
                            val saR = Rect(692f, 1397f, 795f, 1504f); val suR = Rect(795f, 1397f, 899f, 1504f); val apm = Rect(455f, 1318f, 625f, 1372f)
                            val base = if (typed > 0f) "rem_1" else "rem_0"; val nm = Rect(215f, 752f, 470f, 812f)
                            val holes = arrayListOf<Path>(); fun h(r: Rect) { holes += Path().apply { addRect(r) } }
                            if (typed in .001f.. .999f) h(Rect(218f + 274f * typed, 748f, 506f, 816f)); if (t > mc + .08f) h(opens); if (t > hr) { h(hour); h(apm) }; if (t > sa) h(saR); if (t > su) h(suR)
                            hole(*holes.toTypedArray()) { scr(base, 1f, up, Press(up.r, 63f, hr + .2f, .10f), Press(up.r, 63f, hr + .4f, .10f), Press(opens, 37f, mo, .03f), Press(Rect(760f, 1762f, 880f, 1862f), 50f, sv, .12f)) }
                            if (typed in .001f.. .999f) { drawRect(Color(0xFF0C221B), Offset(218f + 274f * typed, 748f), Size(288f - 274f * typed, 68f)); drawRect(mint, Offset(220f + 274f * typed, 754f), Size(5f, 54f)) }
                            if (t > mc + .08f) { drawRect(Color(0xFF0C221B), opens.topLeft, opens.size); part("rem_5", opens) }
                            if (t > hr) { val r = ease((t - hr) / .6f); drawRect(Color(0xFF0C221B), hour.topLeft, hour.size); clipRect(hour.left, hour.top, hour.right, hour.bottom) { part("rem_1", hour, dy = 106f * r); part("rem_2", hour, dy = -106f * (1 - r)) }; drawRect(Color(0xFF0C221B), apm.topLeft, apm.size); part("rem_1", apm, a = 1 - r); part("rem_2", apm, a = r) }
                            for ((at, r) in listOf(sa to saR, su to suR)) if (t > at) { drawRect(Color(0xFF0C221B), r.topLeft, r.size); val q = ease((t - at) / .18f); val g = 1 + .10f * maxOf(0f, swell(at + .02f)); part("rem_2", r, sx = g, a = 1 - q); part("rem_3", r, sx = g, a = q) }
                        } } }
                        val m = if (t < mc) (t - mo - .06f) / .22f else 1 - (t - mc - .1f) / .13f
                        if (m > 0f) { val u = if (t < mc) out(m) else cl(m); layer(cl(m * 2.5f)) { scale(mix(.86f, 1f, u), mix(.72f, 1f, u), Offset(menu.center.x, menu.top)) { shadow(menu.left, menu.top + 10, menu.right, menu.bottom + 10, 12f, .4f, 18f); clipPath(rr(menu, 12f)) { part("rem_4", menu); val g = cl((t - mc + .08f) / .08f); drawRect(mint.copy(alpha = .16f * g), Offset(menu.left, 2150f), Size(menu.width, 124f)) } } } }
                    }
                    flickFinger(sc1, scD, Offset(700f, 1560f), scRem, back + .2f to Offset(840f, 1485f)); finger(add to Offset(330f, 756f), mo to Offset(520f, 1614f), mc to Offset(480f, 2210f), hr to Offset(436f, 953f), hr + .2f to Offset(436f, 953f), hr + .4f to Offset(436f, 953f), sa to Offset(744f, 1450f), su to Offset(847f, 1450f), sv to Offset(820f, 1814f))
                }
                veil(z); head("Set your reminders", 168f, aRem + .05f, aText - .2f, 84f)
            }
            t < aSaved -> {
                ground("moon"); head("Read it your way", 168f, aText + .05f, aSaved - .2f, 90f)
                val z = ease((t - f(48.9f)) / .6f)
                phone(Cam(W / 2, mix(1168f, 1185f, z) + bob, mix(660f, 700f, z))) {
                    bg("moon"); val top = 2848f; val sc = mix(scRem, 2718f, flick((t - sc2) / scD))
                    val st = listOf(0f to "tall_settings", f(49.55f) to "tall_a40", f(50.65f) to "tall_notrans", f(51.8f) to "tall_nomeaning"); val i = st.indexOfLast { t >= it.first }; val k = ease((t - st[i].first) / .22f)
                    val ddy = 130f - top; val big = f(49.55f)
                    fun moving() {
                        // Medium to Large: the highlight slides, and the preview grows
                        if (t in big..big + .45f) { val q = out((t - big) / .42f); val md = Rect(396f, 2864f, 689f, 2980f); val lg = Rect(689f, 2864f, 983f, 2980f)
                            drawRect(Color(0xFF2C403A), Offset(396f, 2866f + ddy), Size(586f, 112f)); part("tall_a40", md, dy = ddy); part("tall_settings", lg, dy = ddy)
                            val x = 293f * q; part("tall_settings", md, dx = x, dy = ddy, a = 1 - cl(q * 2)); part("tall_a40", lg, dx = x - 293f, dy = ddy, a = cl(q * 2)) }
                        for ((at, y) in listOf(f(50.65f) to 3124.5f, f(51.8f) to 3300.5f)) if (t in at - .02f..at + .30f) { val q = out((t - at) / .26f); val yy = y + ddy
                            drawRoundRect(lerp(Color(0xFF1B5A48), Color(0xFF3A4C46), q), Offset(859f, yy - 42), Size(137f, 84f), CornerRadius(42f)); drawCircle(lerp(mint, Color(0xFF93A8A0), q), 31.5f * (1 - .12f * sin(q * PI.toFloat())), Offset(mix(953.5f, 901f, q), yy)) }
                    }
                    if (i > 0 && k < 1) { page(st[i - 1].second, sc, a = 1 - k * k); page(st[i].second, sc, a = 1 - (1 - k) * (1 - k)) } else page(st[i].second, sc); moving()
                    val dy = 130f - top; flickFinger(sc2, scD, Offset(700f, 1500f), 2718f - scRem); finger(f(49.5f) to Offset(880f, 2922f + dy), f(50.6f) to Offset(905f, 3126f + dy), f(51.75f) to Offset(905f, 3303f + dy))
                }
            }
            // 13. What stays saved
            t < aEnd -> {
                ground("kaaba"); head("Saved on your phone", 168f, aSaved + .05f, aEnd - .25f, 82f); val o = ease((t - aEnd + .4f) / .4f) * 1700
                fun one(n: String, at: Float, cx: Float, cy: Float, w: Float, rot: Float, d: String) { val k = out((t - at) / .7f); if (t > at) phone(Cam(cx, cy + (1 - k) * 1500 + o + sin(t * 1.1f + cx) * 7, w), rot = rot * k) { bg(d)
                    when (n) {
                        "favs" -> scr(n, 1f, Press(Rect(85f, 443f, 199f, 557f), 57f, at + .75f, .28f), Press(Rect(85f, 680f, 199f, 794f), 57f, at + .92f, .28f))
                        "today_done3_p" -> { val q = ease((t - at - .55f) / .8f); val bar = Rect(98f, 1206f, 984f, 1242f); val num = Rect(94f, 1068f, 470f, 1168f); val hs = arrayOf(Path().apply { addRect(bar) }, Path().apply { addRect(num) })
                            if (q >= 1f) ui(n) else { hole(*hs) { ui(n) }; part("today_p", bar); clipRect(98f, 1202f, 98f + 532f * q, 1246f) { part(n, bar) }; val m = if (q < .34f) "today_p" else if (q < .8f) "today_done1_p" else n; part(m, num) } }
                        else -> ui(n)
                    } } }
                one("favs", f(53.95f), 270f, 1120f, 470f, -7f, "sakura"); one("rem_saved", f(54.85f), 810f, 1120f, 470f, 7f, "minarets"); one("today_done3_p", f(56.0f), 540f, 1230f, 560f, 0f, "kaaba")
            }
            // 14. The end
            else -> {
                ground("quds", dim = .10f); val g = cl((t - aEnd) / .3f); drawRect(deep.copy(alpha = .25f * g))
                icon(W / 2, 520f, 290f, snap(t - aEnd - .12f)); text("Tam\u0101m", W / 2, 715f + (1 - out((t - f(58.7f)) / .5f)) * 40, 140f, 800, ink, cl((t - f(58.7f)) / .2f))
                sub("A little remembrance, for a complete day", 918f, f(58.56f) + 1.24f, 99f, 46f, ink)
            }
        }
        // cut flashes stay soft: a short dip between chapters
        for (c in listOf(aPray, aListen, aRead, aCount, aSet, aSaved, aEnd)) { val d = abs(t - c); if (d < .12f) drawRect(deep.copy(alpha = .55f * (1 - d / .12f))) }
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
val page32: Color by lazy { pic("text_32").toPixelMap(20, 1300, 1, 1)[0, 0] }
