package app.drumhomework.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.drumhomework.model.ImportItem
import app.drumhomework.model.Status

@Composable
fun ImportScreen(
    items: List<ImportItem>,
    fileError: String?,
    onImport: (List<ImportItem>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var chosen by remember(items) {
        mutableStateOf(items.indices.filter { items[it].selectedByDefault }.toSet())
    }
    fun toggle(i: Int) { chosen = if (i in chosen) chosen - i else chosen + i }

    BackHandler { onCancel() }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("←", fontSize = 22.sp) }
            Text("Import", style = MaterialTheme.typography.titleMedium)
        }
        if (fileError != null) {
            Text("The file was not imported.", style = MaterialTheme.typography.titleSmall)
            Text(fileError, color = MaterialTheme.colorScheme.error)
            return@Column
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(items) { i, item ->
                Card(Modifier.fillMaxWidth().clickable(enabled = item.selectable) { toggle(i) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            val e = item.entry
                            Text(e.name ?: "Exercise ${i + 1}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(e.text.lineSequence().first(), fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                describe(item), fontSize = 12.sp,
                                color = if (item.status == Status.INVALID) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary,
                            )
                        }
                        Checkbox(checked = i in chosen, enabled = item.selectable,
                            onCheckedChange = { toggle(i) })
                    }
                }
            }
        }
        Button(
            onClick = { onImport(items.filterIndexed { i, _ -> i in chosen }) },
            enabled = chosen.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) { Text("Import ${chosen.size}") }
    }
}

private fun describe(item: ImportItem): String {
    val old = item.existing
    val e = item.entry
    return when (item.status) {
        Status.NEW -> "New"
        Status.EXISTS -> "Already added"
        Status.REPEAT -> "Same pattern as above in this file. Check to add it too"
        Status.INVALID -> e.error.orEmpty()
        Status.DIFFERS -> "Same pattern as “${old?.name}”, ${old?.bpm} BPM. Check to update it" +
            (e.bpm?.let { " to $it BPM" } ?: "")
    }
}
