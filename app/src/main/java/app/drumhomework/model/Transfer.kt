package app.drumhomework.model

import org.tomlj.Toml
import org.tomlj.TomlArray
import org.tomlj.TomlTable

/** One [[program]] block of an imported file. A null name or bpm means it was not written. */
data class Entry(val name: String?, val bpm: Int?, val text: String, val error: String? = null)

data class ParsedFile(val entries: List<Entry>, val error: String? = null)

enum class Status { NEW, DIFFERS, REPEAT, EXISTS, INVALID }

/** What importing [entry] would do; [existing] is the program with the same pattern. */
data class ImportItem(val entry: Entry, val status: Status, val existing: Program? = null) {
    val selectable: Boolean get() = status != Status.EXISTS && status != Status.INVALID
    val selectedByDefault: Boolean get() = status == Status.NEW
}

/** Import and export as TOML. */
object Transfer {
    private const val VERSION = 1L
    private const val DEFAULT_BPM = 60
    private val KEYS = setOf("name", "bpm", "pattern")

    fun export(programs: List<Program>): String = buildString {
        append("# Drum Homework exercises.\n")
        append("# pattern: one line = one row, one word = one beat. R, L, F = strokes, . = rest.\n")
        append("# name and bpm are optional.\n")
        append("version = ").append(VERSION).append('\n')
        programs.forEach { p ->
            append("\n[[program]]\n")
            append("name = \"").append(escape(p.name)).append("\"\n")
            append("bpm = ").append(p.bpm).append('\n')
            append("pattern = \"\"\"\n")
            p.text.trim().lines().forEach { append(escape(it.trimEnd())).append('\n') }
            append("\"\"\"\n")
        }
    }

    private fun escape(s: String): String = buildString {
        s.forEach { c ->
            when {
                c == '\\' || c == '"' -> append('\\').append(c)
                c < ' ' || c.code == 127 -> append("\\u%04X".format(c.code))
                else -> append(c)
            }
        }
    }

    fun parse(source: String): ParsedFile {
        val toml = Toml.parse(source.removePrefix("\uFEFF"))
        if (toml.hasErrors()) {
            val message = toml.errors().take(3).joinToString("\n") { "Line ${it.position().line()}: ${it.message}" }
            return fail(message)
        }
        val version = toml.get("version")
        if (version != null && version != VERSION) return fail("Unsupported version: $version")
        val unknown = toml.keySet() - setOf("version", "program")
        if (unknown.isNotEmpty()) return fail("Unknown key: ${unknown.first()}. Each exercise starts with [[program]]")
        val array = toml.get("program") as? TomlArray ?: return fail("No [[program]] blocks in the file")
        return ParsedFile((0 until array.size()).map { entry(array.get(it)) })
    }

    private fun fail(message: String) = ParsedFile(emptyList(), message)

    private fun entry(value: Any): Entry {
        val t = value as? TomlTable ?: return Entry(null, null, "", "Not a [[program]] block")
        val name = t.get("name")
        val bpm = t.get("bpm")
        val pattern = t.get("pattern")
        val text = (pattern as? String)?.trim()?.lines()?.joinToString("\n") { it.trim() } ?: ""
        val parsed = Notation.parse(text)
        val unknown = t.keySet() - KEYS
        val error = when {
            unknown.isNotEmpty() -> "Unknown key: ${unknown.first()}"
            name != null && name !is String -> "name must be a string in quotes"
            bpm != null && (bpm !is Long || bpm !in 30L..240L) -> "bpm must be a number from 30 to 240"
            pattern !is String -> "No pattern"
            parsed.errors.isNotEmpty() -> "Pattern: " + parsed.errors.first()
            parsed.rows.isEmpty() -> "Pattern is empty"
            else -> null
        }
        return Entry((name as? String)?.trim()?.ifEmpty { null }, (bpm as? Long)?.toInt(), text, error)
    }

    /** Only the strokes count: spacing, blank lines and letter case do not. */
    private fun key(text: String) = Notation.format(Notation.parse(text).rows)

    fun plan(programs: List<Program>, entries: List<Entry>): List<ImportItem> {
        val existing = programs.groupBy { key(it.text) }
        val seen = mutableSetOf<String>()
        return entries.map { e ->
            if (e.error != null) return@map ImportItem(e, Status.INVALID)
            val key = key(e.text)
            val first = seen.add(key)
            fun same(p: Program) = (e.name == null || e.name == p.name) && (e.bpm == null || e.bpm == p.bpm)
            val matches = existing[key].orEmpty()
            val exact = matches.firstOrNull(::same)
            when {
                exact != null -> ImportItem(e, Status.EXISTS, exact)
                !first -> ImportItem(e, Status.REPEAT)
                matches.isNotEmpty() -> ImportItem(e, Status.DIFFERS, matches.first())
                else -> ImportItem(e, Status.NEW)
            }
        }
    }

    /** Returns [programs] with the chosen items added or, for DIFFERS, updated. */
    fun apply(programs: List<Program>, chosen: List<ImportItem>, now: Long): List<Program> {
        val result = programs.toMutableList()
        chosen.forEachIndexed { index, item ->
            if (!item.selectable) return@forEachIndexed
            val e = item.entry
            val time = now - index // the home list is newest first: keeps the order of the file
            val old = item.existing
            val at = if (old == null) -1 else result.indexOfFirst { it.id == old.id }
            val others = result.filterIndexed { i, _ -> i != at }.map { it.name }.toSet()
            fun free(name: String): String =
                if (name !in others) name else generateSequence(2) { it + 1 }.map { "$name ($it)" }.first { it !in others }
            if (item.status == Status.DIFFERS && at >= 0) {
                val p = result[at]
                result[at] = p.copy(name = e.name?.let(::free) ?: p.name, bpm = e.bpm ?: p.bpm, updatedAt = time)
            } else {
                val bpm = e.bpm ?: DEFAULT_BPM
                result += Program(name = free(e.name ?: Program.autoName(e.text, bpm, now)), bpm = bpm,
                    text = e.text, updatedAt = time)
            }
        }
        return result
    }
}
