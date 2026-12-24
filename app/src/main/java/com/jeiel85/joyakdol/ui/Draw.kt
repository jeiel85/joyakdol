package com.jeiel85.joyakdol.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.jeiel85.joyakdol.core.Shore
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The water a shore lies by. */
class Water(val name: String, ground: Long, ink: Long) { val ground = Color(ground); val ink = Color(ink) }
val WATERS = listOf(Water("아침 강가", 0xFFDDE9EA, 0xFF2B3D42), Water("한낮 바닷가", 0xFFF1E6D2, 0xFF4A3B28), Water("비 갠 개울", 0xFFDCE5DA, 0xFF2E3B31), Water("달빛 여울", 0xFF182634, 0xFFE3ECF4))
val Shore.water get() = WATERS[(number - 1) % WATERS.size]
/** What each picture is called. */
val NAMES = listOf("해", "달", "별", "구름", "산", "물결", "잎", "꽃", "물방울", "하트", "마름모", "세잎", "물고기", "나비", "연", "달팽이", "나무", "집")
private val PAINT = listOf(0xFFF2A03D, 0xFFD9B73E, 0xFF5DA9E9, 0xFF7F97AA, 0xFF5E9E6A, 0xFF3FA7B5, 0xFF7CB342, 0xFFE57FA0, 0xFF4C8FE0, 0xFFE05A5A, 0xFF9B7EDE, 0xFF3F8F5F, 0xFFF07F5A, 0xFFB56BD6, 0xFFD9534F, 0xFFA9744F, 0xFF2F7D5B, 0xFFC8744A).map { Color(it) }

/** Where the stones of a shore lie in [area]: a rim of half a stone is left around them, where the ways round the outside run. The same for the screen and the touches. */
class Beach(val shore: Shore, area: Rect, most: Float) {
    /** A split screen can leave no room at all; the stones are then small, never of no size. */
    val cell = minOf(area.width / (shore.wide + 1), area.height / (shore.tall + 1), most).coerceAtLeast(4f)
    val left = area.center.x - shore.wide * cell / 2
    val top = area.center.y - shore.tall * cell / 2
    /** The middle of [c]. */
    fun at(c: Int) = Offset(left + (c % shore.wide + .5f) * cell, top + (c / shore.wide + .5f) * cell)
    /** A corner of a way: the shore's own cells start at 1, and 0 and the last lie just outside it. */
    fun corner(p: Pair<Int, Int>) = Offset(left + (p.first - .5f).coerceIn(-.32f, shore.wide + .32f) * cell, top + (p.second - .5f).coerceIn(-.32f, shore.tall + .32f) * cell)
    fun cellAt(p: Offset): Int? {
        val x = floor((p.x - left) / cell).toInt(); val y = floor((p.y - top) / cell).toInt()
        return if (x in 0 until shore.wide && y in 0 until shore.tall) y * shore.wide + x else null
    }
}

