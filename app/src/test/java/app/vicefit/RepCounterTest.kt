package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Synthetic signals at 50 Hz: watch on the wrist, gravity on +y while the arm is still. */
class RepCounterTest {
    private val g = 9.81f
    private val hz = 50f

    /** Squat: the wrist drops [amp] m and comes back, [reps] times with period [period]. */
    private fun vertical(reps: Int, period: Float, amp: Float, noise: Float, seed: Long = 1): Int {
        val c = RepCounter(Detection.Vertical(0.3f))
        val rnd = Random(seed)
        val w = 2 * PI.toFloat() / period
        val total = 1.5f + reps * period + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 1.5f
            // position y = -amp/2 * (1 - cos(w t)) => acceleration = -amp/2 * w^2 * cos(w t)
            val a = if (tm in 0f..reps * period) -amp / 2 * w * w * cos(w * tm) else 0f
            val n = { (rnd.nextGaussian() * noise).toFloat() }
            c.sample(t, n(), g + a + n(), n(), 0f, g, 0f)
            i++
        }

        return c.reps
    }

    /** Curl: the forearm rotates [degrees] and back; gravity rotates in the yz plane. */
    private fun angle(reps: Int, period: Float, degrees: Float, noise: Float): Int {
        val c = RepCounter(Detection.Angle(55f, 25f))
        val rnd = Random(2)
        val w = 2 * PI.toFloat() / period
        val total = 1.5f + reps * period + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 1.5f
            val th = if (tm in 0f..reps * period) degrees / 2 * (1 - cos(w * tm)) else 0f
            val r = Math.toRadians(th.toDouble())
            val gy = (g * cos(r)).toFloat()
            val gz = (g * sin(r)).toFloat()
            val n = { (rnd.nextGaussian() * noise).toFloat() }
            c.sample(t, n(), gy + n(), gz + n(), 0f, gy, gz)
            i++
        }

        return c.reps
    }

    @Test fun squatNormal() = assertEquals(8, vertical(8, 2.5f, 0.4f, 0.15f))
    @Test fun squatSlow() = assertEquals(6, vertical(6, 3.5f, 0.45f, 0.15f))
    @Test fun squatFast() = assertEquals(10, vertical(10, 1.6f, 0.35f, 0.2f))
    @Test fun stillDoesNotCount() = assertEquals(0, vertical(0, 2.5f, 0f, 0.25f, seed = 9))
    @Test fun curlNormal() = assertEquals(8, angle(8, 2.2f, 120f, 0.15f))
    @Test fun partialCurlDoesNotCount() = assertEquals(0, angle(5, 2.2f, 40f, 0.15f))

    /**
     * Row with pauses: up [amp] m, hold at the top, down, hold at the bottom. Each segment is half a cosine (y = d/2 (1 - cos(pi t/T)) => a = d/2 (pi/T)^2 cos(pi t/T)).
     */
    private fun rowWithPause(reps: Int, amp: Float, pauseTop: Float, pauseBottom: Float, noise: Float): Int {
        val c = RepCounter(Detection.Vertical(0.35f), calibration = 2.6f)
        val rnd = Random(5)
        // (duration, displacement)
        val segments = mutableListOf(3f to 0f)
        repeat(reps) {
            segments += 0.8f to amp
            segments += pauseTop to 0f
            segments += 0.9f to -amp
            segments += pauseBottom to 0f
        }
        segments += 1.5f to 0f
        var t = 0f
        for ((dur, d) in segments) {
            var k = 0f
            while (k < dur) {
                val a = if (d == 0f) 0f else d / 2 * (PI.toFloat() / dur).let { it * it } * cos(PI.toFloat() * k / dur)
                val n = { (rnd.nextGaussian() * noise).toFloat() }
                c.sample(t, n(), g + a + n(), n(), 0f, g, 0f)
                t += 1 / hz
                k += 1 / hz
            }
        }

        return c.reps
    }

    /** Strides: short peak of [force] m/s2 every [period] s. */
    private fun impacts(n: Int, period: Float, force: Float, noise: Float): Int {
        val c = RepCounter(Detection.Impact(6f), calibration = 2.6f)
        val rnd = Random(7)
        val total = 3f + n * period + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 3f
            val phaseInPeriod = tm - floor(tm / period) * period
            val a = if (tm >= 0f && tm < n * period && phaseInPeriod < 0.08f) force * sin(PI.toFloat() * phaseInPeriod / 0.08f) else 0f
            val r = { (rnd.nextGaussian() * noise).toFloat() }
            c.sample(t, r(), g + a + r(), r(), 0f, g, 0f)
            i++
        }

        return c.reps
    }

    @Test fun rowPauseAtBottom() = assertEquals(8, rowWithPause(8, 0.3f, 0.2f, 1.5f, 0.15f))
    @Test fun rowPauseAtTop() = assertEquals(8, rowWithPause(8, 0.3f, 1.2f, 0.3f, 0.15f))
    @Test fun rowLongPause() = assertEquals(6, rowWithPause(6, 0.3f, 1.0f, 3f, 0.2f))

    /** Jump as measured on the watch: small dip, take-off +28, flight -10 for [flight] s, landing +25, pause. */
    private fun jumps(n: Int, flight: Float, noise: Float): Int {
        val c = RepCounter(Detection.Jump(0.22f), calibration = 2.6f)
        val rnd = Random(11)
        val segments = mutableListOf(3f to 0f)
        repeat(n) {
            segments += 0.15f to -9f   // small dip before the jump
            segments += 0.2f to 28f    // take-off
            segments += flight to -9.8f   // in the air
            segments += 0.2f to 25f    // landing
            segments += 0.4f to 0f
        }
        segments += 1.5f to 0f
        var t = 0f
        for ((dur, a) in segments) {
            var k = 0f
            while (k < dur) {
                val r = { (rnd.nextGaussian() * noise).toFloat() }
                c.sample(t, r(), g + a + r(), r(), 0f, g, 0f)
                t += 1 / hz
                k += 1 / hz
            }
        }

        return c.reps
    }

    @Test fun jumpsCounted() = assertEquals(12, jumps(12, 0.4f, 0.8f))
    @Test fun dipIsNotAJump() = assertEquals(0, jumps(0, 0.4f, 0.8f))
    @Test fun runningInPlace() = assertEquals(40, impacts(40, 0.33f, 12f, 0.5f))
    @Test fun stillImpactDoesNotCount() = assertEquals(0, impacts(0, 0.5f, 0f, 0.6f))
}
