package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Gold version (2026-12-18): real sets recorded on the watch with the approved app. The current counter has to repeat, set by set, the count the watch gave live. Changed RepCounter or the Catalog.detections parameters and this broke? That is a regression.
 */
class GoldTest {
    private val recordings = File(javaClass.getResource("/gold")!!.toURI())
        .listFiles()!!
        .filter { it.name.endsWith(".csv.gz") }
        .sortedBy { it.name }
        .map(::Recording)

    @Test
    fun countMatchesTheWatch() {
        val errors = recordings.filter { it.level == null }.mapNotNull { r ->
            val det = Catalog.detections[r.exercise] ?: return@mapNotNull "${r.file.name}: exercise without detection"
            val now = r.replay(det).size
            if (now == r.countedOnWatch) {
                return@mapNotNull null
            }

            "${r.file.name}: watch ${r.countedOnWatch}, now $now"
        }

        assertEquals("Sets off gold:\n" + errors.joinToString("\n"), 0, errors.size)
    }

    /** Steady aim and balance: same state sample by sample and the same seconds inside (±1 s, the screen adds 0.1 s at a time). */
    @Test
    fun focusMatchesTheWatch() {
        val focus = recordings.filter { it.level != null }
        assertTrue("No gold focus set", focus.isNotEmpty())
        val errors = focus.mapNotNull { r ->
            val f = Catalog.byId(r.exercise).focus ?: return@mapNotNull "${r.file.name}: not a focus exercise"
            val (seconds, same) = r.replayFocus(f, r.level!!)
            if (same >= 0.99f && kotlin.math.abs(seconds - r.countedOnWatch) <= 1f) {
                return@mapNotNull null
            }

            "${r.file.name}: watch ${r.countedOnWatch} s, now %.1f s, %.1f%% of samples equal".format(seconds, same * 100)
        }

        assertEquals("Focus sets off gold:\n" + errors.joinToString("\n"), 0, errors.size)
    }

    @Test
    fun everySensorExerciseHasGold() {
        val covered = recordings.map { it.exercise }.toSet()
        val withSensor = Catalog.all.filter { it.focus == Focus.Aim || it.focus == Focus.Balance }.map { it.id }
        val missing = Catalog.detections.keys + withSensor - covered

        assertTrue("Sensor exercises without a gold set: $missing", missing.isEmpty())
    }

    @Test
    fun detectionOnlyForCatalogExercises() {
        val ids = Catalog.all.map { it.id }.toSet()
        val orphans = Catalog.detections.keys - ids

        assertTrue("Detection for a missing id: $orphans", orphans.isEmpty())
    }

    @Test
    fun goldFilesUseCatalogIds() {
        val ids = Catalog.all.map { it.id }.toSet()
        val unknown = recordings.map { it.exercise }.toSet() - ids

        assertTrue("Gold files with an unknown exercise id: $unknown", unknown.isEmpty())
    }
}
