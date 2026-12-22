package app.vicefit

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import java.io.File
import java.util.Locale

/** Navigation routes. Also used by the screenshot/demo tools through the "screen" extra. */
object Routes {
    const val WASTED = "wasted"
    const val HOME = "home"
    const val FITNESS = "fitness"
    const val CATEGORY = "category/{c}"
    const val EXERCISE = "exercise/{id}"
    const val GOALS = "goals"
    const val STATUS = "status"
    const val SETTINGS = "settings"
    const val ADJUST = "adjust/{field}"
    const val HISTORY = "history"
    const val INJURIES = "injuries"
    const val MISSION = "mission"

    fun category(c: Category) = "category/${c.name}"

    fun exercise(id: String) = "exercise/$id"

    fun adjust(f: Field) = "adjust/${f.route}"
}

class MainActivity : ComponentActivity() {
    private lateinit var sfx: Sfx

    /** Language of the system (or the one picked for this app in the system settings). */
    private fun systemLocale(): Locale = resources.configuration.locales[0]

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sfx = Sfx(this)
        prepareData(this, export = intent.getBooleanExtra("export", false))
        val progress = Progress(getSharedPreferences(Progress.PREFS, Context.MODE_PRIVATE))
        val profile = Profile(getSharedPreferences(Profile.PREFS, Context.MODE_PRIVATE), File(filesDir, Profile.HISTORY_FILE))
        // a test or demo can force the language without touching the saved choice: --es lang en
        I18n.current = I18n.resolve(intent.getStringExtra("lang") ?: progress.language, systemLocale())
        // opens straight on a given screen (for tests, screenshots and the README demos)
        val requested = intent.getStringExtra("screen")

        setContent {
            MaterialTheme {
                val nav = rememberSwipeDismissableNavController()
                var result by remember { mutableStateOf(MissionResult(true, 1, 2, 1, 5)) }
                val lostStreak = remember { progress.checkStreak() }
                // a route with an argument (exercise/aim) can't be the start destination: start at home and navigate
                val withArgument = requested?.contains('/') == true
                val start = if (withArgument) Routes.HOME else requested ?: if (lostStreak) Routes.WASTED else Routes.HOME
                LaunchedEffect(Unit) {
                    if (withArgument) {
                        nav.navigate(requested!!)
                    }
                }

                SwipeDismissableNavHost(nav, startDestination = start) {
                    composable(Routes.WASTED) {
                        WastedScreen(progress.level, sfx) {
                            nav.navigate(Routes.HOME) { popUpTo(Routes.WASTED) { inclusive = true } }
                        }
                    }
                    composable(Routes.HOME) {
                        HomeScreen(progress, sfx) { route -> nav.navigate(route) }
                    }
                    composable(Routes.FITNESS) {
                        FitnessScreen(
                            progress,
                            sfx,
                            openCategory = { c -> nav.navigate(Routes.category(c)) },
                            openGoals = { nav.navigate(Routes.GOALS) },
                            openSettings = { nav.navigate(Routes.SETTINGS) },
                        )
                    }
                    composable(Routes.CATEGORY) { e ->
                        val c = Category.entries.firstOrNull { it.name == e.arguments?.getString("c") } ?: Category.STRENGTH
                        CategoryScreen(progress, sfx, c) { id -> nav.navigate(Routes.exercise(id)) }
                    }
                    composable(Routes.EXERCISE) { e ->
                        ExerciseScreen(
                            progress,
                            sfx,
                            e.arguments?.getString("id") ?: "squat",
                            onMission = { r ->
                                result = r
                                nav.navigate(Routes.MISSION) { popUpTo(Routes.HOME) }
                            },
                            onBack = { nav.popBackStack() },
                        )
                    }
                    composable(Routes.GOALS) { GoalsScreen(progress, sfx) }
                    composable(Routes.STATUS) { StatusScreen(progress, profile) { nav.navigate(Routes.SETTINGS) } }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            progress,
                            profile,
                            sfx,
                            systemLocale(),
                            onLanguage = { choice ->
                                progress.chooseLanguage(choice)
                                intent.removeExtra("lang")
                                // rebuilds every screen in the new language; the back stack is kept
                                recreate()
                            },
                        ) { route -> nav.navigate(route) }
                    }
                    composable(Routes.ADJUST) { e ->
                        val field = Field.entries.firstOrNull { it.route == e.arguments?.getString("field") } ?: Field.WEIGHT
                        AdjustScreen(profile, field, sfx) { nav.popBackStack() }
                    }
                    composable(Routes.HISTORY) { HistoryScreen(profile) }
                    composable(Routes.INJURIES) { InjuryScreen(progress, sfx) }
                    composable(Routes.MISSION) {
                        MissionPassedScreen(result, sfx) {
                            nav.popBackStack(Routes.HOME, inclusive = false)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        sfx.release()
        super.onDestroy()
    }
}
