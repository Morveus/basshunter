package io.github.morveus.basshunter.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import io.github.morveus.basshunter.logic.FrequencyScale
import io.github.morveus.basshunter.logic.Layout
import io.github.morveus.basshunter.logic.Level
import io.github.morveus.basshunter.logic.Range
import io.github.morveus.basshunter.logic.Sweep
import io.github.morveus.basshunter.logic.Target
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sin

private val tnum = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun HunterScreen(s: HunterState) {
    // Horloge d'images : balayage, oscilloscope, historique.
    val clock = remember { mutableLongStateOf(0L) }
    val history = remember { History(300) }
    LaunchedEffect(Unit) {
        var last = 0L
        var lastSample = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) s.sweepTick(min(0.1, (now - last) / 1e9))
                last = now
                if (now - lastSample > 200_000_000L) {
                    history.add(s.hz, s.sound); lastSample = now
                }
                clock.longValue = now
            }
        }
    }
    LaunchedEffect(s.toastAt) { if (s.toast != null) { delay(2200); s.toast = null } }

    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(C.bg1, C.bg0), center = Offset(500f, 300f), radius = 1600f),
        ),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 36.dp, vertical = 22.dp)) {
            Header(s)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                Column(Modifier.weight(0.64f).fillMaxHeight()) {
                    Hero(s, clock.longValue)
                    Wave(s, clock.longValue, Modifier.fillMaxWidth().height(64.dp))
                    Spacer(Modifier.height(6.dp))
                    FrequencyBar(s, Modifier.fillMaxWidth().height(66.dp))
                    Spacer(Modifier.height(8.dp))
                    HistoryGraph(s, history, clock.longValue, Modifier.fillMaxWidth().weight(1f))
                }
                Column(Modifier.weight(0.36f).fillMaxHeight()) {
                    Controls(s)
                    Spacer(Modifier.height(8.dp))
                    MarksPanel(s, Modifier.fillMaxWidth().weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            Footer()
        }
        Toast(s, Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp))
        Confirm(s)
    }
}

/** Historique de la fréquence (une valeur toutes les 200 ms, 60 s). */
class History(val size: Int) {
    val hz = DoubleArray(size)
    val on = BooleanArray(size)
    var count = 0
    var head = 0
    fun add(f: Double, sound: Boolean) {
        hz[head] = f; on[head] = sound; head = (head + 1) % size; if (count < size) count++
    }
    fun get(i: Int): Pair<Double, Boolean> { // i = 0 le plus ancien
        val idx = (head - count + i + size) % size
        return hz[idx] to on[idx]
    }
}

@Composable
private fun Header(s: HunterState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "BASSHUNTER",
            style = TextStyle(
                brush = Brush.linearGradient(listOf(C.violet, C.cyan, C.magenta)),
                fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp,
            ),
        )
        Spacer(Modifier.width(14.dp))
        Text("chasseur de résonances", color = C.dim, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.weight(1f))
        OutputChip(s)
    }
}

@Composable
private fun OutputChip(s: HunterState) {
    val o = s.output
    val (color, text) = when {
        o == null -> C.dim to "Ouverture de la sortie audio…"
        o.error != null -> C.red to "Sortie audio refusée : ${o.error}"
        o.layout == Layout.STEREO -> C.red to "Stéréo mixée : pas de LFE (sortie surround désactivée ?)"
        o.direct == true -> C.green to "${o.layout.label} direct · ${o.routedTo ?: "HDMI"} · LFE = canal 4"
        else -> C.amber to "${o.layout.label} · ${o.routedTo ?: "sortie inconnue"} · mode direct non confirmé"
    }
    val hdmi = o?.hdmiMaxChannels?.let { if (it > 0) "HDMI annonce $it canaux" else "HDMI : canaux non précisés" }
    Column(horizontalAlignment = Alignment.End) {
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f))
                .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        if (hdmi != null) Text(hdmi, color = C.faint, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp, end = 6.dp))
    }
}

