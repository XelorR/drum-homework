package app.drumhomework.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class Program(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val bpm: Int,
    val text: String,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val rowCount: Int get() = Notation.parse(text).rows.size

    companion object {
        fun autoName(text: String, bpm: Int, time: Long = System.currentTimeMillis()): String {
            val first = Notation.parse(text).rows.firstOrNull()
                ?.joinToString(" ") { it.ifEmpty { "·" } } ?: "empty"
            val short = if (first.length > 18) first.take(17) + "…" else first
            val date = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(time))
            return "$short · $bpm bpm · $date"
        }
    }
}

class ProgramStore(context: Context) {
    private val file = File(context.filesDir, "programs.json")

    private val prefs = context.getSharedPreferences("store", Context.MODE_PRIVATE)

    fun load(): List<Program> {
        if (!file.exists()) {
            val s = Samples.all()
            save(s)
            markSeeded()
            return s
        }
        val list = read() ?: return emptyList()
        // samples added by an app update: add them once, so a deleted one does not come back
        val seen = prefs.getInt("samples", 1)
        if (seen >= Samples.VERSION) return list
        val texts = list.map { it.text }.toSet()
        val result = list + Samples.addedAfter(seen).filter { it.text !in texts }
        save(result)
        markSeeded()
        return result
    }

    private fun markSeeded() = prefs.edit().putInt("samples", Samples.VERSION).apply()

    private fun read(): List<Program>? {
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                Program(
                    id = o.getString("id"),
                    name = o.optString("name"),
                    bpm = o.optInt("bpm", 60),
                    text = o.optString("text"),
                    updatedAt = o.optLong("updatedAt", 0L),
                )
            }
        } catch (e: Exception) {
            null
        }
    }

    fun save(list: List<Program>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id).put("name", it.name).put("bpm", it.bpm)
                    .put("text", it.text).put("updatedAt", it.updatedAt)
            )
        }
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(arr.toString(2))
        tmp.renameTo(file)
    }
}

/** Seeded on first launch from the notebook photos. */
object Samples {
    /** Raise when adding a sample, and list it in [addedAfter]. */
    const val VERSION = 2

    fun addedAfter(version: Int): List<Program> = if (version < 2) listOf(eightRows()) else emptyList()

    private fun eightRows() = Program(
        name = "Sample · Ta Ta Ta-Ka Ta-Ka (8 rows)", bpm = 75,
        text = "R R RR RR\nL L LL LL\nR L RL RL\nR L RL RL\nR R RR RR\nF F FF FF\nL L LL LL\nF F FF FF",
    )

    fun all(): List<Program> {
        val t = System.currentTimeMillis()
        return listOf(
            Program(name = "Sample · R/L with rests", bpm = 60, updatedAt = t - 4,
                text = "R . . .\n. L . .\nR . L .\nR L R L"),
            Program(name = "Sample · Ta / Ta-Ka, R then L lead", bpm = 60, updatedAt = t - 3,
                text = "R R RL RL\nR R RL RL\nRL R RL R\nL L LR LR\nL L LR LR\nLR L LR L"),
            Program(name = "Sample · Fun count RR/FF/LL", bpm = 55, updatedAt = t - 2,
                text = "RR RR RR RR\nFF FF FF FF\nLL LL LL LL\nFF FF FF FF"),
            Program(name = "Sample · Ta Ta Ta-Ka Ta-Ka (2 bars)", bpm = 75, updatedAt = t - 1,
                text = "R R RR RR R R RR RR\nL L LL LL F F FF FF\nR L RL RL L L LL LL\nR L RL RL F F FF FF"),
            eightRows(),
        )
    }
}
