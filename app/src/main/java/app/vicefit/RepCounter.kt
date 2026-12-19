package app.vicefit

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

/** How the sensor recognizes one repetition of the exercise. */
sealed interface Detection {
    /**
     * The wrist goes up and down (squat, row, press...). Each rep has a positive lobe of vertical acceleration at the lowest point (braking the descent + pushing up). [minimum] in m/s2 is the lowest accepted threshold.
     */
    data class Vertical(
        val minimum: Float,
        /** Fraction of the average peak a lobe needs to count. */
        val relative: Float = 0.45f,
        /** Shortest accepted interval between reps, in s. */
        val interval: Float = 0.95f,
    ) : Detection

    /** The forearm rotates (curl, lateral raise...). Gravity angle against the starting position. */
    data class Angle(val high: Float, val low: Float) : Detection

    /** Stride: every landing is an acceleration peak. [minimum] in m/s2. */
    data class Impact(val minimum: Float) : Detection

    /**
     * Jump: counts the flight, not the peak. Take-off and landing are two similar peaks (it used to count double); in the air the watch is in free fall and vertical acceleration is close to -g. A flight of at least [minFlight] s = one jump. Measured in real sets: flight of 0.38 to 0.47 s, the small dip before the jump at most 0.16 s.
     */
    data class Jump(val minFlight: Float) : Detection
}

/**
 * Repetition counter from the accelerometer + gravity vector (the latter already fused with the gyroscope by Android). No Android dependency: takes samples and returns the total.
 *
 * One rep at a time: each count needs the whole movement cycle, a still arm disarms the trigger (a pause in the middle does not become an extra rep) and, after the first reps, the lock between reps follows the person's pace.
 */
