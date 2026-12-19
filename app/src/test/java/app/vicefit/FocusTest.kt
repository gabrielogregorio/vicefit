package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FocusTest {
    /** Feeds [s] seconds at 50 Hz with the arm tilted [degrees(t)] around the x axis and tremor [noise]. */
    private fun run(e: Stability, s: Float, noise: Float = 0.02f, degrees: (Float) -> Float): List<Boolean> {
        val rnd = Random(7)
        val states = mutableListOf<Boolean>()
        var t = 0f
        while (t < s) {
            val a = degrees(t) * PI.toFloat() / 180f
            val gy = 9.81f * cos(a)
            val gz = 9.81f * sin(a)
            val nx = (rnd.nextFloat() - 0.5f) * 2f * noise
            e.sample(t, nx, gy + nx, gz - nx, 0f, gy, gz)
            if (e.calibrated) {
                states += e.stable
            }
            t += 0.02f
        }

        return states
    }

    @Test
    fun stillAimStaysInside() {
        val e = Stability(FocusRules.aimTolerance(1), FocusRules.AIM_ACCEL)
        val states = run(e, 10f) { 0f }

        assertTrue(states.drop(20).all { it })
    }

    @Test
    fun droppingArmLeavesTarget() {
        val e = Stability(FocusRules.aimTolerance(1), FocusRules.AIM_ACCEL)
        // after 3 s the arm drops 2 degrees per second
        run(e, 10f) { t -> if (t < 3f) 0f else (t - 3f) * 2f }

        assertFalse(e.stable)
        assertTrue(e.deviation > 10f)
    }

    @Test
    fun strongShakeLeavesTarget() {
        val e = Stability(FocusRules.aimTolerance(1), FocusRules.AIM_ACCEL)
        val states = run(e, 6f, noise = 4f) { 0f }

        assertTrue(states.takeLast(50).none { it })
    }

    @Test
    fun balanceAcceptsSmallSway() {
        val e = Stability(FocusRules.balanceTolerance(1), FocusRules.BALANCE_ACCEL)
        val states = run(e, 12f, noise = 0.3f) { t -> 4f * sin(t * 2f) }

        assertTrue(states.drop(20).all { it })
    }

    @Test
    fun toleranceTightensWithLevel() {
        assertEquals(7f, FocusRules.aimTolerance(1), 0.001f)
        assertTrue(FocusRules.aimTolerance(20) < FocusRules.aimTolerance(10))
        assertEquals(2.5f, FocusRules.aimTolerance(99), 0.001f)
        assertEquals(5f, FocusRules.balanceTolerance(99), 0.001f)
        assertEquals(600L, FocusRules.reflexWindow(99))
    }

    @Test
    fun boxBreathing() {
        val seg = FocusRules.phaseSeconds(1)
        assertEquals(4, seg)
        assertEquals(0 to 0.5f, FocusRules.phase(2f, seg))
        assertEquals(2, FocusRules.phase(9f, seg).first)
        assertEquals(3, FocusRules.phase(15.9f, seg).first)
        assertEquals(0, FocusRules.phase(16.1f, seg).first)
        assertEquals(1, FocusRules.completedCycles(16.1f, seg))
        assertEquals(1f, FocusRules.breathRadius(1, 0.3f), 0.001f)
        assertEquals(5, FocusRules.phaseSeconds(10))
        assertEquals(6, FocusRules.phaseSeconds(20))
    }

    @Test
    fun decoysOnlyFromLevel8() {
        val rnd = Random(1)
        assertTrue((1..200).none { FocusRules.isDecoy(7, rnd) })
        val decoys = (1..2000).count { FocusRules.isDecoy(8, rnd) }
        assertTrue(decoys in 400..600)
    }

    @Test
    fun focusCategoryComplete() {
        val focus = Catalog.ofCategory(Category.FOCUS)
        assertEquals(setOf("aim", "balance", "reflex", "box_breathing", "breath_hold"), focus.map { it.id }.toSet())
        assertTrue(focus.all { it.focus != null && it.detection == null })
        assertEquals(Catalog.all.size, Catalog.all.map { it.id }.toSet().size)
    }
}
