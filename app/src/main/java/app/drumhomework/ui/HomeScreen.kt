package app.drumhomework.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.drumhomework.model.ParsedFile
import app.drumhomework.model.Program
import app.drumhomework.model.Transfer

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    programs: List<Program>,
    onOpen: (Program) -> Unit,
    onPlay: (Program) -> Unit,
    onNew: () -> Unit,
    onQuick: () -> Unit,
    onDelete: (Set<String>) -> Unit,
    onImport: (ParsedFile) -> Unit,
    modifier: Modifier = Modifier,
) {
    // long press starts the selection; it is active while something is selected
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    fun toggle(id: String) { selected = if (id in selected) selected - id else selected + id }

    BackHandler(enabled = selecting) { selected = emptySet() }

    val context = LocalContext.current
    var mainMenu by remember { mutableStateOf(false) }
    var exportMenu by remember { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf("") } // waits for the "save as" dialog
    fun exported() = Transfer.export(programs.filter { it.id in selected })
    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    val saveFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri != null) {
            if (writeToml(context, uri, pending)) {
                selected = emptySet()
                toast("Saved")
            } else toast("Could not save the file")
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val source = readToml(context, uri)
            if (source == null) toast("Could not read the file") else onImport(Transfer.parse(source))
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete ${selected.size} selected?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { onDelete(selected); selected = emptySet(); confirm = false }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (selecting) {
                    TextButton(onClick = { selected = emptySet() }) { Text("✕", fontSize = 20.sp) }
                    Text("${selected.size}", style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(start = 8.dp))
                    TextButton(onClick = { selected = programs.map { it.id }.toSet() }) { Text("All") }
                    Box {
                        TextButton(onClick = { exportMenu = true }) { Text("Export") }
                        DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                            DropdownMenuItem(text = { Text("Share") }, onClick = {
                                exportMenu = false
                                shareToml(context, exported())
                            })
                            DropdownMenuItem(text = { Text("Save to file") }, onClick = {
                                exportMenu = false
                                pending = exported()
                                saveFile.launch(exportFileName())
                            })
                        }
                    }
                    Button(onClick = { confirm = true }) { Text("Delete") }
                } else {
                    Text("Drum Homework", style = MaterialTheme.typography.titleLarge, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onQuick) { Text("Metronome") }
                    Box {
                        TextButton(onClick = { mainMenu = true }) { Text("⋮", fontSize = 22.sp) }
                        DropdownMenu(expanded = mainMenu, onDismissRequest = { mainMenu = false }) {
                            DropdownMenuItem(text = { Text("Import") }, onClick = {
                                mainMenu = false
                                openFile.launch(arrayOf("*/*"))
                            })
                        }
                    }
                }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(programs, key = { it.id }) { p ->
                    val checked = p.id in selected
                    Card(
                        modifier = Modifier.fillMaxWidth().clip(CardDefaults.shape).combinedClickable(
                            onClick = { if (selecting) toggle(p.id) else onOpen(p) },
                            onLongClick = { toggle(p.id) },
                        ),
                        colors = if (checked) CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ) else CardDefaults.cardColors(),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.Medium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text(
                                    p.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: "",
                                    fontFamily = FontFamily.Monospace, fontSize = 13.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text("${p.bpm} BPM · ${p.rowCount} rows", fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(8.dp))
                            if (selecting) {
                                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                                    Checkbox(checked = checked, onCheckedChange = { toggle(p.id) })
                                }
                            } else {
                                FilledTonalButton(onClick = { onPlay(p) }, modifier = Modifier.size(56.dp),
                                    contentPadding = PaddingValues(0.dp)) { Text("▶", fontSize = 22.sp) }
                            }
                        }
                    }
                }
            }
        }
        if (!selecting) {
            ExtendedFloatingActionButton(
                onClick = onNew,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) { Text("+  New exercise") }
        }
    }
}
