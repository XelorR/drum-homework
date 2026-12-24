package app.drumhomework.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val colR = Color(0xFF1E88E5)
private val colL = Color(0xFFE67E22)
private val colF = Color(0xFF8E44AD)

/** Grid of the exercise like in the notebook. current = flat cell index to highlight (-1 none). */
@Composable
fun PatternGrid(
    rows: List<List<String>>,
    current: Int,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    onTap: ((Int) -> Unit)? = null,
) {
    val offsets = IntArray(rows.size)
    var acc = 0
    rows.forEachIndexed { i, r -> offsets[i] = acc; acc += r.size }

    LazyColumn(modifier, state = state, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(rows) { r, row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${r + 1}", modifier = Modifier.width(28.dp), fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                val wide = row.size > 8
                Row(
                    if (wide) Modifier.horizontalScroll(rememberScrollState()) else Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    row.forEachIndexed { c, cell ->
                        val flat = offsets[r] + c
                        val base = if (wide) Modifier.width(64.dp) else Modifier.weight(1f)
                        Cell(cell, flat == current, (row.size > 4 && c % 4 == 0 && c > 0),
                            base.then(if (onTap != null) Modifier.clickable { onTap(flat) } else Modifier))
                    }
                }
            }
        }
    }
}

/** What to say aloud for a beat with n strokes. */
private fun syllables(n: Int): String? = when (n) {
    1 -> "та"
    2 -> "та-ка"
    3 -> "та-ки-та"
    4 -> "та-ка-ди-ми"
    else -> null
}

@Composable
private fun Cell(strokes: String, active: Boolean, barStart: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val border = if (active) MaterialTheme.colorScheme.primary
    else if (barStart) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
    Box(
        modifier.height(56.dp).background(bg, shape).border(if (active) 2.dp else 1.dp, border, shape)
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (strokes.isEmpty()) {
            Text("·", fontSize = 22.sp, color = MaterialTheme.colorScheme.outline)
        } else {
            val text = buildAnnotatedString {
                strokes.forEach { ch ->
                    val col = when (ch) { 'R' -> colR; 'L' -> colL; else -> colF }
                    withStyle(SpanStyle(color = col, fontWeight = FontWeight.Bold)) { append(ch) }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, fontSize = when (strokes.length) { 1 -> 22.sp; 2 -> 20.sp; 3 -> 16.sp; else -> 13.sp },
                    maxLines = 1)
                syllables(strokes.length)?.let {
                    Text(it, fontSize = 10.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