class RepCounter(
    private val mode: Detection,
    private val calibration: Float = 0.8f,
    private val minInterval: Float = when (mode) {
        is Detection.Impact -> 0.22f
        is Detection.Jump -> 0.3f
        else -> 0.7f
    },
) {
    var reps = 0
        private set

    /** Last signal value used (m/s2 for vertical/impact, degrees for angle). For drawing the chart. */
    var signal = 0f
        private set

    /** 0..1: how far along to the next trigger. For visual feedback. */
    var charge = 0f
        private set

    val calibrated get() = refReady

    private var t0 = -1f
    private var tPrev = -1f
    private var lastRep = -10f

    // pace: latest intervals between reps (vertical only, where the double rep lives)
    private val intervals = ArrayDeque<Float>()

    // vertical filters
    private var slow = 0f
    private var fast = 0f
    private var filterStart = true
    private var stillSince = -1f

    // resting reference (angle)
    private val ref = FloatArray(3)
    private var nRef = 0
    private var refReady = false
    private val gFilt = FloatArray(3)
    private var gStart = true

    // state machine
    private var armed = false
    private var inside = false
    private var peak = 0f
    private var avgPeak = 0f
    private var valley = 0f
    private var avgValley = 0f

    fun sample(t: Float, ax: Float, ay: Float, az: Float, gx: Float, gy: Float, gz: Float): Boolean {
        if (t0 < 0f) {
            t0 = t
            tPrev = t
        }
        val dt = (t - tPrev).coerceIn(0.001f, 0.1f)
        tPrev = t
        val elapsed = t - t0

        // smoothed gravity (4 Hz)
        val aG = alpha(dt, 4f)
        if (gStart) {
            gFilt[0] = gx; gFilt[1] = gy; gFilt[2] = gz
            gStart = false
        } else {
            gFilt[0] += aG * (gx - gFilt[0])
            gFilt[1] += aG * (gy - gFilt[1])
            gFilt[2] += aG * (gz - gFilt[2])
        }
        val gn = norm(gFilt[0], gFilt[1], gFilt[2]).coerceAtLeast(0.1f)
        val ux = gFilt[0] / gn
        val uy = gFilt[1] / gn
        val uz = gFilt[2] / gn

        if (elapsed < calibration) {
            ref[0] += ux; ref[1] += uy; ref[2] += uz
            nRef++

            return false
        }
        if (!refReady) {
            val n = norm(ref[0], ref[1], ref[2]).coerceAtLeast(1e-6f)
            ref[0] /= n; ref[1] /= n; ref[2] /= n
            refReady = true
        }

        return when (mode) {
            is Detection.Vertical -> stepVertical(t, dt, ax - gx, ay - gy, az - gz, ux, uy, uz, mode)
            is Detection.Angle -> stepAngle(t, ux, uy, uz, mode)
            is Detection.Impact -> stepImpact(t, dt, ax - gx, ay - gy, az - gz, mode)
            is Detection.Jump -> stepJump(t, dt, ax - gx, ay - gy, az - gz, ux, uy, uz, mode)
        }
    }

    private fun stepVertical(
        t: Float, dt: Float,
        lx: Float, ly: Float, lz: Float,
        ux: Float, uy: Float, uz: Float,
        m: Detection.Vertical,
    ): Boolean {
        // linear acceleration projected on the gravity axis: positive = up
        val v = lx * ux + ly * uy + lz * uz
        if (filterStart) {
            slow = v
            fast = v
            filterStart = false
        }
        fast += alpha(dt, 2.5f) * (v - fast) // low-pass: removes tremor
        val high = max(m.minimum, avgPeak * m.relative)

        // still arm: the baseline hugs the signal (no filter rebound) and the trigger disarms
        if (abs(fast - slow) < m.minimum * 0.35f) {
            if (stillSince < 0f) {
                stillSince = t
            }
        } else {
            stillSince = -1f
        }
        val still = stillSince >= 0f && t - stillSince > 0.4f
        if (still) {
            slow += alpha(dt, 3f) * (v - slow)
            if (!inside) {
                armed = false
                valley = 0f
            }
        } else {
            slow += alpha(dt, 0.15f) * (v - slow) // baseline: removes drift
        }
        val s = fast - slow
        signal = s
        charge = (s / high).coerceIn(0f, 1f)

        // needs a real descent phase (downward acceleration) before each positive lobe; the rebound right after a rep is small compared to its peak: does not arm
        val arm = max(max(high * 0.5f, avgValley * 0.45f), avgPeak * 0.35f)
        if (!inside && s < 0f) {
            valley = max(valley, -s)
            if (-s > arm) {
                armed = true
            }
        }
        if (armed && !inside && s > high) {
            inside = true
            peak = s
        }
        if (inside) {
            peak = max(peak, s)
            if (s < high * 0.5f) {
                inside = false
                armed = false
                val repValley = valley
                valley = 0f
                val counted = register(t, peak)
                if (counted) {
                    avgValley = if (avgValley == 0f) repValley else avgValley * 0.7f + repValley * 0.3f
                }

                return counted
            }
        }

        return false
    }

    private var angleMin = Float.MAX_VALUE

    /**
     * Relative angle: rising [Detection.Angle.high] degrees from the recent lowest point and coming back (high - low) from the peak = 1 rep. It does not require returning to the calibration position: in a real crunch the resting point slid from 4 to 50 degrees mid-set and blocked everything.
     */
    private fun stepAngle(t: Float, ux: Float, uy: Float, uz: Float, m: Detection.Angle): Boolean {
        val cos = (ux * ref[0] + uy * ref[1] + uz * ref[2]).coerceIn(-1f, 1f)
        val degrees = (acos(cos) * 180.0 / PI).toFloat()
        signal = degrees
        val back = m.high - m.low
        if (!inside) {
            angleMin = minOf(angleMin, degrees)
            charge = ((degrees - angleMin) / m.high).coerceIn(0f, 1f)
            if (degrees - angleMin > m.high) {
                inside = true
                peak = degrees
            }

            return false
        }
        peak = max(peak, degrees)
        charge = 1f - ((peak - degrees) / back).coerceIn(0f, 1f)
        if (peak - degrees > back) {
            inside = false
            angleMin = degrees

            return register(t, peak)
        }

        return false
    }

    private fun stepImpact(t: Float, dt: Float, lx: Float, ly: Float, lz: Float, m: Detection.Impact): Boolean {
        // magnitude of linear acceleration, smoothed at 8 Hz: each landing becomes a peak
        val mag = norm(lx, ly, lz)
        if (filterStart) {
            fast = mag
            filterStart = false
        }
        fast += alpha(dt, 8f) * (mag - fast)
        val s = fast
        signal = s
        val high = max(m.minimum, avgPeak * 0.5f)
        charge = (s / high).coerceIn(0f, 1f)
        if (!armed && s < high * 0.45f) {
            armed = true
        }
        if (armed && !inside && s > high) {
            inside = true
            peak = s
        }
        if (inside) {
            peak = max(peak, s)
            if (s < high * 0.6f) {
                inside = false
                armed = s < high * 0.45f

                return register(t, peak)
            }
        }

        return false
    }

    private var flightStart = -1f

    private fun stepJump(
        t: Float, dt: Float,
        lx: Float, ly: Float, lz: Float,
        ux: Float, uy: Float, uz: Float,
        m: Detection.Jump,
    ): Boolean {
        val v = lx * ux + ly * uy + lz * uz
        if (filterStart) {
            fast = v
            filterStart = false
        }
        fast += alpha(dt, 8f) * (v - fast)
        val s = fast
        signal = s
        // in the air: vertical acceleration below -0.6 g; leaves the air when it goes back above -0.35 g
        if (flightStart < 0f && s < -5.9f) {
            flightStart = t
        }
        charge = if (flightStart < 0f) 0f else ((t - flightStart) / m.minFlight).coerceIn(0f, 1f)
        if (flightStart >= 0f && s > -3.4f) {
            val flight = t - flightStart
            flightStart = -1f
            if (flight >= m.minFlight) {
                return register(t, flight)
            }
        }

        return false
    }

    /** Lock between reps: the exercise base (0.95 s by default) and, with a known pace, at least 40% of the median of the latest intervals (vertical only). */
    private fun lock(): Float {
        if (mode !is Detection.Vertical) {
            return minInterval
        }
        val base = max(minInterval, mode.interval)
        // no known pace yet: in the recorded real sets a legit rep never came in under 1 s, and the double rep (getting into position, deadlift rebound) always came between 0.7 and 0.9 s
        if (intervals.size < 3) {
            return base
        }
        val sorted = intervals.sorted()

        // never below the base: a false rep shortens the median and must not open the door to more false reps
        return max(base, sorted[sorted.size / 2] * 0.4f)
    }

    private fun register(t: Float, peakValue: Float): Boolean {
        val since = t - lastRep
        if (since < lock()) {
            return false
        }
        if (reps > 0) {
            intervals.addLast(since)
            if (intervals.size > 5) {
                intervals.removeFirst()
            }
        }
        lastRep = t
        reps++
        avgPeak = if (avgPeak == 0f) peakValue else avgPeak * 0.7f + peakValue * 0.3f

        return true
    }

    fun adjust(delta: Int) {
        reps = (reps + delta).coerceAtLeast(0)
    }

    private fun alpha(dt: Float, fc: Float): Float {
        val rc = 1f / (2f * PI.toFloat() * fc)

        return dt / (rc + dt)
    }

    private fun norm(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)
}