@Composable
private fun Hero(s: HunterState, nanos: Long) {
    // Ressort sur log(f + 1) : la valeur affichée glisse comme le son.
    val shown by animateFloatAsState(
        ln(s.hz + 1.0).toFloat(),
        spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium), label = "hz",
    )
    val hzShown = exp(shown.toDouble()) - 1.0
    val color by animateColorAsState(C.forHz(s.hz), tween(400), label = "couleur")
    val glow by animateFloatAsState(if (s.sound) 1f else 0.25f, tween(500), label = "lueur")
    val pulse = if (s.sound) 0.85f + 0.15f * sin(nanos / 1e9 * 2 * PI * min(s.hz, 3.0)).toFloat() else 1f
    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                Brush.radialGradient(
                    listOf(color.copy(alpha = 0.32f * glow * pulse), Color.Transparent),
                    center = center, radius = size.height * 1.3f,
                ),
                radius = size.height * 1.3f,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            StatusPill(s)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    FrequencyScale.format(hzShown),
                    style = tnum.copy(fontSize = 92.sp, fontWeight = FontWeight.Light, color = C.text, letterSpacing = (-2).sp),
                )
                Text(" Hz", color = color, fontSize = 34.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 16.dp))
            }
        }
    }
}

@Composable
private fun StatusPill(s: HunterState) {
    val (c, t) = when {
        s.sweeping -> C.magenta to "BALAYAGE EN COURS · ${Sweep.speedLabel(s.range, s.speedIndex)}"
        s.sound -> C.cyan to "SON ACTIF · ${s.target.label}"
        else -> C.faint to "SON COUPÉ · OK pour lancer"
    }
    val col by animateColorAsState(c, tween(300), label = "pastille")
    Text(t, color = col, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
}

@Composable
private fun Wave(s: HunterState, nanos: Long, modifier: Modifier) {
    val p = FrequencyScale.hzToFull(s.hz).toFloat()
    val amp by animateFloatAsState(
        if (s.sound) 0.35f + 0.65f * (s.levelDb - Level.MIN_DB).toFloat() / (Level.MAX_DB - Level.MIN_DB) else 0.05f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow), label = "amplitude",
    )
    val cycles by animateFloatAsState(1.2f + 9f * p, spring(stiffness = Spring.StiffnessLow), label = "cycles")
    val color = C.forHz(s.hz)
    Canvas(modifier) {
        val t = nanos / 1e9
        val speed = 1.0 + 5.0 * p
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val x = size.width * i / steps
            val env = sin(PI * i / steps).toFloat() // fondu sur les bords
            val y = size.height / 2 - (size.height / 2 * 0.9f * amp * env *
                sin(2 * PI * cycles * i / steps - t * speed * 2 * PI).toFloat())
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val brush = Brush.horizontalGradient(listOf(C.violet, color, C.magenta))
        drawPath(path, brush, alpha = 0.10f, style = Stroke(14f, cap = StrokeCap.Round))
        drawPath(path, brush, alpha = 0.25f, style = Stroke(6f, cap = StrokeCap.Round))
        drawPath(path, brush, style = Stroke(2.5f, cap = StrokeCap.Round))
    }
}

private val FULL_TICKS = listOf(0.0, 1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0, 200.0, 500.0, 1000.0, 2000.0, 5000.0, 10000.0, 20000.0)
private val FULL_LABELS = mapOf(1.0 to "1", 10.0 to "10", 20.0 to "20", 100.0 to "100", 1000.0 to "1 k", 10000.0 to "10 k", 20000.0 to "20 k")

