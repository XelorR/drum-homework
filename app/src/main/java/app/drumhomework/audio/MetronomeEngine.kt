package app.drumhomework.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import app.drumhomework.model.PlayCell
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max
import kotlin.math.min

enum class PulseMode(val label: String) { OFF("off"), BEATS("beats"), EIGHTHS("beats + &") }

/**
 * Sample-accurate sequencer: audio is rendered in 10 ms chunks into a streaming AudioTrack,
 * all events are placed at exact frame positions (no timer jitter).
 * The UI reads the current position from the AudioTrack playback head.
 */
class MetronomeEngine {
    companion object {
        const val SR = 48000
        private const val CHUNK = 480
        private const val FADE = 96
        private const val COUNT_IN_BEATS = 2 // the fewest that still give the tempo
    }

    /** cell = -1 while counting in; countBeat = 1..n during count-in. */
    data class Marker(val frame: Long, val cell: Int, val countBeat: Int)

    private class Voice(val data: FloatArray, val start: Long, val gain: Float, val len: Int)

    private val stroke = Sounds.thock(SR)
    private val tickHi = Sounds.tick(SR, 2200.0, 0.03)
    private val tickLo = Sounds.tick(SR, 1500.0, 0.025)
    // the click under the strokes: higher and shorter than the stroke, so it is not heard as one more hit
    private val click = Sounds.tick(SR, 3200.0, 0.015)

    @Volatile var bpm: Int = 60
    @Volatile var pulse: PulseMode = PulseMode.BEATS
    @Volatile var grouped: Boolean = false
    @Volatile var loop: Boolean = true
    @Volatile var countIn: Boolean = true

    @Volatile private var running = false
    @Volatile private var track: AudioTrack? = null
    private var thread: Thread? = null
    private val seekReq = AtomicInteger(-1)
    private val markers = ArrayDeque<Marker>()
    private val lock = Any()

    val isRunning: Boolean get() = running

    fun start(cells: List<PlayCell>, startIndex: Int) {
        stop()
        if (cells.isEmpty()) return
        synchronized(lock) { markers.clear() }
        seekReq.set(-1)
        running = true
        thread = Thread({ run(cells, startIndex.coerceIn(0, cells.size - 1)) }, "metronome").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
    }

    /** Jump to a cell; applied at the next beat boundary. */
    fun seek(cellIndex: Int) = seekReq.set(cellIndex)

    fun position(): Marker? {
        val t = track ?: return null
        val head = t.playbackHeadPosition.toLong() and 0xffffffffL
        synchronized(lock) {
            while (markers.size > 1 && markers[1].frame <= head) markers.removeFirst()
            val m = markers.firstOrNull() ?: return null
            return if (m.frame <= head) m else null
        }
    }

    private fun mark(m: Marker) = synchronized(lock) { markers.addLast(m) }

    private fun run(cells: List<PlayCell>, start: Int) {
        val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(SR)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(max(minBuf, CHUNK * 4 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()
        track = t
        t.play()

        val buf = FloatArray(CHUNK)
        val voices = ArrayList<Voice>()
        var frame = 0L
        var nextBeat = (SR * 0.05).toLong()
        var idx = start
        var countLeft = if (countIn) COUNT_IN_BEATS else 0
        var countBeat = 0
        var ending = false
        var endFrame = Long.MAX_VALUE

        try {
            while (running) {
                val chunkEnd = frame + CHUNK
                while (!ending && nextBeat < chunkEnd) {
                    val beatLen = (SR * 60.0 / bpm.coerceIn(20, 300)).toLong()
                    val grp = grouped
                    val beatAt = nextBeat + Timing.beatOffset(beatLen, grp)
                    if (countLeft > 0) {
                        countBeat++
                        val first = countBeat == 1
                        voices += Voice(if (first) tickHi else tickLo, beatAt, if (first) 0.7f else 0.5f,
                            (if (first) tickHi else tickLo).size)
                        mark(Marker(beatAt, -1, countBeat))
                        countLeft--
                    } else {
                        val s = seekReq.getAndSet(-1)
                        if (s in cells.indices) idx = s
                        val c = cells[idx]
                        mark(Marker(nextBeat, idx, 0))
                        if (pulse != PulseMode.OFF) {
                            val hi = c.rowStart
                            voices += Voice(click, beatAt, if (hi) 0.25f else 0.16f, click.size)
                            if (pulse == PulseMode.EIGHTHS) {
                                voices += Voice(click, beatAt + beatLen / 2, 0.08f, click.size)
                            }
                        }
                        val n = c.strokes.length
                        if (n > 0) {
                            val step = Timing.step(n, beatLen, grp)
                            val maxLen = min(stroke.size, (step * 0.85).toInt())
                            // accent on the first stroke tells where the beat starts
                            Timing.offsets(n, beatLen, grp).forEachIndexed { k, off ->
                                voices += Voice(stroke, nextBeat + off, if (k == 0) 0.85f else 0.4f, maxLen)
                            }
                        }
                        idx++
                        if (idx >= cells.size) {
                            if (loop) idx = 0 else { ending = true; endFrame = nextBeat + beatLen }
                        }
                    }
                    nextBeat += beatLen
                }

                java.util.Arrays.fill(buf, 0f)
                val it = voices.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    val off = v.start - frame
                    if (off >= CHUNK) continue
                    var i = max(0L, off).toInt()
                    var si = (frame + i - v.start).toInt()
                    while (i < CHUNK && si < v.len) {
                        val rem = v.len - si
                        val g = if (rem < FADE) v.gain * rem / FADE else v.gain
                        buf[i] += v.data[si] * g
                        i++; si++
                    }
                    if (si >= v.len) it.remove()
                }
                for (i in 0 until CHUNK) buf[i] = buf[i].coerceIn(-1f, 1f)
                t.write(buf, 0, CHUNK, AudioTrack.WRITE_BLOCKING)
                frame += CHUNK

                if (ending && frame >= endFrame) {
                    while (running && (t.playbackHeadPosition.toLong() and 0xffffffffL) < endFrame) {
                        Thread.sleep(10)
                    }
                    break
                }
            }
        } finally {
            running = false
            try { t.pause(); t.flush() } catch (_: Exception) {}
            t.release()
            track = null
        }
    }
}
