package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InjuryTest {
    private val today: LocalDate = LocalDate.now()

    @Test
    fun everyTaggedIdIsInTheCatalog() {
        val ids = Catalog.all.map { it.id }.toSet()
        assertTrue((Injury.arms + Injury.legs + Injury.oneSided - ids).isEmpty())
        // a one-sided exercise must load something, or the tag would never apply
        assertTrue(Injury.oneSided.all { it in Injury.arms || it in Injury.legs })
    }

    @Test
    fun noInjuryChangesNothing() {
        assertNull(Injury.relief("squat", emptySet()))
        // a hurt arm does not touch a legs-only exercise, nor the trunk ones
        assertNull(Injury.relief("squat", setOf(Limb.LEFT_ARM)))
        assertNull(Injury.relief("side_bend", Limb.entries.toSet()))
        assertNull(Injury.relief("crunch", Limb.entries.toSet()))
    }

    @Test
    fun loadedLimbExcusesTheExercise() {
        assertEquals(Relief.Excused, Injury.relief("pushup", setOf(Limb.RIGHT_ARM)))
        assertEquals(Relief.Excused, Injury.relief("squat", setOf(Limb.LEFT_LEG)))
        // arms and legs: either one is enough
        assertEquals(Relief.Excused, Injury.relief("jumping_jack", setOf(Limb.LEFT_LEG)))
        assertEquals(Relief.Excused, Injury.relief("barbell_curl", setOf(Limb.LEFT_ARM)))
    }

    @Test
    fun oneSidedExerciseKeepsTheHealthySide() {
        assertEquals(Relief.OneSide(left = false), Injury.relief("curl", setOf(Limb.LEFT_ARM)))
        assertEquals(Relief.OneSide(left = true), Injury.relief("side_leg_raise", setOf(Limb.RIGHT_LEG)))
        // a hurt leg on the other side does not matter for an arms exercise
        assertEquals(Relief.OneSide(left = true), Injury.relief("curl", setOf(Limb.RIGHT_ARM, Limb.LEFT_LEG)))
        // both arms hurt: no side left
        assertEquals(Relief.Excused, Injury.relief("curl", setOf(Limb.LEFT_ARM, Limb.RIGHT_ARM)))
    }

    @Test
    fun injuredGoalsCountAsDoneAndDoNotBlockTheMission() {
        val p = Progress(FakePrefs())
        p.toggleInjury(Limb.LEFT_ARM)
        val covered = p.goals.filter { p.relief(it) != null }
        val real = p.goals - covered.toSet()
        assertTrue(covered.isNotEmpty() && real.isNotEmpty())
        assertEquals(covered.size, p.goalsDone())
        assertTrue(p.isDone("pushup"))
        assertFalse("pushup" in p.doneToday)

        real.toList().dropLast(1).forEach { assertNull(p.markDone(it, today)) }
        assertNotNull(p.markDone(real.last(), today))
        assertEquals(2, p.level)
    }

    @Test
    fun clearingTheInjuryBringsTheGoalsBack() {
        val prefs = FakePrefs()
        val p = Progress(prefs)
        p.toggleInjury(Limb.RIGHT_LEG)
        assertTrue(p.isDone("squat"))
        // the mark survives a restart
        assertEquals(setOf(Limb.RIGHT_LEG), Progress(prefs).injured)
        p.toggleInjury(Limb.RIGHT_LEG)
        assertFalse(p.isDone("squat"))
        assertEquals(0, p.goalsDone())
    }
}
