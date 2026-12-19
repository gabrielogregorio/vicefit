package app.vicefit

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/** How each exercise of the Focus category runs: each one has its own screen. */
sealed interface Focus {
    /** Arm held out still: time only counts with the dot inside the crosshair. */
    data object Aim : Focus

    /** On one foot: time stops when the body leaves the axis. */
    data object Balance : Focus

    /** Target at a random time; measures the reaction in ms. A decoy (red) must not be tapped. */
    data object Reflex : Focus

    /** Guided box breathing: in, hold, out, hold. */
    data object Breathing : Focus

    /** Seated breath hold, after 3 guided breaths. */
    data object BreathHold : Focus
}

/** Focus training numbers per level. */
object FocusRules {
    /** Crosshair radius in degrees: 7 at level 1, tightens 0.15 per level down to 2.5. */
    fun aimTolerance(level: Int): Float = max(2.5f, 7f - 0.15f * (level - 1))

    /** How much the torso may tilt in balance: 12 degrees at level 1, down to 5. */
    fun balanceTolerance(level: Int): Float = max(5f, 12f - 0.25f * (level - 1))

    /** Maximum tremor (acceleration without gravity, 0.25 s average) in m/s2. */
    const val AIM_ACCEL = 1.5f
    const val BALANCE_ACCEL = 3f

    /** Seconds of each box breathing phase (matches the stage name). */
    fun phaseSeconds(level: Int): Int = when {
        level >= 20 -> 6
        level >= 10 -> 5
        else -> 4
    }

    /** Name of the 4 phases, in the current language. */
    fun phaseName(phase: Int): String = when (phase) {
        0 -> tr("Inspira", "Breathe in", "Inhala")
        2 -> tr("Solta", "Breathe out", "Exhala")
        else -> tr("Segura", "Hold", "Sostén")
    }

    /** Phase (0..3) and the fraction inside it, [t] seconds after the start. */
    fun phase(t: Float, sec: Int): Pair<Int, Float> {
        val inCycle = t % (4f * sec)
        val i = floor(inCycle / sec).toInt().coerceIn(0, 3)

        return i to (inCycle - i * sec) / sec
    }

    fun completedCycles(t: Float, sec: Int): Int = floor(t / (4f * sec)).toInt()

    /** Size of the breathing circle (0.35 empty .. 1 full). */
    fun breathRadius(phase: Int, f: Float): Float = when (phase) {
        0 -> 0.35f + 0.65f * f
        1 -> 1f
        2 -> 1f - 0.65f * f
        else -> 0.35f
    }

    /** Time to react to the target: 1500 ms at level 1, drops 25 per level down to 600. */
    fun reflexWindow(level: Int): Long = max(600, 1500 - (level - 1) * 25).toLong()

    /** Decoys show up from level 8, 1 in every 4 targets. */
    fun isDecoy(level: Int, rnd: Random): Boolean = level >= 8 && rnd.nextFloat() < 0.25f

    /** Random wait before the target, so it can't be guessed. */
    fun wait(rnd: Random): Long = 1200L + rnd.nextLong(2600L)

    /** Guided breaths before holding. */
    const val BREATH_HOLD_BREATHS = 3
    const val BREATH_HOLD_PHASE_S = 4
}

/**
 * Measures how much the arm/body moved away. Reference = average gravity over the first [calibration] s; after that, deviation = angle between current gravity and the reference. Stable = deviation within [toleranceDeg] and tremor (smoothed |acceleration - gravity|) below [toleranceAccel].
 */
class Stability(val toleranceDeg: Float, val toleranceAccel: Float, val calibration: Float = 1.2f) {
    private var t0 = -1f
    private var tPrev = 0f
    private val sum = FloatArray(3)
    private var ref: FloatArray? = null

    val calibrated get() = ref != null
    var deviation = 0f
        private set
    var tremor = 0f
        private set
    var stable = false
        private set

    /** Offset of the crosshair dot in degrees (watch x/y axes), with the tremor on top. */
    var dx = 0f
        private set
    var dy = 0f
        private set

    fun sample(t: Float, ax: Float, ay: Float, az: Float, gx: Float, gy: Float, gz: Float) {
        if (t0 < 0f) {
            t0 = t
            tPrev = t
        }
        val dt = (t - tPrev).coerceIn(0f, 0.1f)
        tPrev = t
        val gn = sqrt(gx * gx + gy * gy + gz * gz)
        if (gn < 1f) {
            return
        }
        val ux = gx / gn
        val uy = gy / gn
        val uz = gz / gn
        val r = ref
        if (r == null) {
            sum[0] += ux; sum[1] += uy; sum[2] += uz
            if (t - t0 >= calibration) {
                val n = sqrt(sum[0] * sum[0] + sum[1] * sum[1] + sum[2] * sum[2])
                ref = floatArrayOf(sum[0] / n, sum[1] / n, sum[2] / n)
            }

            return
        }
        val lx = ax - gx
        val ly = ay - gy
        val lz = az - gz
        val lin = sqrt(lx * lx + ly * ly + lz * lz)
        tremor += (lin - tremor) * (dt / (0.25f + dt))
        val cs = (ux * r[0] + uy * r[1] + uz * r[2]).coerceIn(-1f, 1f)
        deviation = (acos(cs) * 180.0 / PI).toFloat()
        dx = (ux - r[0]) * DEGREES + lx * 1.5f
        dy = (uy - r[1]) * DEGREES + ly * 1.5f
        stable = deviation <= toleranceDeg && tremor <= toleranceAccel
    }

    private companion object {
        const val DEGREES = (180.0 / PI).toFloat()
    }
}