@Composable
private fun FrequencyBar(s: HunterState, modifier: Modifier) {
    val selected = s.row == Row.FREQUENCY || s.row == Row.MARK
    val border by animateColorAsState(if (selected) C.cyan.copy(alpha = 0.7f) else C.line, tween(250), label = "bord")
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(C.panel).border(1.dp, border, RoundedCornerShape(14.dp))) {
        Crossfade(s.range, animationSpec = tween(350), label = "plage") { range ->
            val pos = if (range == Range.FINE) FrequencyScale.hzToFine(s.hz) else FrequencyScale.hzToFull(s.hz)
            val anim by animateFloatAsState(pos.toFloat(), spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "curseur")
            Canvas(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 8.dp)) {
                drawBar(range, anim, s)
            }
        }
        Text(
            if (s.range == Range.FINE) "BASSES FINES · 1 à 100 Hz au dixième" else "PLAGE COMPLÈTE · 0 à 20 kHz, échelle log",
            color = C.dim, fontSize = 10.sp, letterSpacing = 1.5.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 6.dp),
        )
    }
}

private fun DrawScope.drawBar(range: Range, pos: Float, s: HunterState) {
    val trackY = size.height * 0.52f
    val w = size.width
    fun x(hz: Double) = w * (if (range == Range.FINE) FrequencyScale.hzToFine(hz) else FrequencyScale.hzToFull(hz)).toFloat()
    // Zone des basses mise en valeur sur la barre complète.
    if (range == Range.FULL) {
        val x1 = x(1.0); val x2 = x(100.0)
        drawRoundRect(C.violet.copy(alpha = 0.16f), topLeft = Offset(x1, trackY - 14f), size = Size(x2 - x1, 28f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f))
    }
    drawLine(C.line, Offset(0f, trackY), Offset(w, trackY), strokeWidth = 8f, cap = StrokeCap.Round)
    drawLine(
        Brush.horizontalGradient(listOf(C.violet, C.cyan, C.magenta), startX = 0f, endX = w),
        Offset(0f, trackY), Offset(w * pos, trackY), strokeWidth = 8f, cap = StrokeCap.Round,
    )
    val paint = android.graphics.Paint().apply {
        isAntiAlias = true; textSize = 20f; color = android.graphics.Color.argb(200, 155, 149, 201)
        textAlign = android.graphics.Paint.Align.CENTER
    }
    if (range == Range.FULL) {
        for (t in FULL_TICKS) {
            val tx = x(t)
            val major = FULL_LABELS.containsKey(t)
            drawLine(C.faint, Offset(tx, trackY + 10f), Offset(tx, trackY + if (major) 22f else 15f), strokeWidth = 2f)
            FULL_LABELS[t]?.let { drawContext.canvas.nativeCanvas.drawText(it, tx, trackY + 44f, paint) }
        }
    } else {
        for (hz in 1..100) {
            val tx = x(hz.toDouble())
            val major = hz == 1 || hz % 10 == 0
            val mid = hz % 5 == 0
            drawLine(if (major) C.dim else C.faint.copy(alpha = 0.6f), Offset(tx, trackY + 10f),
                Offset(tx, trackY + if (major) 24f else if (mid) 18f else 14f), strokeWidth = if (major) 2f else 1.2f)
            if (major) drawContext.canvas.nativeCanvas.drawText("$hz", tx, trackY + 46f, paint)
        }
    }
    // Repères (fréquences qui vibrent).
    for (m in s.marks) {
        if (range == Range.FINE && (m.hz < 1.0 || m.hz > 100.0)) continue
        val mx = x(m.hz)
        val p = Path().apply { moveTo(mx, trackY - 10f); lineTo(mx - 7f, trackY - 22f); lineTo(mx + 7f, trackY - 22f); close() }
        drawPath(p, C.amber)
    }
    // Curseur lumineux.
    val cx = w * pos
    val col = C.forHz(s.hz)
    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.55f), Color.Transparent), center = Offset(cx, trackY), radius = 34f), 34f, Offset(cx, trackY))
    drawCircle(Color.White, 10f, Offset(cx, trackY))
    drawCircle(col, 6f, Offset(cx, trackY))
}

