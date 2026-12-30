package app.vicefit

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressTest {
    private val today: LocalDate = LocalDate.now()

    @After
    fun reset() {
        I18n.current = Language.EN
    }

    private fun closeMission(p: Progress, day: LocalDate): MissionResult? {
        var last: MissionResult? = null
        p.goals.forEach { id -> last = p.markDone(id, day) ?: last }

        return last
    }

    @Test
    fun startsWithDefaultGoalsPlusFocus() {
        val p = Progress(FakePrefs())
        val focus = Catalog.ofCategory(Category.FOCUS).map { it.id }

        assertEquals(1, p.level)
        assertEquals(Catalog.defaults + focus, p.goals)
    }

    @Test
    fun tracksWithoutGoalsAreHidden() {
        val p = Progress(FakePrefs())
        // defaults: squat, push-up, row (Strength), plank (Core), jumping jack (Cardio) and the focus ones
        assertEquals(listOf(Category.STRENGTH, Category.CARDIO, Category.CORE, Category.FOCUS), p.activeCategories())
        p.toggleGoal("grip_hold")
        assertTrue(Category.GRIP in p.activeCategories())
        p.toggleGoal("grip_hold")
        p.toggleGoal("plank")
        assertFalse(Category.GRIP in p.activeCategories())
        assertFalse(Category.CORE in p.activeCategories())
    }

    @Test
    fun trackListsAndCountsOnlyItsGoals() {
        val p = Progress(FakePrefs())
        assertEquals(listOf("squat", "pushup", "row"), p.goalsOfCategory(Category.STRENGTH).map { it.id })
        p.toggleGoal("row")
        assertEquals(listOf("squat", "pushup"), p.goalsOfCategory(Category.STRENGTH).map { it.id })
        // done today but not a goal: it does not count in the track
        p.markDone("row")
        p.markDone("squat")
        assertEquals(1, p.doneInCategory(Category.STRENGTH))
    }

    @Test
    fun missionClosesOnlyWithEveryGoal() {
        val p = Progress(FakePrefs())
        val ids = p.goals.toList()
        ids.dropLast(1).forEach { assertNull(p.markDone(it, today)) }
        val result = p.markDone(ids.last(), today)

        assertNotNull(result)
        assertEquals(1, result!!.levelBefore)
        assertEquals(2, result.levelAfter)
        assertEquals(1, result.streak)
        assertTrue(p.missionDoneToday(today))
    }

    @Test
    fun oneLevelPerDayAtMost() {
        val p = Progress(FakePrefs())
        closeMission(p, today)
        // doing everything again the same day does not level up
        assertNull(closeMission(p, today))
        assertEquals(2, p.level)
    }

    @Test
    fun skippedDayResetsStreakButKeepsLevel() {
        val prefs = FakePrefs()
        val p = Progress(prefs)
        closeMission(p, today)
        assertEquals(1, p.streak)

        val later = Progress(prefs)
        assertTrue(later.checkStreak(today.plusDays(2)))
        assertEquals(0, later.streak)
        assertEquals(2, later.level)
        assertFalse(later.checkStreak(today.plusDays(2)))
    }

    @Test
    fun lastGoalCannotBeRemoved() {
        val p = Progress(FakePrefs())
        p.goals.toList().forEach { p.toggleGoal(it) }

        assertEquals(1, p.goals.size)
    }

    @Test
    fun recordsKeepTheBestMark() {
        val p = Progress(FakePrefs())
        assertTrue(p.saveRecord("breath_hold", 40))
        assertFalse(p.saveRecord("breath_hold", 30))
        assertTrue(p.saveRecord("breath_hold", 45))
        assertTrue(p.saveRecord("reflex", 300, lowerIsBetter = true))
        assertTrue(p.saveRecord("reflex", 250, lowerIsBetter = true))
        assertFalse(p.saveRecord("reflex", 280, lowerIsBetter = true))

        assertEquals(45, p.record("breath_hold"))
        assertEquals(250, p.record("reflex"))
    }

    @Test
    fun defaultNameFollowsLanguage() {
        val p = Progress(FakePrefs())
        I18n.current = Language.PT
        assertEquals("Seu nome", p.name)
        I18n.current = Language.ES
        assertEquals("Tu nombre", p.name)
        p.rename("  Lucia  ")
        assertEquals("Lucia", p.name)
        p.rename("   ")
        assertEquals("Tu nombre", p.name)
        p.rename("a".repeat(40))
        assertEquals(Progress.NAME_MAX, p.name.length)
    }

    @Test
    fun languageChoiceIsSaved() {
        val prefs = FakePrefs()
        val p = Progress(prefs)
        assertEquals(I18n.AUTO, p.language)
        p.chooseLanguage("es")

        assertEquals("es", Progress(prefs).language)
    }
}
