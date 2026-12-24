package app.drumhomework.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.drumhomework.audio.MetronomeEngine
import app.drumhomework.model.ParsedFile
import app.drumhomework.model.Program
import app.drumhomework.model.ProgramStore
import app.drumhomework.model.Transfer

sealed interface Screen {
    data object Home : Screen
    /** id == null -> quick metronome without a program */
    data class Player(val id: String?, val autoPlay: Boolean) : Screen
    data class Editor(val id: String?) : Screen
    data class Import(val file: ParsedFile) : Screen
}

@Composable
fun App(store: ProgramStore, engine: MetronomeEngine, modifier: Modifier = Modifier) {
    val programs = remember { mutableStateListOf<Program>().apply { addAll(store.load()) } }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var quickBpm by remember { mutableStateOf(60) }

    fun persist() = store.save(programs.toList())
    fun find(id: String?) = programs.firstOrNull { it.id == id }

    when (val s = screen) {
        Screen.Home -> HomeScreen(
            programs = programs.sortedByDescending { it.updatedAt },
            onOpen = { screen = Screen.Player(it.id, false) },
            onPlay = { screen = Screen.Player(it.id, true) },
            onNew = { screen = Screen.Editor(null) },
            onQuick = { screen = Screen.Player(null, true) },
            onDelete = { ids -> programs.removeAll { it.id in ids }; persist() },
            onImport = { screen = Screen.Import(it) },
            modifier = modifier,
        )

        is Screen.Import -> {
            val items = remember(s) { Transfer.plan(programs.toList(), s.file.entries) }
            ImportScreen(
                items = items,
                fileError = s.file.error,
                onImport = { chosen ->
                    val result = Transfer.apply(programs.toList(), chosen, System.currentTimeMillis())
                    programs.clear()
                    programs.addAll(result)
                    persist()
                    screen = Screen.Home
                },
                onCancel = { screen = Screen.Home },
                modifier = modifier,
            )
        }

        is Screen.Player -> {
            val p = find(s.id)
            val program = p ?: Program(id = "quick", name = "Quick metronome", bpm = quickBpm, text = "")
            PlayerScreen(
                program = program,
                isQuick = p == null,
                engine = engine,
                autoPlay = s.autoPlay,
                onBack = { screen = Screen.Home },
                onEdit = { screen = Screen.Editor(program.id) },
                onLeave = { bpm ->
                    if (p == null) quickBpm = bpm
                    else if (bpm != p.bpm) {
                        val i = programs.indexOfFirst { it.id == p.id }
                        if (i >= 0) { programs[i] = programs[i].copy(bpm = bpm); persist() }
                    }
                },
                modifier = modifier,
            )
        }

        is Screen.Editor -> {
            val existing = find(s.id)
            EditorScreen(
                initial = existing,
                onSave = { prog, play ->
                    val i = programs.indexOfFirst { it.id == prog.id }
                    if (i >= 0) programs[i] = prog else programs.add(prog)
                    persist()
                    screen = if (play) Screen.Player(prog.id, true)
                    else if (existing != null) Screen.Player(prog.id, false) else Screen.Home
                },
                onDelete = {
                    programs.removeAll { it.id == s.id }
                    persist()
                    screen = Screen.Home
                },
                onCancel = {
                    screen = if (existing != null) Screen.Player(existing.id, false) else Screen.Home
                },
                modifier = modifier,
            )
        }
    }
}