@Composable
private fun HistoryGraph(s: HunterState, h: History, nanos: Long, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(C.panel).border(1.dp, C.line, RoundedCornerShape(14.dp))) {
        Canvas(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
            @Suppress("UNUSED_VARIABLE") val tick = nanos // redessin à chaque image
            fun y(hz: Double): Float {
                val p = if (s.range == Range.FINE) FrequencyScale.hzToFine(hz) else FrequencyScale.hzToFull(hz)
                return size.height * (1f - p.toFloat())
            }
            // Lignes des repères, en pointillés.
            for (m in s.marks) {
                if (s.range == Range.FINE && (m.hz < 1.0 || m.hz > 100.0)) continue
                drawLine(C.amber.copy(alpha = 0.45f), Offset(0f, y(m.hz)), Offset(size.width, y(m.hz)), 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            if (h.count < 2) return@Canvas
            val line = Path(); val area = Path()
            val dx = size.width / (h.size - 1)
            val x0 = size.width - (h.count - 1) * dx
            for (i in 0 until h.count) {
                val (hz, _) = h.get(i)
                val px = x0 + i * dx; val py = y(hz)
                if (i == 0) { line.moveTo(px, py); area.moveTo(px, size.height); area.lineTo(px, py) } else { line.lineTo(px, py); area.lineTo(px, py) }
            }
            area.lineTo(size.width, size.height); area.close()
            val col = C.forHz(s.hz)
            drawPath(area, Brush.verticalGradient(listOf(col.copy(alpha = 0.28f), Color.Transparent)))
            drawPath(line, Brush.horizontalGradient(listOf(C.violet.copy(alpha = 0.4f), col)), style = Stroke(3f, cap = StrokeCap.Round))
        }
        Text("60 DERNIÈRES SECONDES", color = C.faint, fontSize = 10.sp, letterSpacing = 1.5.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 14.dp, top = 6.dp))
    }
}

@Composable
private fun Controls(s: HunterState) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for (r in Row.entries) {
            val (value, warn) = when (r) {
                Row.FREQUENCY -> "${FrequencyScale.format(s.hz)} Hz" to null
                Row.RANGE -> (if (s.range == Range.FINE) "Basses fines 1 à 100 Hz" else "Complète 0 à 20 kHz") to null
                Row.SWEEP -> "${if (s.sweeping) "En cours" else "Arrêté"} · ${Sweep.speedLabel(s.range, s.speedIndex)}" to null
                Row.LEVEL -> "${s.levelDb.toString().replace('-', '−')} dBFS" to (if (s.levelDb > Level.WARN_DB) C.red else null)
                Row.CHANNEL -> s.target.label to (if (!s.targetAvailable) C.red else null)
                Row.MARK -> "noter ${FrequencyScale.format(s.hz)} Hz" to null
                Row.MARKS -> (if (s.marks.isEmpty()) "aucun" else "${s.marks.size} noté${if (s.marks.size > 1) "s" else ""}") to null
            }
            ControlRow(r.label, value, s.row == r, warn, if (r == Row.LEVEL) (s.levelDb - Level.MIN_DB).toFloat() / (Level.MAX_DB - Level.MIN_DB) else null)
        }
    }
}

@Composable
private fun ControlRow(label: String, value: String, selected: Boolean, warn: Color?, meter: Float?) {
    val bg by animateColorAsState(if (selected) C.panelHi else C.panel, tween(200), label = "fond")
    val bd by animateColorAsState(if (selected) C.cyan else C.line, tween(200), label = "bord")
    val scale by animateFloatAsState(if (selected) 1f else 0.97f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium), label = "échelle")
    Row(
        Modifier.fillMaxWidth().height(36.dp)
            .graphicsScale(scale)
            .clip(RoundedCornerShape(10.dp)).background(bg).border(if (selected) 1.5.dp else 1.dp, bd, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (selected) C.text else C.dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(78.dp))
        if (meter != null) {
            Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.line)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(meter.coerceIn(0.02f, 1f))
                    .background(Brush.horizontalGradient(listOf(C.green, C.amber, C.red))))
            }
            Spacer(Modifier.width(10.dp))
        } else Spacer(Modifier.weight(1f))
        if (selected) Text("◀ ", color = C.cyan, fontSize = 11.sp)
        Text(value, color = warn ?: (if (selected) C.text else C.dim), fontSize = 13.sp, style = tnum, textAlign = TextAlign.End,
            modifier = Modifier.widthIn(max = 190.dp))
        if (selected) Text(" ▶", color = C.cyan, fontSize = 11.sp)
    }
}

