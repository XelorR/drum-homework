package app.drumhomework.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.drumhomework.audio.MetronomeEngine
import app.drumhomework.audio.PulseMode
import app.drumhomework.model.Notation
import app.drumhomework.model.Program
import app.drumhomework.model.flatten
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerScreen(
    program: Program,
    isQuick: Boolean,
    engine: MetronomeEngine,
    autoPlay: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLeave: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(program.text) {
        Notation.parse(program.text).rows.ifEmpty { listOf(listOf("", "", "", "")) }
    }
    val cells = remember(rows) { flatten(rows) }

    var bpm by remember { mutableStateOf(program.bpm) }
    var playing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(0) }
    var marker by remember { mutableStateOf<MetronomeEngine.Marker?>(null) }
    var loop by remember { mutableStateOf(true) }
    var countIn by remember { mutableStateOf(!isQuick) }
    var pulse by remember { mutableStateOf(PulseMode.BEATS) }
    var grouped by remember { mutableStateOf(false) }

    SideEffect {
        engine.bpm = bpm; engine.loop = loop; engine.countIn = countIn; engine.pulse = pulse; engine.grouped = grouped
    }

    fun play() {
        engine.bpm = bpm; engine.loop = loop; engine.countIn = countIn; engine.pulse = pulse; engine.grouped = grouped
        marker = null
        engine.start(cells, selected)
        playing = true
    }
    fun stop() {
        engine.stop()
        marker?.cell?.takeIf { it >= 0 }?.let { selected = it }
        playing = false
    }

    LaunchedEffect(Unit) { if (autoPlay) play() }
    LaunchedEffect(playing) {
        while (playing) {
            engine.position()?.let { marker = it }
            if (!engine.isRunning) { playing = false; selected = 0 }
            delay(15)
        }
    }
    val view = LocalView.current
    DisposableEffect(playing) {
        view.keepScreenOn = playing
        onDispose { view.keepScreenOn = false }
    }
    DisposableEffect(Unit) {
        onDispose { engine.stop(); onLeave(bpm) }
    }
    BackHandler { onBack() }

    val current = if (playing) marker?.cell ?: -2 else selected
    val curRow = cells.getOrNull(current)?.row ?: -1
    val counting = playing && marker?.cell == -1

    fun goTo(i: Int) {
        val t = i.coerceIn(0, cells.size - 1)
        if (playing) engine.seek(t) else selected = t
    }
    fun rowStartIndex(r: Int): Int = cells.indexOfFirst { it.row == r }.coerceAtLeast(0)
    fun stepRow(d: Int) {
        val base = if (curRow >= 0) curRow else 0
        val n = rows.size
        goTo(rowStartIndex(((base + d) % n + n) % n))
    }

    val listState = rememberLazyListState()
    LaunchedEffect(curRow) { if (curRow >= 0) listState.animateScrollToItem(max(0, curRow - 1)) }

    Column(modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text(program.name, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!isQuick) TextButton(onClick = { stop(); onEdit() }) { Text("Edit") }
        }

        Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
            val status = when {
                counting -> "Count-in: ${marker?.countBeat}"
                playing && curRow >= 0 -> "Row ${curRow + 1} / ${rows.size} · beat ${(cells[current].col) + 1}"
                curRow >= 0 -> "Start from row ${curRow + 1}, beat ${cells[current].col + 1} · tap a cell to change"
                else -> ""
            }
            Text(status, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (counting) FontWeight.Bold else FontWeight.Normal)
        }

        PatternGrid(rows, current, Modifier.weight(1f).fillMaxWidth(), listState, onTap = { goTo(it) })

        Surface(tonalElevation = 2.dp, shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { goTo(0) }) { Text("⏮") }
                    OutlinedButton(onClick = { stepRow(-1) }) { Text("▲ row") }
                    Button(onClick = { if (playing) stop() else play() }, shape = CircleShape,
                        modifier = Modifier.size(72.dp), contentPadding = PaddingValues(0.dp)) {
                        Text(if (playing) "■" else "▶", fontSize = 28.sp)
                    }
                    OutlinedButton(onClick = { stepRow(1) }) { Text("▼ row") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { bpm = (bpm - 5).coerceIn(30, 240) },
                        contentPadding = PaddingValues(horizontal = 8.dp)) { Text("−5") }
                    OutlinedButton(onClick = { bpm = (bpm - 1).coerceIn(30, 240) },
                        contentPadding = PaddingValues(horizontal = 8.dp)) { Text("−1") }
                    Text("$bpm BPM", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                    OutlinedButton(onClick = { bpm = (bpm + 1).coerceIn(30, 240) },
                        contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+1") }
                    OutlinedButton(onClick = { bpm = (bpm + 5).coerceIn(30, 240) },
                        contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+5") }
                }
                Slider(value = bpm.toFloat(), onValueChange = { bpm = it.roundToInt() }, valueRange = 30f..240f)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = loop, onClick = { loop = !loop }, label = { Text("Loop") })
                    FilterChip(selected = countIn, onClick = { countIn = !countIn }, label = { Text("Count-in") })
                    FilterChip(selected = grouped, onClick = { grouped = !grouped }, label = { Text("Groups") })
                    FilterChip(
                        selected = pulse != PulseMode.OFF,
                        onClick = { pulse = PulseMode.entries[(pulse.ordinal + 1) % PulseMode.entries.size] },
                        label = { Text("Click: ${pulse.label}") },
                    )
                }
            }
        }
    }
}
