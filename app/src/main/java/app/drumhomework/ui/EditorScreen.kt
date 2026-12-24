package app.drumhomework.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.drumhomework.model.Notation
import app.drumhomework.model.Program

@Composable
fun EditorScreen(
    initial: Program?,
    onSave: (Program, Boolean) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bpmText by remember { mutableStateOf((initial?.bpm ?: 60).toString()) }
    var text by remember { mutableStateOf(initial?.text ?: "R L R L") }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsed = Notation.parse(text)
    val bpm = bpmText.toIntOrNull()
    val bpmOk = bpm != null && bpm in 30..240
    val canSave = parsed.errors.isEmpty() && parsed.rows.isNotEmpty() && bpmOk

    fun build(): Program {
        val b = bpm ?: 60
        val now = System.currentTimeMillis()
        val n = name.trim().ifEmpty { Program.autoName(text, b, now) }
        return (initial ?: Program(name = n, bpm = b, text = text))
            .copy(name = n, bpm = b, text = text.trim(), updatedAt = now)
    }

    BackHandler { onCancel() }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("←", fontSize = 22.sp) }
            Text(if (initial == null) "New exercise" else "Edit exercise",
                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (initial != null) TextButton(onClick = { confirmDelete = true }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, Modifier.weight(1f), singleLine = true,
                label = { Text("Name (optional)") })
            OutlinedTextField(bpmText, { bpmText = it.filter(Char::isDigit).take(3) }, Modifier.width(96.dp),
                singleLine = true, label = { Text("BPM") }, isError = !bpmOk,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp),
            label = { Text("Pattern: one line = one row, space between beats") },
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 18.sp),
            isError = parsed.errors.isNotEmpty(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false),
        )
        Text("R / L / F (flam) = 1 stroke per beat · RR, RL, FF = 2 · LLL = 3 · . = rest",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        parsed.errors.take(3).forEach { Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }

        PatternGrid(parsed.rows, -1, Modifier.weight(1f).fillMaxWidth())

        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { onSave(build(), false) }, enabled = canSave,
                modifier = Modifier.weight(1f)) { Text("Save") }
            Button(onClick = { onSave(build(), true) }, enabled = canSave,
                modifier = Modifier.weight(1f)) { Text("Save & play ▶") }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete exercise?") },
            text = { Text(initial?.name ?: "") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
