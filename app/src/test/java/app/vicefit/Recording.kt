package app.vicefit

import java.io.File
import java.util.zip.GZIPInputStream

/** Set recorded on the watch: CSV t,ax,ay,az,gx,gy,gz,signal,reps (optionally .gz). */
class Recording(val file: File) {
    private val name = file.name.removeSuffix(".gz").removeSuffix(".csv")

    /** Exercise id: 3rd field of the name (date-time-id-sN-rN). */
    val exercise: String = name.split("-")[2]

    /** Level at recording time (-nN), only on focus sets: the tolerance depends on it. */
    val level: Int? = Regex("-n(\\d+)-r").find(name)?.groupValues?.get(1)?.toInt()

    /** How many reps (or stable seconds, on focus) the watch counted live (suffix -rN). */
    val countedOnWatch: Int = name.substringAfterLast("-r").toInt()

    fun rows(): List<List<Float>> {
        val text = if (file.name.endsWith(".gz")) {
            GZIPInputStream(file.inputStream()).bufferedReader().readText()
        } else {
            file.readText()
        }

        return text.lines().drop(1).filter { it.isNotBlank() }.map(::row)
    }

    /** Runs the set through the current counter; returns the instants (s since the start) of each rep. */
    fun replay(det: Detection): List<Float> {
        val c = RepCounter(det, calibration = 2.6f)
        val times = mutableListOf<Float>()
        var t0 = -1f
        rows().forEach { v ->
            if (t0 < 0f) {
                t0 = v[0]
            }
            if (c.sample(v[0], v[1], v[2], v[3], v[4], v[5], v[6])) {
                times += v[0] - t0
            }
        }

        return times
    }

    /**
     * Runs an aim/balance set through the current Stability. Returns the stable seconds after GO (the sensor starts 1.5 s before it) and the fraction of samples that match the recorded state.
     */
    fun replayFocus(focus: Focus, level: Int): Pair<Float, Float> {
        val aim = focus == Focus.Aim
        val s = Stability(
            if (aim) FocusRules.aimTolerance(level) else FocusRules.balanceTolerance(level),
            if (aim) FocusRules.AIM_ACCEL else FocusRules.BALANCE_ACCEL,
        )
        var stable = 0f
        var same = 0
        var tPrev = -1f
        val rs = rows()
        rs.forEach { v ->
            s.sample(v[0], v[1], v[2], v[3], v[4], v[5], v[6])
            if (s.stable == (v[8] == 1f)) {
                same += 1
            }
            if (tPrev >= 0f && s.stable && v[0] >= 1.5f) {
                stable += v[0] - tPrev
            }
            tPrev = v[0]
        }

        return stable to same / rs.size.toFloat()
    }

    companion object {
        /** Old recordings were saved with a decimal comma (pt-BR locale): 8 numbers in pairs + reps. */
        fun row(l: String): List<Float> {
            val p = l.split(",")
            if (p.size == 9) {
                return p.map { it.toFloat() }
            }

            return (0 until 8).map { i -> "${p[2 * i]}.${p[2 * i + 1]}".toFloat() } + p[16].toFloat()
        }
    }
}
