package app.vicefit

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class I18nTest {
    @After
    fun reset() {
        I18n.current = Language.EN
    }

    @Test
    fun automaticFollowsTheSystem() {
        assertEquals(Language.PT, I18n.resolve(I18n.AUTO, Locale.forLanguageTag("pt-BR")))
        assertEquals(Language.PT, I18n.resolve(null, Locale.forLanguageTag("pt-PT")))
        assertEquals(Language.ES, I18n.resolve(I18n.AUTO, Locale.forLanguageTag("es-MX")))
        assertEquals(Language.EN, I18n.resolve(I18n.AUTO, Locale.US))
        // any other language falls back to English
        assertEquals(Language.EN, I18n.resolve(I18n.AUTO, Locale.JAPAN))
        assertEquals(Language.EN, I18n.resolve("xx", Locale.GERMANY))
    }

    @Test
    fun manualChoiceWinsOverTheSystem() {
        assertEquals(Language.ES, I18n.resolve("es", Locale.forLanguageTag("pt-BR")))
        assertEquals(Language.PT, I18n.resolve("pt", Locale.US))
        assertEquals(Language.EN, I18n.resolve("en", Locale.forLanguageTag("es")))
    }

    @Test
    fun menuCyclesThroughEveryOption() {
        assertEquals("pt", I18n.next(I18n.AUTO))
        assertEquals("en", I18n.next("pt"))
        assertEquals("es", I18n.next("en"))
        assertEquals(I18n.AUTO, I18n.next("es"))
        assertEquals("pt", I18n.next(null))
    }

    @Test
    fun menuLabel() {
        I18n.current = Language.PT
        assertEquals("Auto (English)", I18n.label(I18n.AUTO, Locale.US))
        I18n.current = Language.EN
        assertEquals("Auto (Español)", I18n.label(I18n.AUTO, Locale.forLanguageTag("es-AR")))
        // a fixed language always shows in its own language
        assertEquals("Português", I18n.label("pt", Locale.US))
    }

    @Test
    fun catalogIsFullyTranslated() {
        val texts = Category.entries.flatMap { it.texts } +
            Catalog.all.flatMap { ex -> ex.stages.flatMap { listOf(it.name, it.tip) } + ex.unit } +
            Sex.entries.map { it.labelText } + Limb.entries.map { it.labelText } + FINGERS
        val blanks = texts.filter { l -> l.all().any { it.isBlank() } }
        assertTrue("Text missing in some language: ${blanks.map { it.pt }}", blanks.isEmpty())
        // the tips are full sentences: an identical English text means it was not translated
        val untranslated = Catalog.all.flatMap { ex -> ex.stages.map { it.tip } }.filter { it.en == it.pt || it.en == it.es }
        assertTrue("Tip not translated: ${untranslated.map { it.pt }}", untranslated.isEmpty())
    }

    @Test
    fun everyStringOfTheSourceGoesThroughTr() {
        // tr("pt", "en", "es") calls: the three texts must be filled and the English one must not be a copy of the Portuguese one
        // (except short words that are the same in both languages, like "Core", "Cardio" or units)
        val call = Regex("""\btr?\(\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\s*\)""")
        val src = File("src/main/java/app/vicefit").listFiles()!!.filter { it.extension == "kt" }
        val calls = src.flatMap { f -> call.findAll(f.readText()).map { f.name to it.groupValues.drop(1) }.toList() }
        assertTrue("No tr() call found", calls.size > 100)
        val empty = calls.filter { (_, v) -> v.any { it.isBlank() } }
        assertTrue("tr() with an empty text: $empty", empty.isEmpty())
        val same = calls.filter { (_, v) -> v[0] == v[1] && v[0].length > 12 }
        assertTrue("tr() with English equal to Portuguese: $same", same.isEmpty())
    }

    @Test
    fun numbersUseTheLanguageSeparator() {
        I18n.current = Language.PT
        assertEquals("70,5", Health.num(70.5f))
        I18n.current = Language.EN
        assertEquals("70.5", Health.num(70.5f))
        I18n.current = Language.ES
        assertEquals("70,5", Health.num(70.5f))
    }

    @Test
    fun targetTextInEveryLanguage() {
        val lunge = Catalog.byId("lunge")
        val jumps = Catalog.byId("jumps")
        I18n.current = Language.PT
        assertEquals("5 por lado", lunge.targetText(1))
        assertEquals("15 pulos", jumps.targetText(1))
        I18n.current = Language.EN
        assertEquals("5 per side", lunge.targetText(1))
        assertEquals("15 jumps", jumps.targetText(1))
        assertEquals("Bodyweight squat", Catalog.byId("squat").name(1))
        I18n.current = Language.ES
        assertEquals("15 saltos", jumps.targetText(1))
        assertEquals("Sentadilla goblet 8 kg", Catalog.byId("squat").name(10))
    }
}
