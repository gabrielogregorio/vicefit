package app.vicefit

import android.app.Activity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

private fun dayLeftFraction(): Float {
    val now = LocalTime.now().toSecondOfDay()

    return 1f - now / 86400f
}

/** "1 day" / "3 days" in the current language. */
fun daysText(n: Int): String = if (n == 1) tr("1 dia", "1 day", "1 día") else tr("$n dias", "$n days", "$n días")

@Composable
internal fun ScreenList(
    center: Int = 0,
    spacing: Int = 6,
    side: Int = 10,
    state: ScalingLazyListState = rememberScalingLazyListState(initialCenterItemIndex = center),
    content: ScalingLazyListScope.() -> Unit,
) {
    ScalingLazyColumn(
        Modifier.fillMaxSize(),
        state = state,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.dp),
        contentPadding = PaddingValues(horizontal = side.dp, vertical = 26.dp),
        content = content,
    )
}

// ---------------------------------------------------------------- phone home

private data class App(val route: String, val label: () -> String, val icon: Icon, val background: Brush)

@Composable
fun HomeScreen(progress: Progress, sfx: Sfx, open: (String) -> Unit) {
    val apps = remember {
        listOf(
            App(Routes.FITNESS, { "Fitness" }, Icon.HEART, Brush.linearGradient(listOf(Color(0xFFFFC43D), Color(0xFFF26B3A)))),
            App(Routes.GOALS, { tr("Objetivos", "Goals", "Objetivos") }, Icon.STAR, Brush.linearGradient(listOf(Color(0xFF39B6E8), Color(0xFF1667B8)))),
            App(Routes.STATUS, { "Status" }, Icon.PERSON, Brush.linearGradient(listOf(Color(0xFF8E5BD8), Color(0xFF3A2B8C)))),
            App(Routes.SETTINGS, { tr("Ajustes", "Settings", "Ajustes") }, Icon.GEAR, Brush.linearGradient(listOf(Color(0xFF8C96A8), Color(0xFF3C4250)))),
        )
    }
    var focused by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val clock = remember { LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) }
    LaunchedEffect(Unit) { progress.refreshDay() }
    val pending = progress.goals.size - progress.goalsDone()

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { drawWallpaper() }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 22.dp, start = 26.dp, end = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            UiText(clock, 20.sp, Color.White, weight = FontWeight.Medium, align = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE61A1B22))
                    .clickable { open(if (pending > 0) Routes.FITNESS else Routes.STATUS) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Flower(Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    UiText(tr("Lembretes", "Reminders", "Recordatorios"), 15.sp, Color.White, weight = FontWeight.Bold)
                }
                val text = when {
                    progress.missionDoneToday() -> tr("Missão do dia cumprida", "Daily mission passed", "Misión del día cumplida")
                    pending == 1 -> tr("1 objetivo pra hoje", "1 goal for today", "1 objetivo para hoy")
                    else -> tr("$pending objetivos pra hoje", "$pending goals for today", "$pending objetivos para hoy")
                }
                UiText(text, 12.sp, Color(0xFFDADAE2), weight = FontWeight.Medium, lines = 1)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                apps.forEachIndexed { i, app ->
                    Box(Modifier.size(40.dp)) {
                        Box(
                            Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(app.background)
                                .then(if (focused == i) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                .clickable {
                                    focused = i
                                    sfx.play(Sound.TICK)
                                    scope.launch {
                                        delay(140)
                                        open(app.route)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (app.icon == Icon.HEART) {
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(2.dp, Color.White, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) { GtaIcon(Icon.HEART, Color.White, diameter = 12.dp) }
                            } else {
                                GtaIcon(app.icon, Color.White, diameter = 20.dp)
                            }
                        }
                        if (app.route == Routes.FITNESS && pending > 0 && !progress.missionDoneToday()) {
                            Box(
                                Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Gta.Dot)
                                    .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xE61A1B22))
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                UiText(apps[focused].label(), 13.sp, Color.White, weight = FontWeight.SemiBold, lines = 1)
            }
        }
    }
}

/** Colorful flower of the reminders card. */
@Composable
private fun Flower(modifier: Modifier) {
    val colors = listOf(Color(0xFFFF6FA8), Color(0xFFFFB34D), Color(0xFF6FE0C8), Color(0xFF6FA8FF), Color(0xFFB98CFF), Color(0xFFFF8C6F))
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(Color.White, r, c)
        colors.forEachIndexed { i, color ->
            val a = Math.toRadians((i * 60 - 90).toDouble())
            drawCircle(color, r * 0.3f, c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.48f))
        }
        drawCircle(Color.White, r * 0.22f, c)
    }
}

