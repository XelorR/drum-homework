package app.drumhomework.audio

import kotlin.math.min

/** Where the strokes of one cell are placed inside its beat. */
object Timing {
    private const val MAX_STEP = 0.25   // of a beat, between strokes of one group
    private const val MAX_SPAN = 0.45   // of a beat, first to last stroke of a group

    /** Distance between neighbouring strokes of a cell, in frames. */
    fun step(n: Int, beatLen: Long, grouped: Boolean): Long = when {
        n <= 0 -> 0L
        !grouped -> beatLen / n
        n == 1 -> (beatLen * MAX_STEP).toLong()
        else -> (beatLen * min(MAX_STEP, MAX_SPAN / (n - 1))).toLong()
    }

    /** Stroke positions from the start of the cell. Grouped: centred, with silence on both sides. */
    fun offsets(n: Int, beatLen: Long, grouped: Boolean): LongArray {
        val step = step(n, beatLen, grouped)
        val first = if (grouped) (beatLen - step * (n - 1)) / 2 else 0L
        return LongArray(n.coerceAtLeast(0)) { first + it * step }
    }

    /** Where the beat itself (click, count-in) falls inside the cell. */
    fun beatOffset(beatLen: Long, grouped: Boolean): Long = if (grouped) beatLen / 2 else 0L
}