private fun Modifier.graphicsScale(scale: Float) = this.graphicsLayer { scaleX = scale; scaleY = scale }

@Composable
private fun MarksPanel(s: HunterState, modifier: Modifier) {
    val active = s.row == Row.MARKS
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(C.panel).border(1.dp, if (active) C.amber.copy(alpha = 0.7f) else C.line, RoundedCornerShape(14.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text("FRÉQUENCES QUI VIBRENT", color = C.amber, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        if (s.marks.isEmpty()) {
            Text("Aucun repère. Pendant le balayage, ☰ (Menu) ou « Marquer » note la fréquence qui fait vibrer.", color = C.faint, fontSize = 12.sp)
            return@Column
        }
        val visible = 5
        val start = (s.markIndex - visible / 2).coerceIn(0, (s.marks.size - visible).coerceAtLeast(0))
        for (i in start until min(s.marks.size, start + visible)) {
            val m = s.marks[i]
            val sel = active && i == s.markIndex
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (sel) C.amber.copy(alpha = 0.16f) else Color.Transparent)
                .padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("▲", color = C.amber, fontSize = 9.sp)
                Spacer(Modifier.width(8.dp))
                Text("${FrequencyScale.format(m.hz)} Hz", color = if (sel) C.text else C.dim, fontSize = 14.sp, style = tnum, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text(m.target.short, color = C.faint, fontSize = 11.sp)
            }
        }
        if (active) Text("OK : y retourner · OK maintenu : supprimer", color = C.faint, fontSize = 10.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun Footer() {
    Column {
        Text(
            "▲▼ choisir  ·  ◀▶ régler (maintenir accélère)  ·  OK son ou action  ·  ⏯ balayage  ·  ☰ marquer  ·  Retour coupe le son",
            color = C.dim, fontSize = 12.sp,
        )
        Text(
            "Le LFE passe souvent par la gestion des basses du processeur audio (passe-bas, souvent 120 Hz, et +10 dB). Au-dessus, choisir « Toutes les enceintes ». Volume bas, monter petit à petit.",
            color = C.amber.copy(alpha = 0.85f), fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun Toast(s: HunterState, modifier: Modifier) {
    AnimatedVisibility(s.toast != null, modifier, enter = fadeIn() + scaleIn(initialScale = 0.9f), exit = fadeOut()) {
        Text(s.toast ?: "", color = C.text, fontSize = 15.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(C.panelHi).border(1.dp, C.violet, RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
private fun Confirm(s: HunterState) {
    AnimatedVisibility(s.confirm, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
            AnimatedVisibility(s.confirm, enter = scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.7f)), exit = scaleOut()) {
                Column(
                    Modifier.width(560.dp).clip(RoundedCornerShape(20.dp)).background(C.panel)
                        .border(1.5.dp, C.amber, RoundedCornerShape(20.dp)).padding(26.dp),
                ) {
                    Text("Avant de lancer le son", color = C.amber, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val lvl = "${s.levelDb.toString().replace('-', '−')} dBFS"
                    for (line in listOf(
                        "Niveau : $lvl sur ${s.target.label}, à ${FrequencyScale.format(s.hz)} Hz.",
                        "Le processeur audio ajoute souvent +10 dB au canal LFE : garder le volume bas, monter petit à petit.",
                        "Sous 20 Hz on entend peu, mais les caissons déplacent beaucoup d'air : surveiller leurs membranes.",
                        "Retour coupe le son à tout moment, avec un fondu.",
                    )) {
                        Row(Modifier.padding(vertical = 3.dp)) {
                            Text("•  ", color = C.amber, fontSize = 15.sp)
                            Text(line, color = C.text, fontSize = 15.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("OK : lancer   ·   Retour : annuler", color = C.cyan, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
