package app.vicefit

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale

/** Every main screen renders in the three languages (Robolectric, no watch or emulator). */
@RunWith(RobolectricTestRunner::class)
class ScreensTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val progress = Progress(FakePrefs())
    private val profile = Profile(FakePrefs(), kotlin.io.path.createTempFile("history", ".txt").toFile().apply { deleteOnExit() })

    @After
    fun reset() {
        I18n.current = Language.EN
    }

    private fun show(language: Language, content: @androidx.compose.runtime.Composable (Sfx) -> Unit) {
        I18n.current = language
        val sfx = Sfx(rule.activity)
        rule.setContent { content(sfx) }
    }

    private fun seen(text: String) {
        rule.onNodeWithText(text, substring = true).assertIsDisplayed()
    }

    @Test
    fun homeInPortuguese() {
        show(Language.PT) { HomeScreen(progress, it) {} }
        seen("Lembretes")
        seen("objetivos pra hoje")
    }

    @Test
    fun homeInEnglish() {
        show(Language.EN) { HomeScreen(progress, it) {} }
        seen("Reminders")
        seen("goals for today")
    }

    @Test
    fun homeInSpanish() {
        show(Language.ES) { HomeScreen(progress, it) {} }
        seen("Recordatorios")
        seen("objetivos para hoy")
    }

    @Test
    fun fitness() {
        show(Language.EN) { FitnessScreen(progress, it, {}, {}, {}) }
        seen("Your name")
        seen("Daily mission")
        seen("Workout window")
    }

    @Test
    fun categoryAndExercise() {
        show(Language.ES) { CategoryScreen(progress, it, Category.STRENGTH) {} }
        seen("Entrenamiento de fuerza")
        seen("Sentadilla libre")
    }

    @Test
    fun exerciseReady() {
        show(Language.PT) { ExerciseScreen(progress, it, "squat", {}, {}) }
        seen("Agachamento livre")
        seen("Começar")
    }

    @Test
    fun statusUsesMenuCaps() {
        show(Language.EN) { StatusScreen(progress, profile) {} }
        seen("YOUR NAME")
        seen("RANK")
        seen("BEACHFRONT ROOKIE")
    }

    @Test
    fun missionPassedAndWasted() {
        show(Language.ES) { MissionPassedScreen(MissionResult(true, 3, 4, 2, 6), it) {} }
        seen("MISIÓN")
        seen("CUMPLIDA")
    }

    @Test
    fun wasted() {
        show(Language.PT) { WastedScreen(7, it) {} }
        seen("WASTED")
        seen("Nível 7 mantido.")
    }

    @Test
    fun settingsLanguageRowCycles() {
        var chosen = ""
        show(Language.EN) { SettingsScreen(progress, profile, it, Locale.forLanguageTag("es"), onLanguage = { c -> chosen = c }) {} }
        seen("Auto (Español)")
        rule.onNodeWithText("Language").performClick()
        assertEquals("pt", chosen)
    }

    @Test
    fun injuryMarksExercisesAsDone() {
        show(Language.PT) { InjuryScreen(progress, it) }
        seen("Toca no que está machucado")
        rule.onNodeWithText("Braço esquerdo").performClick()
        assertEquals(setOf(Limb.LEFT_ARM), progress.injured)
        seen("exercícios contam como feitos")
    }

    @Test
    fun exerciseShowsTheInjuryNote() {
        progress.toggleInjury(Limb.LEFT_ARM)
        show(Language.EN) { ExerciseScreen(progress, it, "curl", {}, {}) }
        seen("do the right side only")
    }

    @Test
    fun historyEmpty() {
        show(Language.PT) { HistoryScreen(profile) }
        seen("Salva o peso pra começar o gráfico")
    }

    @Test
    fun adjustWeightShowsLiveBmi() {
        profile.saveHeight(180)
        show(Language.EN) { AdjustScreen(profile, Field.WEIGHT, it) {} }
        seen("Weight")
        seen("BMI 23.1")
    }
}
