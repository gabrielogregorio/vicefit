package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTest {
    @Test
    fun idsAreUniqueAndEveryCategoryHasExercises() {
        assertEquals(Catalog.all.size, Catalog.all.map { it.id }.toSet().size)
        Category.entries.forEach { c -> assertTrue("Empty category: $c", Catalog.ofCategory(c).isNotEmpty()) }
    }

    @Test
    fun targetsGrowAndStayUnderTheCap() {
        Catalog.all.forEach { ex ->
            var previousStage = ex.stage(1)
            var previous = 0
            for (level in 1..60) {
                val stage = ex.stage(level)
                val target = ex.target(level)
                assertTrue("${ex.id} level $level over the cap", target <= stage.cap)
                // inside a stage the target never drops; a new stage may restart lower with a harder variation
                if (stage == previousStage) {
                    assertTrue("${ex.id} level $level dropped", target >= previous)
                }
                previous = target
                previousStage = stage
            }
        }
    }

    /** Light burn, Mixed and Flexibility: low effort, no jumping or running, counted by hand or by time. */
    @Test
    fun lightTracksHaveNoSensorAndNoEquipment() {
        val light = listOf(Category.LIGHT, Category.MIXED, Category.FLEXIBILITY).flatMap { Catalog.ofCategory(it) }
        assertEquals(11, light.size)
        assertTrue(light.all { it.category.light })
        assertTrue(light.all { it.detection == null && it.focus == null && !it.dumbbell && !it.barbell })
        assertTrue(Catalog.ofCategory(Category.FLEXIBILITY).all { it.kind == Kind.TIME })
        // they are opt-in: none of them is a default goal
        assertTrue(light.none { it.id in Catalog.defaults })
    }

    @Test
    fun sideBendIsBodyweightCountedByHand() {
        val ex = Catalog.byId("side_bend")
        assertEquals(Category.CORE, ex.category)
        assertTrue(ex.perSide && !ex.dumbbell && !ex.barbell && ex.detection == null)
    }

    /** Hold of the adjustable gripper: 20 kg for 10 s at level 5, then longer, then heavier. */
    @Test
    fun gripHoldGrowsInTimeThenInLoad() {
        val ex = Catalog.byId("grip_hold")
        I18n.current = Language.EN
        assertEquals("Gripper 20 kg: hold", ex.name(5))
        assertEquals(10, ex.target(5))
        assertEquals(20, ex.target(15))
        assertEquals("Gripper 25 kg: hold", ex.name(16))
        assertEquals(10, ex.target(16))
        assertEquals("Gripper 50 kg: hold", ex.name(80))
        assertTrue(Catalog.ofCategory(Category.GRIP).all { it.id in Catalog.alternatingHands && it.detection == null })
    }

    @Test
    fun gripAlternatesHandsAndRespectsAnInjury() {
        assertEquals(listOf(false, true), listOf(0, 1).map { Catalog.leftHandOnSet(it, null) })
        val relief = Injury.relief("grip_hold", setOf(Limb.RIGHT_ARM))
        assertEquals(listOf(true, true), listOf(0, 1).map { Catalog.leftHandOnSet(it, relief) })
        assertEquals("6 per finger", Catalog.byId("finger_grip_single").targetText(5))
    }

    /** The level never adds a third set. */
    @Test
    fun noExerciseHasMoreThanTwoSets() {
        assertEquals(2, Progression.SETS)
        assertTrue(Catalog.all.all { it.sets in 1..Progression.SETS })
        // only the sun timer is a single block
        assertEquals(listOf("sunbath"), Catalog.all.filter { it.sets == 1 }.map { it.id })
        I18n.current = Language.EN
        assertEquals("10 min", Catalog.byId("sunbath").targetText(40))
        assertEquals("9:05", clock(545))
        assertEquals("45 s", clock(45))
    }
}
