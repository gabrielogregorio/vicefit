package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    /** What version 1.0 left on the watch: Portuguese keys and exercise ids. */
    private fun oldProgress() = FakePrefs().apply {
        edit()
            .putInt("nivel", 7).putInt("sequencia", 3).putInt("melhor", 5).putInt("totalEx", 120).putInt("total", 6)
            .putStringSet("objetivos", mutableSetOf("agachamento", "remada", "mira", "corda"))
            .putStringSet("feitos", mutableSetOf("remada"))
            .putString("feitosDia", "2026-12-18").putString("ultimo", "2026-12-18").putString("nome", "Lucia")
            .putBoolean("foco_nas_metas", true).putInt("rec_reflexo", 310).putInt("rec_folego", 42)
            .apply()
    }

    @Test
    fun legacyProgressKeepsEverything() {
        val sp = oldProgress()
        assertTrue(Legacy.progress(sp))
        // a second run changes nothing
        assertFalse(Legacy.progress(sp))

        val p = Progress(sp)
        assertEquals(7, p.level)
        assertEquals(3, p.streak)
        assertEquals(5, p.bestStreak)
        assertEquals(120, p.totalExercises)
        assertEquals(6, p.totalMissions)
        // ids translated; the one that left the catalog is dropped
        assertEquals(setOf("squat", "row", "aim"), p.goals)
        assertEquals("Lucia", p.name)
        assertEquals(310, p.record("reflex"))
        assertEquals(42, p.record("breath_hold"))
        // the old values stay where they were
        assertEquals(7, sp.getInt("nivel", 0))
    }

    @Test
    fun legacyProfileAndHistory() {
        val old = FakePrefs().apply { edit().putFloat("peso", 70.4f).putInt("altura", 178).putInt("idade", 30).putString("sexo", "FEMININO").apply() }
        val new = FakePrefs()
        assertTrue(Legacy.profile(old, new))
        assertFalse(Legacy.profile(old, new))
        assertEquals(70.4f, new.getFloat("weight", 0f))
        assertEquals(178, new.getInt("height", 0))
        assertEquals("FEMALE", new.getString("sex", null))

        val history = Legacy.history("1000;peso;71.0\n2000;sexo;MASCULINO\n3000;nome;Lucia\n")
        assertEquals("1000;weight;71.0\n2000;sex;MALE\n3000;name;Lucia\n", history)
    }

    @Test
    fun backupRoundTrip() {
        val progress = oldProgress().also { Legacy.progress(it) }
        val profile = FakePrefs().apply { edit().putFloat("weight", 70.4f).putInt("height", 178).putString("sex", "MALE").apply() }
        val text = Backup.export(progress, profile, "1000;weight;71.0\n3000;weight;70.4\n")

        val progress2 = FakePrefs()
        val profile2 = FakePrefs()
        val history = Backup.restore(text + "garbage line\n", progress2, profile2)

        assertEquals(progress.all, progress2.all)
        assertEquals(profile.all, profile2.all)
        assertEquals("1000;weight;71.0\n3000;weight;70.4\n", history)
        assertEquals(7, Progress(progress2).level)
    }
}