// ---------------------------------------------------------------- Fitness app

@Composable
fun FitnessScreen(progress: Progress, sfx: Sfx, openCategory: (Category) -> Unit, openGoals: () -> Unit, openSettings: () -> Unit) {
    LaunchedEffect(Unit) { progress.refreshDay() }
    val level = progress.level
    BlackBackground {
        ScreenList {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        PlayerName(progress, 15.sp, menu = false, openSettings)
                        val state = if (progress.missionDoneToday()) tr("Treinado", "Trained", "Entrenado") else tr("Saudável", "Healthy", "Saludable")
                        UiText(state, 12.sp, Gta.Healthy, weight = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF8A7768), Color(0xFF3B302B))))
                            .border(1.5.dp, Gta.Divider, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { UiText(progress.name.first().uppercase(), 13.sp, Color.White, weight = FontWeight.Bold) }
                }
            }
            item { UiText("Fitness", 12.sp, Gta.Gray, Modifier.fillMaxWidth().padding(start = 8.dp), weight = FontWeight.Medium) }
            item {
                val total = progress.goals.size
                val done = progress.goalsDone()
                GtaCard(selected = true, onClick = {
                    sfx.play(Sound.TICK)
                    openGoals()
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            UiText(tr("Missão do dia", "Daily mission", "Misión del día"), 14.sp, Gta.MenuPink)
                            UiText(tr("Nível", "Level", "Nivel") + " $level · $done/$total", 13.sp, Gta.Gray, weight = FontWeight.Medium)
                        }
                        Ring(if (total == 0) 0f else done / total.toFloat(), Gta.MenuPink, Icon.STAR)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (progress.missionDoneToday()) {
                        InnerCard(Gta.Gray) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UiText(
                                    tr("Treino concluído.\nDescanse e recupere.", "Workout complete.\nRest and recover.", "Entrenamiento completo.\nDescansa y recupérate."),
                                    12.sp, Gta.White, Modifier.weight(1f), FontWeight.Medium,
                                )
                                GtaIcon(Icon.CLOCK, Gta.White)
                            }
                        }
                    } else {
                        InnerCard(Gta.MenuPink) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UiText(tr("Janela de treino", "Workout window", "Ventana de entrenamiento"), 12.sp, Gta.Strength, Modifier.weight(1f), FontWeight.Medium)
                                GtaIcon(Icon.HOURGLASS, Gta.Strength, diameter = 12.dp)
                            }
                            Spacer(Modifier.height(6.dp))
                            ProgressBar(dayLeftFraction(), Gta.Strength)
                        }
                    }
                }
            }
            progress.activeCategories().forEach { cat ->
                item {
                    val color = Gta.color(cat)
                    val list = progress.goalsOfCategory(cat)
                    val done = progress.doneInCategory(cat)
                    GtaCard(onClick = {
                        sfx.play(Sound.TICK)
                        openCategory(cat)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                UiText(cat.title, 14.sp, color)
                                UiText(tr("Nível", "Level", "Nivel") + " $level", 13.sp, Gta.Gray, weight = FontWeight.Medium)
                                UiText(tr("$done de ${list.size} hoje", "$done of ${list.size} today", "$done de ${list.size} hoy"), 11.sp, Gta.Gray.copy(alpha = 0.7f), weight = FontWeight.Medium)
                            }
                            Ring(done / list.size.toFloat(), color, categoryIcon(cat))
                        }
                    }
                }
            }
            item { UiText(tr("Corpo e constância", "Body and consistency", "Cuerpo y constancia"), 12.sp, Gta.Gray, Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), weight = FontWeight.Medium) }
            item {
                GtaCard {
                    UiText(Progression.shape(level), 14.sp, Gta.White, weight = FontWeight.ExtraBold)
                    UiText(tr("Sequência", "Streak", "Racha") + " - " + daysText(progress.streak), 13.sp, Gta.White, weight = FontWeight.Medium)
                    UiText(tr("Melhor", "Best", "Mejor") + " - " + daysText(progress.bestStreak), 13.sp, Gta.White, weight = FontWeight.Medium)
                    UiText(tr("Ritmo", "Pace", "Ritmo") + " - " + Progression.pace(level).lowercase(I18n.current.locale).replaceFirstChar { it.uppercase() }, 13.sp, Gta.White, weight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun categoryIcon(c: Category) = when (c) {
    Category.STRENGTH -> Icon.HEART
    Category.CARDIO -> Icon.BOLT
    Category.CORE -> Icon.EYE
    Category.BARBELL -> Icon.DUMBBELL
    Category.RUNNING -> Icon.PERSON
    Category.FOCUS -> Icon.CROSSHAIR
    Category.LIGHT -> Icon.CLOCK
    Category.MIXED -> Icon.STAR
    Category.FLEXIBILITY -> Icon.HOURGLASS
    Category.GRIP -> Icon.DUMBBELL
    Category.BAND -> Icon.BOLT
}

// ---------------------------------------------------------------- category list

@Composable
fun CategoryScreen(progress: Progress, sfx: Sfx, cat: Category, openExercise: (String) -> Unit) {
    val color = Gta.color(cat)
    val n = progress.level
    BlackBackground {
        ScreenList(center = 1) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    UiText(cat.title, 16.sp, color, weight = FontWeight.Bold, align = TextAlign.Center)
                    UiText(tr("Nível $n · ${Progression.SETS} séries", "Level $n · ${Progression.SETS} sets", "Nivel $n · ${Progression.SETS} series"), 12.sp, Gta.Gray, weight = FontWeight.Medium, align = TextAlign.Center)
                }
            }
            // only the goals: an exercise unchecked in Goals leaves the track too
            progress.goalsOfCategory(cat).forEach { ex ->
                item {
                    ExerciseRow(ex, n, color, progress.isDone(ex.id), ex.id in progress.goals, injured = ex.id !in progress.doneToday && progress.relief(ex.id) != null) {
                        sfx.play(Sound.TICK)
                        openExercise(ex.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(ex: Exercise, level: Int, color: Color, done: Boolean, goal: Boolean, injured: Boolean, onClick: () -> Unit) {
    GtaCard(selected = goal && !done, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExerciseFigure(ex, Modifier.size(34.dp), color, running = false)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                UiText(ex.name(level), 13.sp, Gta.White, weight = FontWeight.SemiBold)
                if (injured) {
                    UiText(injuryTag(), 11.sp, Gta.Fail, weight = FontWeight.Medium, lines = 1)
                } else {
                    UiText("${ex.sets} × ${ex.targetText(level)}", 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                }
            }
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                when {
                    done -> {
                        // covered by an injury: the check is dimmed, done for real is solid
                        Box(Modifier.size(22.dp).clip(CircleShape).background(if (injured) color.copy(alpha = 0.35f) else color), contentAlignment = Alignment.Center) {
                            GtaIcon(Icon.CHECK, Color(0xFF0B0B0D), diameter = 12.dp)
                        }
                    }

                    goal -> GtaIcon(Icon.STAR, Gta.MenuPink, diameter = 15.dp)
                }
            }
        }
    }
}

/** Short tag on the rows of exercises covered by an injury. */
internal fun injuryTag() = tr("Lesão · já conta", "Injury · counted", "Lesión · ya cuenta")

// ---------------------------------------------------------------- goals

@Composable
fun GoalsScreen(progress: Progress, sfx: Sfx) {
    val state = rememberScalingLazyListState(initialCenterItemIndex = 1)
    // each row previews its exercise, but only the rows on screen animate: the others stay still
    val onScreen by remember { derivedStateOf { state.layoutInfo.visibleItemsInfo.map { it.index }.toSet() } }
    BlackBackground {
        ScreenList(center = 1, spacing = 5, state = state) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    UiText(tr("Objetivos", "Goals", "Objetivos"), 16.sp, Gta.MenuPink, weight = FontWeight.Bold, align = TextAlign.Center)
                    val n = progress.goals.size
                    UiText(tr("$n na missão do dia", "$n in the daily mission", "$n en la misión del día"), 12.sp, Gta.Gray, weight = FontWeight.Medium, align = TextAlign.Center)
                }
            }
            Catalog.all.forEachIndexed { i, ex ->
                item {
                    val checked = ex.id in progress.goals
                    val color = Gta.color(ex.category)
                    GtaCard(selected = checked, onClick = {
                        sfx.play(Sound.SELECT)
                        sfx.vibrateShort()
                        progress.toggleGoal(ex.id)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)).background(color.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                // the header is item 0, so the exercise of index i is list item i + 1
                                ExerciseFigure(ex, Modifier.size(58.dp), color, running = (i + 1) in onScreen)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                UiText(ex.name(progress.level), 13.sp, Gta.White)
                                UiText(ex.category.short, 11.sp, color, weight = FontWeight.Medium, lines = 1)
                            }
                            GtaIcon(Icon.STAR, if (checked) Gta.MenuPink else Gta.Divider, diameter = 16.dp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- doing an exercise

private sealed interface Step {
    data object Ready : Step
    data class Set(val n: Int) : Step
    data class Rest(val next: Int, val total: Int) : Step
    data object Finished : Step
}

/** "Set 2/3" in the current language. */
internal fun setLabel(n: Int, total: Int) = tr("Série $n/$total", "Set $n/$total", "Serie $n/$total")

@Composable
fun ExerciseScreen(progress: Progress, sfx: Sfx, id: String, onMission: (MissionResult) -> Unit, onBack: () -> Unit) {
    val ex = Catalog.byId(id)
    val color = Gta.color(ex.category)
    val level = progress.level
    val sets = ex.sets
    // focus tires the mind, not the muscle, and the light tracks are low effort: short rest
    // grip alternates hands, so each hand already rests during the other one's set
    val rest = if (ex.category == Category.FOCUS || ex.category == Category.GRIP || ex.category.light) 30 else Progression.rest(level)
    var step by remember { mutableStateOf<Step>(Step.Ready) }
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val w = (ctx as Activity).window
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    fun setDone(n: Int) {
        if (n + 1 < sets) {
            step = Step.Rest(n + 1, rest)

            return
        }
        val res = progress.markDone(id)
        if (res != null) {
            onMission(res)
        } else {
            step = Step.Finished
        }
    }

    BlackBackground {
        when (val s = step) {
            Step.Ready -> ScreenList(center = 0, spacing = 5, side = 14) {
                item { ExerciseFigure(ex, Modifier.size(96.dp), color) }
                item { UiText(ex.name(level), 16.sp, color, weight = FontWeight.Bold, align = TextAlign.Center) }
                item {
                    UiText(
                        tr(
                            if (sets == 1) "1 série × ${ex.targetText(level)}" else "$sets séries × ${ex.targetText(level)}\ndescanso $rest s",
                            if (sets == 1) "1 set × ${ex.targetText(level)}" else "$sets sets × ${ex.targetText(level)}\nrest $rest s",
                            if (sets == 1) "1 serie × ${ex.targetText(level)}" else "$sets series × ${ex.targetText(level)}\ndescanso $rest s",
                        ),
                        12.sp,
                        Gta.Gray,
                        weight = FontWeight.Medium,
                        align = TextAlign.Center,
                    )
                }
                if (ex.id in progress.doneToday) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GtaIcon(Icon.CHECK, color, diameter = 12.dp)
                            Spacer(Modifier.width(4.dp))
                            UiText(tr("Feito hoje", "Done today", "Hecho hoy"), 12.sp, color, lines = 1)
                        }
                    }
                }
                val relief = progress.relief(ex.id)
                if (relief != null) {
                    item { GtaCard { UiText(Injury.note(relief), 12.sp, Gta.Fail, weight = FontWeight.Medium, lines = 4) } }
                }
                item {
                    GtaButton(tr("Começar", "Start", "Empezar"), Modifier.padding(horizontal = 10.dp), highlight = color) {
                        sfx.play(Sound.GO)
                        sfx.vibrateShort()
                        step = Step.Set(0)
                    }
                }
                item {
                    val checked = ex.id in progress.goals
                    val label = if (checked) "★ " + tr("Objetivo", "Goal", "Objetivo") else "☆ " + tr("Marcar objetivo", "Mark as goal", "Marcar objetivo")
                    GtaButton(label, Modifier.padding(horizontal = 16.dp), height = 34.dp) {
                        sfx.play(Sound.SELECT)
                        progress.toggleGoal(ex.id)
                    }
                }
                item { GtaCard { UiText(ex.stage(level).tip.text, 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 4) } }
                val next = ex.stages.firstOrNull { it.level > level }
                if (next != null) {
                    item {
                        UiText(
                            tr("Nível ${next.level}: vira ${next.name}", "Level ${next.level}: becomes ${next.name}", "Nivel ${next.level}: pasa a ${next.name}"),
                            11.sp, Gta.Gray.copy(alpha = 0.75f), weight = FontWeight.Medium, align = TextAlign.Center,
                        )
                    }
                }
            }

            is Step.Set -> ActiveSet(progress, ex, level, color, s.n, sets, sfx) { setDone(s.n) }
            is Step.Rest -> Rest(s, color, sets, sfx) { step = Step.Set(s.next) }
            Step.Finished -> Finished(progress, color, sfx, onBack)
        }
    }
}

/** Thin screen outline with the sets done and the small white tick at the tip. */
@Composable
internal fun EdgeRing(fraction: Float, color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 4.dp.toPx()
        val tl = Offset(stroke, stroke)
        val sz = Size(size.width - stroke * 2, size.height - stroke * 2)
        drawArc(Color(0xFF17171B), 0f, 360f, false, tl, sz, style = Stroke(stroke))
        if (fraction > 0f) {
            val angle = 360f * fraction
            drawArc(color.copy(alpha = 0.8f), -90f, angle, false, tl, sz, style = Stroke(stroke))
            val a = Math.toRadians((-90f + angle).toDouble())
            val c = Offset(size.width / 2, size.height / 2)
            val r = sz.width / 2
            val d = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color.White, c + d * (r - stroke), c + d * (r + stroke * 0.8f), stroke * 0.7f, StrokeCap.Round)
        }
    }
}

@Composable
private fun ActiveSet(progress: Progress, ex: Exercise, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    if (ex.focus != null) {
        FocusSet(progress, ex, ex.focus, level, color, n, total, sfx, onDone)

        return
    }
    if (ex.kind == Kind.REPS && ex.detection != null) {
        SensorSet(ex, level, color, n, total, sfx, onDone)

        return
    }
    var left by remember(n) { mutableIntStateOf(ex.target(level)) }
    var paused by remember(n) { mutableStateOf(false) }
    // one finger at a time: the set walks from the index to the pinky, each Done moves to the next finger
    val single = ex.id == Catalog.SINGLE_FINGER
    var finger by remember(n) { mutableIntStateOf(0) }
    if (ex.kind == Kind.TIME) {
        LaunchedEffect(n, paused) {
            while (!paused && left > 0) {
                delay(1000)
                left -= 1
                if (left in 1..3) {
                    sfx.play(Sound.BEEP)
                }
            }
            if (left == 0) {
                sfx.play(Sound.GO)
                sfx.vibrateStrong()
                onDone()
            }
        }
    }
    EdgeRing(n / total.toFloat(), color)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 22.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val grip = ex.id in Catalog.alternatingHands
        val leftHand = Catalog.leftHandOnSet(n, progress.relief(ex.id))
        UiText(setLabel(n + 1, total) + (if (grip) " · " + handText(leftHand) else ""), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        // the figure gives up height when the name takes two lines, so the button always stays inside the round screen
        ExerciseFigure(ex, Modifier.weight(1f, fill = false).size(78.dp), color, fingers = if (single) setOf(finger) else FINGERS.indices.toSet(), left = leftHand)
        UiText(if (single) FINGERS[finger].text else ex.name(level), 13.sp, color, Modifier.padding(horizontal = 30.dp), align = TextAlign.Center, lines = 2)
        if (ex.kind == Kind.TIME) {
            UiText(clock(left), 30.sp, Gta.White, Modifier.clickable { paused = !paused }, FontWeight.ExtraBold, TextAlign.Center, 1)
            Box(Modifier.padding(horizontal = 60.dp)) {
                GtaButton(if (paused) tr("Continuar", "Resume", "Continuar") else tr("Pular", "Skip", "Saltar"), height = 30.dp) {
                    sfx.play(Sound.TICK)
                    if (paused) {
                        paused = false
                    } else {
                        left = -1
                        onDone()
                    }
                }
            }
        } else {
            UiText(if (single) "${ex.target(level)} $UNIT_REPS" else ex.targetText(level), 28.sp, Gta.White, weight = FontWeight.ExtraBold, align = TextAlign.Center, lines = 1)
            val more = single && finger < FINGERS.lastIndex
            Box(Modifier.padding(horizontal = if (more) 44.dp else 58.dp)) {
                GtaButton(if (more) tr("Próximo dedo", "Next finger", "Siguiente dedo") else tr("Feito", "Done", "Hecho"), height = 34.dp, highlight = color) {
                    sfx.play(Sound.SELECT)
                    sfx.vibrateShort()
                    if (more) {
                        finger += 1
                    } else {
                        onDone()
                    }
                }
            }
        }
    }
}

/** Countdown text: seconds under a minute, m:ss above. */
internal fun clock(seconds: Int): String = if (seconds < 60) "$seconds s" else "${seconds / 60}:${"%02d".format(seconds % 60)}"

internal fun handText(left: Boolean) = if (left) tr("mão esquerda", "left hand", "mano izquierda") else tr("mão direita", "right hand", "mano derecha")

/** Hint during the countdown: get into position, then hold still for the last 3 s. */
internal fun countdownHint(left: Int) = if (left > 3) tr("Se posiciona", "Get in position", "Colócate") else tr("Fica parado", "Hold still", "Quédate quieto")

internal fun noSensorText() = tr("Sensor indisponível", "Sensor unavailable", "Sensor no disponible")

internal fun finishText() = tr("Terminar", "Finish", "Terminar")

/** Set counted by the sensor: the number goes up by itself on each repetition. */
@Composable
private fun SensorSet(ex: Exercise, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    val target = ex.target(level) * (if (ex.perSide) 2 else 1)
    var adjust by remember(n) { mutableIntStateOf(0) }
    var finished by remember(n) { mutableStateOf(false) }
    var countdown by remember(n) { mutableIntStateOf(START_COUNTDOWN) }
    val bump = remember(n) { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val fast = ex.detection is Detection.Impact || ex.detection is Detection.Jump
    val reading = rememberRepCounter(ex, n, delayMs = (START_COUNTDOWN * 1000L - 2600L).coerceAtLeast(0L)) { r ->
        sfx.play(Sound.TICK)
        // jumps/strides come too fast to vibrate on every one: vibrates every 10
        if (!fast || r % 10 == 0) {
            sfx.vibrateShort()
        }
        scope.launch {
            bump.snapTo(1.35f)
            bump.animateTo(1f, tween(220))
        }
    }
    val done = (reading.reps + adjust).coerceAtLeast(0)
    LaunchedEffect(n) {
        while (countdown > 0) {
            // strong beep only on the last 3; before that a tick to give time to get into position
            sfx.play(if (countdown <= 3) Sound.BEEP else Sound.TICK)
            delay(1000)
            countdown -= 1
        }
        sfx.play(Sound.GO)
        sfx.vibrateShort()
    }
    LaunchedEffect(done) {
        if (!finished && done >= target) {
            finished = true
            delay(350)
            sfx.play(Sound.GO)
            sfx.vibrateStrong()
            onDone()
        }
    }

    EdgeRing(done / target.toFloat(), color)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        UiText(setLabel(n + 1, total), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        Figure(ex.anim, ex.dumbbell, Modifier.size(50.dp), color = color, barbell = ex.barbell, band = ex.band)
        UiText(ex.name(level), 12.sp, color, Modifier.padding(horizontal = 34.dp), align = TextAlign.Center, lines = 1)
        if (reading.noSensor) {
            UiText(noSensorText(), 12.sp, Gta.Gray, align = TextAlign.Center, lines = 1)
        } else if (countdown > 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                UiText(countdownHint(countdown), 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                UiText("$countdown", 32.sp, Gta.White, weight = FontWeight.ExtraBold, align = TextAlign.Center, lines = 1)
            }
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                UiText("$done", 38.sp, Gta.White, Modifier.scale(bump.value), FontWeight.ExtraBold, TextAlign.Center, 1)
                UiText(" / $target", 16.sp, Gta.Gray, Modifier.padding(bottom = 7.dp), FontWeight.Bold, lines = 1)
            }
        }
        Wave(reading, color, Modifier.width(118.dp).height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(38.dp)) {
                GtaButton("−1", height = 28.dp) {
                    sfx.play(Sound.TICK)
                    adjust -= 1
                }
            }
            Box(Modifier.width(76.dp)) {
                GtaButton(finishText(), height = 28.dp) {
                    sfx.play(Sound.SELECT)
                    if (!finished) {
                        finished = true
                        onDone()
                    }
                }
            }
            Box(Modifier.width(38.dp)) {
                GtaButton("+1", height = 28.dp) {
                    sfx.play(Sound.TICK)
                    adjust += 1
                }
            }
        }
    }
}

/** Chart of the sensor signal over the last ~3 s. */
@Composable
private fun Wave(reading: RepReading, color: Color, modifier: Modifier) {
    val head = reading.head
    Canvas(modifier) {
        val n = reading.wave.size
        val mid = size.height / 2
        drawLine(Gta.DarkGray, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        if (head < 2) {
            return@Canvas
        }
        val count = minOf(head, n)
        val path = androidx.compose.ui.graphics.Path()
        for (k in 0 until count) {
            val v = reading.wave[(head - count + k) % n]
            val x = size.width * (k + (n - count)) / (n - 1)
            val y = mid - v * mid * 0.9f
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Rest(s: Step.Rest, color: Color, total: Int, sfx: Sfx, onEnd: () -> Unit) {
    var fullTime by remember(s) { mutableIntStateOf(s.total) }
    var left by remember(s) { mutableIntStateOf(s.total) }
    LaunchedEffect(s) {
        while (left > 0) {
            delay(1000)
            left -= 1
            if (left in 1..3) {
                sfx.play(Sound.BEEP)
            }
        }
        sfx.play(Sound.REST_END)
        sfx.vibrateStrong()
        onEnd()
    }
    EdgeRing(s.next / total.toFloat(), color)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        UiText(tr("Descanso", "Rest", "Descanso"), 13.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        Spacer(Modifier.height(4.dp))
        Ring(left / fullTime.toFloat(), Gta.Cardio, Icon.CLOCK, diameter = 84.dp)
        Spacer(Modifier.height(2.dp))
        UiText("$left s", 24.sp, Gta.White, weight = FontWeight.ExtraBold, align = TextAlign.Center, lines = 1)
        val next = s.next + 1
        UiText(tr("Próxima: série $next/$total", "Next: set $next/$total", "Siguiente: serie $next/$total"), 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(54.dp)) {
                GtaButton("+15", height = 28.dp) {
                    sfx.play(Sound.TICK)
                    left += 15
                    fullTime += 15
                }
            }
            Box(Modifier.width(62.dp)) {
                GtaButton(tr("Pular", "Skip", "Saltar"), height = 28.dp) {
                    sfx.play(Sound.TICK)
                    left = 0
                }
            }
        }
    }
}

@Composable
private fun Finished(progress: Progress, color: Color, sfx: Sfx, onBack: () -> Unit) {
    LaunchedEffect(Unit) {
        sfx.play(Sound.LEVEL_UP, 0.8f)
        sfx.vibrateShort()
    }
    val total = progress.goals.size
    val done = progress.goalsDone()
    Column(
        Modifier
            .fillMaxSize()
            .clickable { onBack() }
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            GtaIcon(Icon.CHECK, Color(0xFF0B0B0D), diameter = 26.dp)
        }
        Spacer(Modifier.height(8.dp))
        UiText(tr("Exercício concluído", "Exercise complete", "Ejercicio completado"), 15.sp, Gta.White, weight = FontWeight.Bold, align = TextAlign.Center)
        UiText(tr("Objetivos de hoje $done/$total", "Today's goals $done/$total", "Objetivos de hoy $done/$total"), 12.sp, Gta.Gray, weight = FontWeight.Medium, align = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        ProgressBar(if (total == 0) 0f else done / total.toFloat(), Gta.MenuPink, Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(12.dp))
        Box(Modifier.padding(horizontal = 30.dp)) {
            GtaButton(tr("Voltar", "Back", "Volver"), height = 32.dp) {
                sfx.play(Sound.TICK)
                onBack()
            }
        }
    }
}

// ---------------------------------------------------------------- status (pause menu)

@Composable
fun StatusScreen(progress: Progress, profile: Profile, openSettings: () -> Unit) {
    MenuBackground {
        ScreenList(center = 1, spacing = 0, side = 22) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    PlayerName(progress, 22.sp, menu = true, openSettings)
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(Gta.MenuPink))
                }
            }
            val level = progress.level
            val rows = listOf(
                tr("Nível", "Level", "Nivel") to "$level",
                tr("Patente", "Rank", "Rango") to Progression.rank(level),
                tr("Forma", "Shape", "Forma") to Progression.shape(level),
                tr("Sequência", "Streak", "Racha") to daysText(progress.streak),
                tr("Melhor", "Best", "Mejor") to daysText(progress.bestStreak),
                tr("Missões", "Missions", "Misiones") to "${progress.totalMissions}",
                tr("Exercícios", "Exercises", "Ejercicios") to "${progress.totalExercises}",
                tr("Ritmo", "Pace", "Ritmo") to Progression.pace(level),
                tr("Séries", "Sets", "Series") to "${Progression.SETS}",
                tr("Descanso", "Rest", "Descanso") to "${Progression.rest(level)} s",
            ) + listOfNotNull(
                if (profile.weight > 0f) tr("Peso", "Weight", "Peso") to "${Health.num(profile.weight)} kg" else null,
                profile.bmi?.let { tr("IMC", "BMI", "IMC") to Health.num(it) },
            )
            rows.forEach { (k, v) -> item { MenuRow(k, v) } }
            Category.entries.forEach { c ->
                item { MenuRow(c.short, "Lvl $level", dim = true) }
            }
        }
    }
}

/** Player name (Fitness and Status): tap opens Settings, where it is edited. */
@Composable
private fun PlayerName(progress: Progress, size: TextUnit, menu: Boolean, openSettings: () -> Unit) {
    val m = Modifier.fillMaxWidth().clickable { openSettings() }
    if (menu) {
        MenuText(progress.name, size, Gta.White, m)
    } else {
        UiText(progress.name, size, Gta.White, m, FontWeight.Bold, lines = 1)
    }
}

@Composable
private fun MenuRow(name: String, value: String, dim: Boolean = false) {
    val color = if (dim) Gta.White.copy(alpha = 0.5f) else Gta.White
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            MenuText(name, 14.sp, color, Modifier.weight(1f))
            MenuText(value, 14.sp, color, align = TextAlign.End)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Gta.MenuLine))
    }
}