/** The picture painted on a stone, [r] high and wide around [at]. Every picture has its own colour and its own outline, for eyes that do not tell colours apart. */
fun DrawScope.picture(kind: Int, at: Offset, r: Float, alpha: Float = 1f) {
    if (r <= 0f) return
    val c = PAINT[kind % PAINT.size].copy(alpha = alpha); val line = Stroke(r * .2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun spot(x: Float, y: Float, q: Float, colour: Color = c) = drawCircle(colour, r * q, at + Offset(x * r, y * r))
    fun shape(vararg p: Float) = Path().apply { moveTo(at.x + p[0] * r, at.y + p[1] * r); for (i in 2 until p.size step 2) lineTo(at.x + p[i] * r, at.y + p[i + 1] * r); close() }
    when (kind % PAINT.size) {
        0 -> { spot(0f, 0f, .42f); for (k in 0 until 8) rotate(45f * k, at) { drawLine(c, at - Offset(0f, r * .62f), at - Offset(0f, r * .9f), r * .16f, StrokeCap.Round) } }
        1 -> drawPath(Path.combine(PathOperation.Difference, Path().apply { addOval(Rect(at, r * .8f)) }, Path().apply { addOval(Rect(at + Offset(r * .38f, -r * .2f), r * .68f)) }), c)
        2 -> drawPath(Path().apply { for (k in 0 until 10) { val a = Math.toRadians(36.0 * k - 90); val q = if (k % 2 == 0) .9f else .4f; val p = at + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * q); if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() }, c)
        3 -> { spot(-.38f, .12f, .36f); spot(.05f, -.18f, .46f); spot(.48f, .14f, .34f); drawRoundRect(c, at + Offset(-r * .74f, r * .06f), Size(r * 1.56f, r * .44f), CornerRadius(r * .22f)) }
        4 -> { drawPath(shape(-.9f, .62f, -.15f, -.7f, .5f, .62f), c); drawPath(shape(.05f, .62f, .5f, -.2f, .92f, .62f), lerp(c, Color.Black, .18f)) }
        5 -> for (j in listOf(-.38f, .08f, .54f)) {
            drawArc(c, 180f, 180f, false, at + Offset(-r * .86f, (j - .2f) * r), Size(r * .86f, r * .4f), style = line)
            drawArc(c, 0f, 180f, false, at + Offset(0f, (j - .2f) * r), Size(r * .86f, r * .4f), style = line)
        }
        6 -> { drawPath(Path().apply { moveTo(at.x - r * .7f, at.y + r * .7f); quadraticTo(at.x - r * .8f, at.y - r * .6f, at.x + r * .7f, at.y - r * .7f); quadraticTo(at.x + r * .6f, at.y + r * .8f, at.x - r * .7f, at.y + r * .7f); close() }, c); drawLine(Color.White.copy(alpha = .7f * alpha), at + Offset(-r * .5f, r * .5f), at + Offset(r * .4f, -r * .4f), r * .1f, StrokeCap.Round) }
        7 -> { for (k in 0 until 5) { val a = Math.toRadians(72.0 * k - 90); spot(cos(a).toFloat() * .5f, sin(a).toFloat() * .5f, .34f) }; spot(0f, 0f, .24f, Color(0xFFF7DC6F).copy(alpha = alpha)) }
        8 -> { drawPath(Path().apply { moveTo(at.x, at.y - r * .9f); quadraticTo(at.x + r * .75f, at.y + r * .05f, at.x + r * .55f, at.y + r * .45f); quadraticTo(at.x, at.y + r * 1.15f, at.x - r * .55f, at.y + r * .45f); quadraticTo(at.x - r * .75f, at.y + r * .05f, at.x, at.y - r * .9f); close() }, c); spot(-.18f, .3f, .12f, Color.White.copy(alpha = .7f * alpha)) }
        9 -> { spot(-.36f, -.22f, .42f); spot(.36f, -.22f, .42f); drawPath(shape(-.76f, -.02f, .76f, -.02f, 0f, .86f), c) }
        10 -> { drawPath(shape(0f, -.9f, .62f, 0f, 0f, .9f, -.62f, 0f), c); drawPath(shape(0f, -.42f, .28f, 0f, 0f, .42f, -.28f, 0f), Color.White.copy(alpha = .5f * alpha)) }
        11 -> { drawLine(c, at + Offset(0f, r * .1f), at + Offset(r * .3f, r * .9f), r * .16f, StrokeCap.Round); for (k in 0 until 3) { val a = Math.toRadians(120.0 * k - 90); spot(cos(a).toFloat() * .42f, sin(a).toFloat() * .42f - .1f, .4f) } }
        12 -> { drawOval(c, at + Offset(-r * .9f, -r * .42f), Size(r * 1.3f, r * .84f)); drawPath(shape(.3f, 0f, .92f, -.5f, .92f, .5f), c); spot(-.5f, -.1f, .1f, Color.White.copy(alpha = alpha)) }
        13 -> { for (side in listOf(-1f, 1f)) { rotate(side * 28f, at) { drawOval(c, at + Offset(side * r * .46f - r * .36f, -r * .74f), Size(r * .72f, r * .86f)) }; rotate(side * -24f, at) { drawOval(lerp(c, Color.White, .25f), at + Offset(side * r * .4f - r * .27f, r * .04f), Size(r * .54f, r * .62f)) } }; drawLine(lerp(c, Color.Black, .3f), at - Offset(0f, r * .5f), at + Offset(0f, r * .6f), r * .14f, StrokeCap.Round) }
        14 -> { drawRoundRect(c, at - Offset(r * .72f, r * .8f), Size(r * 1.44f, r * 1.6f), CornerRadius(r * .1f)); spot(0f, 0f, .3f, Color.White.copy(alpha = .85f * alpha)); drawLine(Color.White.copy(alpha = .6f * alpha), at - Offset(r * .72f, 0f), at + Offset(r * .72f, 0f), r * .08f) }
        15 -> { drawArc(c, 90f, 300f, false, at - Offset(r * .7f, r * .7f), Size(r * 1.4f, r * 1.4f), style = line); drawArc(c, 180f, 270f, false, at - Offset(r * .34f, r * .3f), Size(r * .72f, r * .72f), style = line) }
        16 -> { drawRoundRect(lerp(c, Color(0xFF7A5230), .8f), at + Offset(-r * .13f, r * .2f), Size(r * .26f, r * .72f), CornerRadius(r * .08f)); spot(0f, -.24f, .62f); spot(-.2f, -.4f, .16f, Color.White.copy(alpha = .28f * alpha)) }
        else -> { drawRect(c, at + Offset(-r * .56f, -r * .1f), Size(r * 1.12f, r * .96f)); drawPath(shape(-.86f, -.06f, 0f, -.9f, .86f, -.06f), lerp(c, Color.Black, .22f)); drawRect(Color.White.copy(alpha = .7f * alpha), at + Offset(-r * .16f, r * .28f), Size(r * .32f, r * .58f)) }
    }
}

/** A stone with its picture around [at], [d] across. One that is [picked] is lifted and ringed; [alpha] and [grown] let it come and go. */
fun DrawScope.stone(kind: Int, at: Offset, d: Float, picked: Float = 0f, alpha: Float = 1f, grown: Float = 1f, ring: Color = Color.Unspecified) {
    val s = d * .9f * grown; if (s <= 0f) return
    val up = Offset(0f, -d * .07f * picked); val corner = CornerRadius(s * .36f); val topLeft = at + up - Offset(s / 2, s / 2)
    drawRoundRect(Color.Black.copy(alpha = (.2f - .06f * picked) * alpha), topLeft - up + Offset(0f, s * .07f), Size(s, s), corner)
    drawRoundRect(lerp(Color(0xFFD9D2C3), Color(0xFFCFC6B4), (kind % 3) / 2f).copy(alpha = alpha), topLeft + Offset(0f, s * .04f), Size(s, s), corner)
    drawRoundRect(lerp(Color(0xFFF7F4EC), Color(0xFFEFE9DC), (kind % 3) / 2f).copy(alpha = alpha), topLeft, Size(s, s * .96f), corner)
    if (picked > 0f && ring != Color.Unspecified) drawRoundRect(ring.copy(alpha = .75f * picked * alpha), topLeft - Offset(s * .03f, s * .03f), Size(s * 1.06f, s * 1.02f), CornerRadius(s * .38f), style = Stroke(s * .06f))
    picture(kind, at + up - Offset(0f, s * .02f), s * .3f, alpha)
}

/** The stones that were taken, built into a little tower around [mid]; as [laid] grows from 0 they are set one on another. */
fun DrawScope.tower(shore: Shore, mid: Offset, size: Float, laid: Float = 99f) {
    if (size <= 0f) return
    val n = 5; val h = size * .15f; val foot = mid.y + n * h / 2
    drawOval(Color.Black.copy(alpha = .12f), Offset(mid.x - size * .36f, foot - h * .1f), Size(size * .72f, h * .5f))
    for (k in 0 until n) {
        val q = ((laid - k * .18f) / .4f).coerceIn(0f, 1f); if (q == 0f) continue
        val w = size * (.62f - k * .085f); val fall = (1 - q) * (1 - q) * size * .3f
        val at = Offset(mid.x + (if (k % 2 == 0) -1 else 1) * size * .015f * k, foot - h * (k + .5f) - fall)
        drawOval(lerp(Color(0xFFD9D2C3), Color(0xFFCFC6B4), (k % 3) / 2f).copy(alpha = q), Offset(at.x - w / 2, at.y - h * .46f), Size(w, h * 1.02f))
        drawOval(lerp(Color(0xFFF7F4EC), Color(0xFFEFE9DC), (k % 3) / 2f).copy(alpha = q), Offset(at.x - w / 2, at.y - h * .52f), Size(w, h * .92f))
        picture((shore.number + k * 5) % shore.kinds, at - Offset(0f, h * .08f), h * .3f, q)
    }
}

/** A shore as it lay at the start, as a picture for the album. */
fun portrait(shore: Shore, side: Int = 420) = ImageBitmap(side, side).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(side.toFloat(), side.toFloat())) {
        val beach = Beach(shore, Rect(0f, 0f, side.toFloat(), side.toFloat()), side.toFloat())
        for (c in 0 until shore.cells) stone(shore.start[c], beach.at(c), beach.cell)
    }
}
