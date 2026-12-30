package app.vicefit

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** Result of completing the daily mission. */
data class MissionResult(
    val leveledUp: Boolean,
    val levelBefore: Int,
    val levelAfter: Int,
    val streak: Int,
    val exercises: Int,
)

/**
 * Persisted state. Rules:
 * - You pick the exercise and do it. Each one done is marked for the day.
 * - Daily mission = all goals (star) done. Completed on a new day: +1 level.
 * - A goal that loads a limb marked as injured counts as done while the mark lasts.
 * - Completed yesterday: streak +1. Skipped a day: streak resets (WASTED tells you), level stays.
 */
class Progress(private val sp: SharedPreferences) {
    var level by mutableIntStateOf(sp.getInt("level", 1))
        private set
    var streak by mutableIntStateOf(sp.getInt("streak", 0))
        private set
    var bestStreak by mutableIntStateOf(sp.getInt("best_streak", 0))
        private set
    var totalExercises by mutableIntStateOf(sp.getInt("total_exercises", 0))
        private set
    var totalMissions by mutableIntStateOf(sp.getInt("total_missions", 0))
        private set

    // drops ids of exercises that left the catalog: otherwise the mission never closes
    var goals by mutableStateOf(
        (sp.getStringSet("goals", null)?.toSet() ?: Catalog.defaults).filter { id -> Catalog.all.any { it.id == id } }.toSet(),
    )
        private set
    var doneToday by mutableStateOf(loadDone())
        private set

    /** Limbs marked as injured: exercises that load them count as done until the mark is cleared (see [Injury]). */
    var injured by mutableStateOf(
        sp.getStringSet("injured", emptySet())!!.mapNotNull { n -> Limb.entries.firstOrNull { it.name == n } }.toSet(),
    )
        private set

    fun toggleInjury(limb: Limb) {
        injured = if (limb in injured) injured - limb else injured + limb
        sp.edit().putStringSet("injured", injured.map { it.name }.toSet()).apply()
    }

    fun relief(id: String): Relief? = Injury.relief(id, injured)

    /** Done today for real, or covered by an injury. */
    fun isDone(id: String) = id in doneToday || relief(id) != null

    /** Name chosen by the player; null shows the default in the current language. */
    var customName by mutableStateOf(sp.getString("name", null))
        private set

    /** Name at the top of Status (the "JASON & LUCIA" of the pause menu). Tap it to edit. */
    val name: String get() = customName ?: defaultName()

    /** Language choice: "auto" or a language code (see [I18n]). */
    var language by mutableStateOf(sp.getString("language", null) ?: I18n.AUTO)
        private set

    /** Changes the name (up to 18 letters); empty goes back to the default. */
    fun rename(newName: String) {
        customName = newName.trim().take(NAME_MAX).ifEmpty { null }
        sp.edit().putString("name", customName).apply()
    }

    fun chooseLanguage(choice: String) {
        language = choice
        sp.edit().putString("language", choice).apply()
    }

    private var lastDay: LocalDate? = sp.getString("last_day", null)?.let(LocalDate::parse)

    init {
        // focus training came later: it joins the goals once; whoever unchecks it later keeps it unchecked
        if (!sp.getBoolean("focus_in_goals", false)) {
            goals = goals + Catalog.ofCategory(Category.FOCUS).map { it.id }
            sp.edit().putStringSet("goals", goals).putBoolean("focus_in_goals", true).apply()
        }
    }

    private fun loadDone(): Set<String> {
        val day = sp.getString("done_day", null)
        if (day != LocalDate.now().toString()) {
            return emptySet()
        }

        return sp.getStringSet("done", emptySet())!!.toSet()
    }

    /** Call when coming back to the app: the day turns by itself. */
    fun refreshDay() {
        doneToday = loadDone()
    }

    fun missionDoneToday(today: LocalDate = LocalDate.now()) = lastDay == today

    /** Tracks shown in Fitness: only the ones with at least one goal. A track with every goal unchecked is hidden until one is checked again in Goals. */
    fun activeCategories(): List<Category> = Category.entries.filter { c -> Catalog.ofCategory(c).any { it.id in goals } }

    fun goalsDone() = goals.count { isDone(it) }

    /** Exercises of the track that are goals: the only ones a track lists and counts. */
    fun goalsOfCategory(c: Category): List<Exercise> = Catalog.ofCategory(c).filter { it.id in goals }

    fun doneInCategory(c: Category) = goalsOfCategory(c).count { isDone(it.id) }

    /** True if the streak was just lost (opens the WASTED screen). */
    fun checkStreak(today: LocalDate = LocalDate.now()): Boolean {
        val u = lastDay ?: return false
        if (streak > 0 && u.isBefore(today.minusDays(1))) {
            streak = 0
            save()

            return true
        }

        return false
    }

    fun toggleGoal(id: String) {
        val updated = if (id in goals) goals - id else goals + id
        if (updated.isEmpty()) {
            return
        }
        goals = updated
        save()
    }

    /** Marks the exercise as done today. Returns the MissionResult if this closed the daily mission. */
    fun markDone(id: String, today: LocalDate = LocalDate.now()): MissionResult? {
        refreshDay()
        doneToday = doneToday + id
        totalExercises += 1
        // goals covered by an injury do not block the mission, but closing it always takes one exercise really done
        val closed = !missionDoneToday(today) && goals.all { isDone(it) }
        if (!closed) {
            save()

            return null
        }
        val before = level
        streak = if (lastDay == today.minusDays(1)) streak + 1 else 1
        bestStreak = maxOf(bestStreak, streak)
        level += 1
        totalMissions += 1
        lastDay = today
        save()

        return MissionResult(true, before, level, streak, doneToday.size)
    }

    /** Best mark saved (breath hold in s, reflex in ms). 0 = never done. */
    fun record(key: String): Int = sp.getInt("record_$key", 0)

    /** Saves [value] if it beats the record. Returns true for a new record. */
    fun saveRecord(key: String, value: Int, lowerIsBetter: Boolean = false): Boolean {
        val current = record(key)
        val beat = current == 0 || (if (lowerIsBetter) value < current else value > current)
        if (beat && value > 0) {
            sp.edit().putInt("record_$key", value).apply()

            return true
        }

        return false
    }

    companion object {
        const val NAME_MAX = 18
        const val PREFS = "vicefit"

        fun defaultName() = tr("Seu nome", "Your name", "Tu nombre")
    }

    private fun save() {
        sp.edit()
            .putInt("level", level)
            .putInt("streak", streak)
            .putInt("best_streak", bestStreak)
            .putInt("total_missions", totalMissions)
            .putInt("total_exercises", totalExercises)
            .putStringSet("goals", goals)
            .putStringSet("done", doneToday)
            .putString("done_day", LocalDate.now().toString())
            .putString("last_day", lastDay?.toString())
            .apply()
    }
}