// ---------------------------------------------------------------- mission passed

@Composable
fun MissionPassedScreen(res: MissionResult, sfx: Sfx, onContinue: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) }
    val line = remember { Animatable(0f) }
    val title = remember { Animatable(1.6f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        sfx.play(Sound.MISSION)
        sfx.vibrateStrong()
        stage = 1
        scope.launch { title.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        delay(300)
        line.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        for (i in 2..4) {
            delay(450)
            stage = i
            sfx.play(Sound.TICK, 0.7f)
        }
        delay(700)
        sfx.play(Sound.LEVEL_UP)
        stage = 5
    }
    MenuBackground {
        Column(
            Modifier
                .fillMaxSize()
                .clickable(enabled = stage >= 5) { onContinue() }
                .padding(top = 30.dp, start = 38.dp, end = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.alpha(if (stage >= 1) 1f else 0f).scale(title.value)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MenuText(tr("Missão", "Mission", "Misión"), 27.sp, Gta.MenuPink, align = TextAlign.Center)
                    MenuText(tr("cumprida", "passed", "cumplida"), 27.sp, Gta.White, align = TextAlign.Center)
                }
            }
            Box(Modifier.fillMaxWidth(line.value).height(1.5.dp).background(Gta.MenuPink))
            Spacer(Modifier.height(4.dp))
            val rows = listOf(
                tr("Nível", "Level", "Nivel") to "${res.levelBefore} → ${res.levelAfter}",
                tr("Sequência", "Streak", "Racha") to daysText(res.streak),
                tr("Exercícios", "Exercises", "Ejercicios") to "${res.exercises}",
            )
            rows.forEachIndexed { i, (k, v) ->
                AnimatedVisibility(stage >= i + 2, enter = fadeIn() + slideInHorizontally { it / 3 }) {
                    MenuRow(k, v)
                }
            }
            Spacer(Modifier.height(6.dp))
            AnimatedVisibility(stage >= 5, enter = fadeIn()) {
                MenuText(tr("Toque pra continuar", "Tap to continue", "Toca para continuar"), 12.sp, Gta.White.copy(alpha = 0.7f), align = TextAlign.Center)
            }
        }
    }
}

// ---------------------------------------------------------------- wasted

@Composable
fun WastedScreen(level: Int, sfx: Sfx, onContinue: () -> Unit) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        sfx.play(Sound.WASTED)
        sfx.vibrateStrong()
        anim.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF151515), Color(0xFF3A1016))))
            .clickable { onContinue() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(anim.value)) {
            MenuText("Wasted", 52.sp, Color(0xFFD2283D), Modifier.scale(1.4f - 0.4f * anim.value), align = TextAlign.Center)
            MenuText(tr("Sequência perdida", "Streak lost", "Racha perdida"), 15.sp, Gta.White, align = TextAlign.Center)
            UiText(tr("Nível $level mantido.", "Level $level kept.", "Nivel $level conservado."), 12.sp, Gta.Gray, weight = FontWeight.Medium, align = TextAlign.Center)
        }
    }
}

/** Countdown seconds before a sensor set. The watch calibrates the position in the last 2.6 s. */
internal const val START_COUNTDOWN = 8
