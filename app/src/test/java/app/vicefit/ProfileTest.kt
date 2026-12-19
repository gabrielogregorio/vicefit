package app.vicefit

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileTest {
    @After
    fun reset() {
        I18n.current = Language.EN
    }

    @Test
    fun bmiAndClass() {
        I18n.current = Language.PT
        assertEquals(24.69f, Health.bmi(80f, 180)!!, 0.01f)
        assertNull(Health.bmi(0f, 180))
        assertNull(Health.bmi(80f, 0))
        assertEquals("Abaixo do peso", Health.bmiClass(18.4f))
        assertEquals("Peso normal", Health.bmiClass(18.5f))
        assertEquals("Sobrepeso", Health.bmiClass(25f))
        assertEquals("Obesidade grau 1", Health.bmiClass(30f))
        assertEquals("Obesidade grau 3", Health.bmiClass(40f))
        I18n.current = Language.EN
        assertEquals("Normal weight", Health.bmiClass(22f))
        I18n.current = Language.ES
        assertEquals("Bajo peso", Health.bmiClass(17f))
    }

    @Test
    fun deurenbergBodyFat() {
        // male, BMI 25, 30 years: 1.2*25 + 0.23*30 - 10.8 - 5.4 = 20.7
        assertEquals(20.7f, Health.bodyFat(25f, 30, Sex.MALE)!!, 0.01f)
        // female, same BMI and age: +10.8
        assertEquals(31.5f, Health.bodyFat(25f, 30, Sex.FEMALE)!!, 0.01f)
        assertNull(Health.bodyFat(25f, 30, null))
        assertNull(Health.bodyFat(25f, 16, Sex.MALE))
    }

    @Test
    fun historyRoundTrip() {
        val entries = listOf(
            Entry(1000L, "weight", "71.0"),
            Entry(2000L, "name", "Player; with semicolon"),
            Entry(3000L, "weight", "70.4"),
        )
        val text = entries.joinToString("\n") { History.line(it) } + "\ngarbage\n"
        val read = History.parse(text)

        assertEquals(3, read.size)
        assertEquals("Player, with semicolon", read[1].value)
        assertEquals(listOf(1000L to 71.0f, 3000L to 70.4f), History.series(read, "weight"))
    }

    @Test
    fun descriptionWithWeightDifference() {
        I18n.current = Language.PT
        assertEquals("Peso 70,4 kg (−0,6)", describe(Entry(0L, "weight", "70.4"), 71.0f))
        assertEquals("Peso 71,0 kg", describe(Entry(0L, "weight", "71.0"), null))
        assertEquals("Sexo Masculino", describe(Entry(0L, "sex", "MALE"), null))
        assertEquals("Altura 178 cm", describe(Entry(0L, "height", "178"), null))
        I18n.current = Language.EN
        assertEquals("Weight 70.4 kg (−0.6)", describe(Entry(0L, "weight", "70.4"), 71.0f))
        assertEquals("Sex Female", describe(Entry(0L, "sex", "FEMALE"), null))
        assertEquals("Age 30 years", describe(Entry(0L, "age", "30"), null))
        I18n.current = Language.ES
        assertEquals("Edad 30 años", describe(Entry(0L, "age", "30"), null))
    }

    @Test
    fun profileSavesAndRecordsEveryChange() {
        val file = kotlin.io.path.createTempFile("history", ".txt").toFile()
        file.deleteOnExit()
        val prefs = FakePrefs()
        val p = Profile(prefs, file)
        p.saveWeight(80.5f)
        p.saveHeight(180)
        p.saveSex(Sex.MALE)

        val again = Profile(prefs, file)
        assertEquals(80.5f, again.weight)
        assertEquals(180, again.height)
        assertEquals(Sex.MALE, again.sex)
        assertEquals(listOf("weight", "height", "sex"), again.history.map { it.field })
        assertEquals("80.5", again.history[0].value)
        assertEquals(24.85f, again.bmi!!, 0.01f)
    }
}
