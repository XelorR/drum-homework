package app.drumhomework.model

/**
 * Text notation, one line = one row of the notebook grid.
 * Tokens are separated by spaces (or '|'). Each token = one beat (cell).
 *   R, L, F          -> one stroke in the beat ("tuk")
 *   RR, RL, FF, LR   -> two strokes, evenly split ("tuk-tuk")
 *   LLL, RLR ...     -> three strokes ("tuk-tuk-tuk"), etc.
 *   . or - or _      -> rest (empty cell)
 */
object Notation {
    const val ALLOWED = "RLF"

    data class Parsed(val rows: List<List<String>>, val errors: List<String>)

    fun parse(text: String): Parsed {
        val rows = mutableListOf<List<String>>()
        val errors = mutableListOf<String>()
        text.lines().forEachIndexed { li, line ->
            val tokens = line.split(Regex("[\\s|]+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return@forEachIndexed
            rows += tokens.map { tok ->
                val u = tok.uppercase()
                if (u.all { it == '.' || it == '-' || it == '_' }) {
                    ""
                } else {
                    if (u.any { it !in ALLOWED }) {
                        errors += "Line ${li + 1}: \"$tok\" — use R, L, F, or . for a rest"
                    }
                    u.filter { it in ALLOWED }
                }
            }
        }
        return Parsed(rows, errors)
    }

    fun format(rows: List<List<String>>): String =
        rows.joinToString("\n") { r -> r.joinToString(" ") { it.ifEmpty { "." } } }
}

/** One beat in the flattened playback sequence. */
data class PlayCell(
    val strokes: String,
    val row: Int,
    val col: Int,
    val rowStart: Boolean,
    val rowLen: Int,
)

fun flatten(rows: List<List<String>>): List<PlayCell> {
    val src = if (rows.isEmpty()) listOf(listOf("", "", "", "")) else rows
    val out = mutableListOf<PlayCell>()
    src.forEachIndexed { r, row ->
        row.forEachIndexed { c, s -> out += PlayCell(s, r, c, c == 0, row.size) }
    }
    return out
}
