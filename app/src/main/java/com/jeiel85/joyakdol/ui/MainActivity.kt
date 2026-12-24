package com.jeiel85.joyakdol.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.joyakdol.core.Matching
import com.jeiel85.joyakdol.core.Shore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("shore", 1)) }
            var album by rememberSaveable { mutableStateOf(false) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val matching = remember(number) { Matching(Shore(number), sp.getString("log", "").orEmpty()) }
            val hour = if (album) WATERS[0] else matching.shore.water
            sound.on = on
            LaunchedEffect(hour) { (if (hour.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = hour.ink, surface = hour.ground, onSurface = hour.ink)) {
                Box(Modifier.fillMaxSize().background(hour.ground)) {
                    if (album) Album(if (matching.done) number else number - 1, hour) { album = false }
                    else key(number) {
                        Play(matching, sound, on, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { album = true }) {
                            sp.edit { putInt("shore", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

private val WORDS = listOf("하나씩 걷어 내니 물가가 잔잔해요.", "길이 막히면 물결이 도와줘요.", "닮은 것끼리는 길이 닿아요.", "서두르지 않아도 물은 기다려요.", "오늘도 한 곳, 말끔히 걷어 냈어요.")

private class Fly(var at: Offset, val speed: Offset, var life: Float, val size: Float, val beat: Float)
/** A pair that has just been taken: the way that joined the two stones, shown while they go. */
private class Gone(val kind: Int, val a: Int, val b: Int, val way: List<Pair<Int, Int>>, var done: Float = 0f)

@Composable
private fun Play(matching: Matching, sound: Sound, soundOn: Boolean, setSound: () -> Unit, save: (String) -> Unit, album: () -> Unit, next: () -> Unit) {
    val shore = matching.shore; val water = shore.water
    val haptic = LocalHapticFeedback.current
    var version by remember { mutableIntStateOf(0) }
    var time by remember { mutableFloatStateOf(0f) }
    var finished by remember { mutableStateOf(matching.done) }
    // How long ago the last pair was taken: the tower is built.
    var laid by remember { mutableFloatStateOf(if (matching.done) 99f else 0f) }
    // The stone that is held up, and how far up it has come.
    var picked by remember { mutableIntStateOf(-1) }
    var lift by remember { mutableFloatStateOf(0f) }
    // Two stones that look alike but have no way between them, and how far their shake has run.
    var shut by remember { mutableStateOf(-1 to -1) }
    var shake by remember { mutableFloatStateOf(1f) }
    // How far the stones have settled since the water last mixed them.
    var settled by remember { mutableFloatStateOf(1f) }
    val gone = remember { ArrayList<Gone>() }
    val flies = remember { ArrayList<Fly>() }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h; val bar = 60 * px; val gap = 20 * px
        val area = if (wide) Rect(0f, bar, w * .58f, h - bar) else Rect(0f, bar, w, h - 210 * px)
        val beach = remember(w, h) { Beach(shore, area, 84 * px) }

        /** What follows a pair being taken along [way], or with null one being put back. */
        fun changed(way: List<Pair<Int, Int>>?, kind: Int = 0, a: Int = 0, b: Int = 0) {
            version++; save(matching.log); picked = -1
            if (way != null) {
                gone += Gone(kind, a, b, way)
                sound.place(matching.pairs); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (matching.mixed) settled = 0f
            } else { gone.clear(); settled = 1f; sound.tok(.18f) }
            if (matching.done && !finished) { finished = true; sound.bowl(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
        }

        LaunchedEffect(w, h) {
            var last = 0L
            while (true) withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(.04f); last = t
                // The board is drawn anew only while something on it moves; a shore left alone costs nothing.
                if (finished || gone.isNotEmpty() || flies.isNotEmpty()) time += dt
                lift = if (lift > .995f) 1f else lift + (1f - lift) * (dt * 14f).coerceAtMost(1f)
                if (shake < 1f) shake = (shake + dt / .35f).coerceAtMost(1f)
                if (settled < 1f) settled = (settled + dt / .6f).coerceAtMost(1f)
                gone.removeAll { it.done += dt / .42f; it.done >= 1f }
                if (finished) laid += dt
                flies.removeAll { f -> f.at += f.speed * dt; f.life -= dt * .14f; f.life <= 0 }
                if (finished && flies.size < 26 && Random.nextFloat() < dt * 5) flies += Fly(Offset(Random.nextFloat() * w, h * (.2f + Random.nextFloat() * .6f)), Offset((Random.nextFloat() - .5f) * 30 * px, -(8 + Random.nextFloat() * 22) * px), 1f, (1.6f + Random.nextFloat() * 2) * px, Random.nextFloat() * 6f)
            }
        }

        val told = when { version < 0 -> ""; finished -> "${shore.number}번째 물가, 조약돌을 모두 걷어 냈어요"; else -> "조약돌 ${matching.left}개가 남았어요" + if (picked >= 0 && matching.at(picked) >= 0) ". ${NAMES[matching.at(picked)]} 돌을 들고 있어요" else "" }
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = told }.pointerInput(w, h) {
            awaitEachGesture {
                val down = awaitFirstDown(); if (finished) return@awaitEachGesture
                down.consume(); var far = false
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) far = true
                    change.consume()
                    if (!change.pressed) break
                }
                if (far) return@awaitEachGesture
                val cell = beach.cellAt(down.position)?.takeIf { matching.at(it) >= 0 }; val held = picked
                when {
                    cell == null || cell == held -> { picked = -1; version++ }
                    held < 0 || matching.at(held) < 0 -> { picked = cell; lift = 0f; version++; sound.tok(.16f) }
                    else -> {
                        val kind = matching.at(held); val way = matching.take(held, cell)
                        if (way != null) changed(way, kind, held, cell)
                        else {
                            // Not a pair: the stone touched is held up instead. Alike but with no way between them, the two shake their heads first.
                            if (matching.at(cell) == kind) { shut = held to cell; shake = 0f }
                            picked = cell; lift = 0f; version++; sound.tok(if (matching.at(cell) == kind) .12f else .16f)
                        }
                    }
                }
            }
        }) {
            time; version
            val c = beach.cell
            if (finished) tower(shore, area.center, minOf(area.width, area.height) * .7f, laid - .3f)
            for (cell in 0 until shore.cells) {
                val kind = matching.at(cell); if (kind < 0) continue
                val aside = if ((cell == shut.first || cell == shut.second) && shake < 1f) Offset(sin(shake * 19f) * (1 - shake) * c * .06f, 0f) else Offset.Zero
                // After a mixing the stones come up out of the water one after another, from the top left.
                val up = if (settled < 1f) ((settled * 1.6f - (cell % shore.wide + cell / shore.wide) * .6f / (shore.wide + shore.tall)) / .5f).coerceIn(0f, 1f) else 1f
                stone(kind, beach.at(cell) + aside, c, if (cell == picked) lift else 0f, up, .7f + .3f * up, water.ink)
            }
            for (g in gone) {
                val fade = (1f - g.done).coerceIn(0f, 1f)
                val path = Path().apply { beach.corner(g.way[0]).let { moveTo(it.x, it.y) }; for (p in g.way.drop(1)) beach.corner(p).let { lineTo(it.x, it.y) } }
                drawPath(path, water.ink.copy(alpha = .5f * fade), style = Stroke(c * .1f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                for (cell in listOf(g.a, g.b)) stone(g.kind, beach.at(cell), c, 1f, fade, 1f - .25f * g.done)
            }
            for (f in flies) { val a = (f.life * 3).coerceAtMost(1f) * (.5f + .5f * sin(time * 4f + f.beat)); drawCircle(Color(0xFFFFD98A).copy(alpha = .25f * a), f.size * 3.2f, f.at); drawCircle(Color(0xFFFFF6DC).copy(alpha = a), f.size, f.at) }
        }
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${shore.number}번째 물가", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = water.ink)
            Text(if (version >= 0) "${matching.left}개 남음 · ${water.name}" else "", Modifier.weight(1f).padding(start = 10.dp), color = water.ink, fontSize = 14.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", water.ink, setSound)
            Tool(Icons.Outlined.GridView, "걷어 낸 물가 보기", water.ink, album)
        }
        if (!finished) Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (version >= 0 && matching.mixed) "맞출 짝이 없어서 물결이 돌을 섞었어요"
                else if (shore.number < 3) "같은 그림 돌 두 개를 눌러요. 길은 두 번까지만 꺾여요"
                else if (shore.number < 6) "길은 빈자리와 바깥 둘레로 지나가요" else "", Modifier.weight(1f).padding(start = 4.dp), color = water.ink, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Tool(Icons.AutoMirrored.Outlined.Undo, "한 쌍 되돌리기", water.ink) { if (matching.undo()) changed(null) }
            Tool(Icons.Outlined.Lightbulb, "한 쌍 걷어 주기", water.ink) { matching.hint()?.let { (a, b) -> val kind = matching.at(a); matching.take(a, b)?.let { changed(it, kind, a, b) } } }
        }
        AnimatedVisibility(finished, Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) .42f else 1f), enter = slideInVertically { it / 2 } + fadeIn()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp)) {
                Text("조약돌 ${shore.cells}개를\n모두 걷어 냈어요", color = water.ink, fontSize = 30.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
                Text(WORDS[shore.number % WORDS.size], Modifier.padding(top = 8.dp, bottom = 20.dp), color = water.ink, fontSize = 16.sp)
                Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(water.ink, water.ground)) { Text("다음 물가로", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun Tool(icon: ImageVector, name: String, ink: Color, onClick: () -> Unit) = IconButton(onClick) { Icon(icon, name, tint = ink) }

@Composable
private fun Album(done: Int, hour: Water, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = WindowInsets.safeDrawing.add(WindowInsets(16.dp, 0.dp, 16.dp, 24.dp)).asPaddingValues(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(bottom = 8.dp)) {
                IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", tint = hour.ink) }
                Text(if (done == 0) "아직 걷어 낸 물가가\n없어요" else "조약돌을 걷어 낸 물가\n${done}곳", fontSize = 28.sp, lineHeight = 37.sp, fontWeight = FontWeight.Bold, color = hour.ink)
            }
        }
        items(done) { k ->
            val i = done - k
            // Drawn once and off the main thread, so that scrolling only moves pictures.
            val card by produceState<Pair<Shore, ImageBitmap>?>(null, i) { value = withContext(Dispatchers.Default) { Shore(i).let { it to portrait(it) } } }
            val light = card?.first?.water ?: hour
            Column(Modifier.clip(RoundedCornerShape(20.dp)).background(if (card == null) hour.ink.copy(alpha = .08f) else lerpGround(light))) {
                Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "${i}번째 물가" }) {
                    card?.let { drawImage(it.second, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
                }
                Text("${i}번째 · ${light.name}", Modifier.padding(start = 14.dp, bottom = 12.dp), color = if (card == null) hour.ink else light.ink, fontSize = 14.sp)
            }
        }
    }
}

/** A card is a little apart from the page it lies on, also when both have the same light. */
private fun lerpGround(hour: Water) = androidx.compose.ui.graphics.lerp(hour.ground, hour.ink, .07f)
