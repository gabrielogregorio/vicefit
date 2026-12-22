package app.vicefit

import android.app.RemoteInput
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Editable numeric fields: range, button steps and crown step. */
enum class Field(val route: String, private val titleText: Localized, private val unitText: Localized, val min: Float, val max: Float, val default: Float, val steps: List<Float>, val decimals: Int) {
    WEIGHT("weight", t("Peso", "Weight", "Peso"), t("kg", "kg", "kg"), 30f, 250f, 75f, listOf(-1f, -0.1f, 0.1f, 1f), 1),
    HEIGHT("height", t("Altura", "Height", "Altura"), t("cm", "cm", "cm"), 120f, 220f, 170f, listOf(-5f, -1f, 1f, 5f), 0),
    AGE("age", t("Idade", "Age", "Edad"), t("anos", "years", "años"), 14f, 99f, 30f, listOf(-5f, -1f, 1f, 5f), 0),
    ;

    val title: String get() = titleText.text
    val unit: String get() = unitText.text
}

private fun Field.current(p: Profile): Float = when (this) {
    Field.WEIGHT -> p.weight
    Field.HEIGHT -> p.height.toFloat()
    Field.AGE -> p.age.toFloat()
}

private val SETTINGS_COLOR = Color(0xFF9AA4B8)

private fun setText() = tr("Informar", "Set", "Indicar")

/** Settings screen: name, language, weight, height, age, sex, live BMI and a shortcut to the history. */
@Composable
fun SettingsScreen(progress: Progress, profile: Profile, sfx: Sfx, systemLocale: Locale, onLanguage: (String) -> Unit, open: (String) -> Unit) {
    var noKeyboard by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.let { RemoteInput.getResultsFromIntent(it) }?.getCharSequence(NAME_KEY)?.toString()
        if (!text.isNullOrBlank()) {
            progress.rename(text)
            profile.record("name", progress.name)
            sfx.play(Sound.SELECT)
        }
    }

    fun askName() {
        // system text input (keyboard, voice, handwriting): the same one wear-input opens
        val ri = RemoteInput.Builder(NAME_KEY).setLabel(Progress.defaultName()).build()
        val i = Intent("android.support.wearable.input.action.REMOTE_INPUT")
            .putExtra("android.support.wearable.input.extra.REMOTE_INPUTS", arrayOf(ri))
        runCatching { launcher.launch(i) }.onFailure { noKeyboard = true }
    }

    BlackBackground {
        ScreenList(center = 1, spacing = 5) {
            item { UiText(tr("Ajustes", "Settings", "Ajustes"), 16.sp, SETTINGS_COLOR, weight = FontWeight.Bold, align = TextAlign.Center) }
            item {
                val hint = if (noKeyboard) tr("Teclado indisponível", "Keyboard unavailable", "Teclado no disponible") else null
                SettingRow(tr("Nome", "Name", "Nombre"), progress.name, hint) {
                    sfx.play(Sound.TICK)
                    askName()
                }
            }
            item {
                // tap cycles: Automatic → Português → English → Español; the screen is rebuilt in the new language
                SettingRow(tr("Idioma", "Language", "Idioma"), I18n.label(progress.language, systemLocale), tr("Toca pra trocar", "Tap to change", "Toca para cambiar")) {
                    sfx.play(Sound.SELECT)
                    onLanguage(I18n.next(progress.language))
                }
            }
            item {
                SettingRow(Field.WEIGHT.title, if (profile.weight > 0f) "${Health.num(profile.weight)} kg" else setText()) {
                    sfx.play(Sound.TICK)
                    open(Routes.adjust(Field.WEIGHT))
                }
            }
            item {
                SettingRow(Field.HEIGHT.title, if (profile.height > 0) "${profile.height} cm" else setText()) {
                    sfx.play(Sound.TICK)
                    open(Routes.adjust(Field.HEIGHT))
                }
            }
            item {
                SettingRow(Field.AGE.title, if (profile.age > 0) "${profile.age} ${Field.AGE.unit}" else setText()) {
                    sfx.play(Sound.TICK)
                    open(Routes.adjust(Field.AGE))
                }
            }
            item {
                // tap toggles; every change goes to the history
                SettingRow(tr("Sexo", "Sex", "Sexo"), profile.sex?.label ?: setText(), tr("Toca pra trocar", "Tap to change", "Toca para cambiar")) {
                    sfx.play(Sound.SELECT)
                    profile.saveSex(if (profile.sex == Sex.MALE) Sex.FEMALE else Sex.MALE)
                }
            }
            item {
                val value = when (progress.injured.size) {
                    0 -> tr("Nenhuma", "None", "Ninguna")
                    1 -> progress.injured.first().label
                    else -> "${progress.injured.size}"
                }
                SettingRow(tr("Lesões", "Injuries", "Lesiones"), value, tr("Braço ou perna que não pode forçar", "Arm or leg that must rest", "Brazo o pierna que no puede forzar")) {
                    sfx.play(Sound.TICK)
                    open(Routes.INJURIES)
                }
            }
            item { BmiCard(profile) }
            item {
                GtaButton(tr("Evolução", "Progress", "Evolución"), Modifier.padding(horizontal = 18.dp), height = 34.dp, highlight = SETTINGS_COLOR) {
                    sfx.play(Sound.SELECT)
                    open(Routes.HISTORY)
                }
            }
        }
    }
}

private const val NAME_KEY = "name"

/** Injury mode: tap a limb to mark or clear it. Exercises that load a marked limb count as done until it is cleared. */
@Composable
fun InjuryScreen(progress: Progress, sfx: Sfx) {
    BlackBackground {
        ScreenList(center = 1, spacing = 5) {
            item { UiText(tr("Lesões", "Injuries", "Lesiones"), 16.sp, Gta.Fail, weight = FontWeight.Bold, align = TextAlign.Center) }
            item {
                val covered = Catalog.all.count { progress.relief(it.id) != null }
                val text = if (progress.injured.isEmpty()) {
                    tr("Toca no que está machucado", "Tap what is hurt", "Toca lo que está lastimado")
                } else {
                    tr("$covered exercícios contam como feitos", "$covered exercises count as done", "$covered ejercicios cuentan como hechos")
                }
                UiText(text, 12.sp, Gta.Gray, Modifier.fillMaxWidth().padding(horizontal = 16.dp), FontWeight.Medium, TextAlign.Center)
            }
            Limb.entries.forEach { limb ->
                item {
                    val hurt = limb in progress.injured
                    GtaCard(selected = hurt, onClick = {
                        sfx.play(Sound.SELECT)
                        sfx.vibrateShort()
                        progress.toggleInjury(limb)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            UiText(limb.label, 13.sp, Gta.White, Modifier.weight(1f), lines = 1)
                            UiText(if (hurt) tr("Machucado", "Injured", "Lastimado") else "OK", 12.sp, if (hurt) Gta.Fail else Gta.Healthy, weight = FontWeight.Bold, lines = 1)
                        }
                    }
                }
            }
            item {
                UiText(
                    tr(
                        "O que força o membro marcado já conta na missão. Dá pra fazer mesmo assim. Desmarca quando sarar.",
                        "Whatever loads a marked limb already counts for the mission. You can still do it. Clear it when it heals.",
                        "Lo que fuerza el miembro marcado ya cuenta en la misión. Puedes hacerlo igual. Desmárcalo cuando sane.",
                    ),
                    11.sp, Gta.Gray.copy(alpha = 0.75f), Modifier.fillMaxWidth().padding(horizontal = 14.dp), FontWeight.Medium, TextAlign.Center, 5,
                )
            }
        }
    }
}

@Composable
private fun SettingRow(name: String, value: String, hint: String? = null, onClick: () -> Unit) {
    GtaCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            UiText(name, 12.sp, Gta.Gray, Modifier.weight(1f), FontWeight.Medium, lines = 1)
            UiText(value, 14.sp, Gta.White, weight = FontWeight.Bold, lines = 1)
        }
        if (hint != null) {
            UiText(hint, 10.sp, Gta.Gray.copy(alpha = 0.7f), weight = FontWeight.Medium, lines = 1)
        }
    }
}

private fun bmiLabel() = tr("IMC", "BMI", "IMC")

@Composable
private fun BmiCard(profile: Profile) {
    val bmi = profile.bmi
    GtaCard {
        UiText(bmiLabel(), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        if (bmi == null) {
            UiText(tr("Informa peso e altura", "Set weight and height", "Indica peso y altura"), 13.sp, Gta.White, weight = FontWeight.Medium, lines = 2)

            return@GtaCard
        }
        Row(verticalAlignment = Alignment.Bottom) {
            UiText(Health.num(bmi), 24.sp, bmiColor(bmi), weight = FontWeight.ExtraBold, lines = 1)
            Spacer(Modifier.width(6.dp))
            UiText(Health.bmiClass(bmi), 12.sp, Gta.White, Modifier.padding(bottom = 4.dp), FontWeight.SemiBold, lines = 1)
        }
        val fat = Health.bodyFat(bmi, profile.age, profile.sex)
        if (fat != null) {
            UiText(tr("Gordura estimada", "Estimated body fat", "Grasa estimada") + " ${Health.num(fat)}%", 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        } else {
            UiText(tr("Idade e sexo dão a gordura estimada", "Age and sex give the estimated body fat", "Edad y sexo dan la grasa estimada"), 10.sp, Gta.Gray.copy(alpha = 0.7f), weight = FontWeight.Medium, lines = 2)
        }
    }
}

private fun bmiColor(bmi: Float): Color = when {
    bmi < 18.5f -> Gta.Running
    bmi < 25f -> Gta.Healthy
    bmi < 30f -> Gta.BarbellColor
    else -> Gta.Fail
}

/** Adjusts a number with buttons and the crown/bezel; only saves (and goes to the history) on Save. */
@Composable
fun AdjustScreen(profile: Profile, field: Field, sfx: Sfx, onBack: () -> Unit) {
    var value by remember { mutableFloatStateOf(field.current(profile).takeIf { it > 0f } ?: field.default) }
    var spin by remember { mutableFloatStateOf(0f) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun change(d: Float) {
        val updated = ((value + d).coerceIn(field.min, field.max) * 10f).roundToInt() / 10f
        if (updated != value) {
            value = updated
            sfx.play(Sound.TICK, 0.5f)
        }
    }

    BlackBackground {
        Column(
            Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { e ->
                    // every ~40 px of rotation = the field's smallest step
                    spin += e.verticalScrollPixels
                    val step = field.steps.minOf { abs(it) }
                    while (abs(spin) >= 40f) {
                        change(if (spin > 0) step else -step)
                        spin -= if (spin > 0) 40f else -40f
                    }
                    true
                }
                .focusRequester(focus)
                .focusable()
                .padding(top = 26.dp, bottom = 22.dp, start = 18.dp, end = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            UiText(field.title, 14.sp, SETTINGS_COLOR, weight = FontWeight.Bold, lines = 1)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    UiText(Health.num(value, field.decimals), 34.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                    Spacer(Modifier.width(4.dp))
                    UiText(field.unit, 13.sp, Gta.Gray, Modifier.padding(bottom = 6.dp), FontWeight.Bold, lines = 1)
                }
                // live BMI while adjusting weight or height
                val bmi = when (field) {
                    Field.WEIGHT -> Health.bmi(value, profile.height)
                    Field.HEIGHT -> Health.bmi(profile.weight, value.roundToInt())
                    Field.AGE -> null
                }
                if (bmi != null) {
                    UiText("${bmiLabel()} ${Health.num(bmi)} · ${Health.bmiClass(bmi)}", 11.sp, bmiColor(bmi), weight = FontWeight.SemiBold, lines = 1)
                } else {
                    UiText(tr("Gira a coroa ou usa os botões", "Turn the crown or use the buttons", "Gira la corona o usa los botones"), 10.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                field.steps.forEach { p ->
                    Box(Modifier.width(42.dp)) {
                        val text = (if (p > 0) "+" else "−") + Health.num(abs(p), if (abs(p) < 1f) 1 else 0)
                        GtaButton(text, height = 30.dp) { change(p) }
                    }
                }
            }
            Box(Modifier.width(110.dp)) {
                GtaButton(tr("Salvar", "Save", "Guardar"), height = 32.dp, highlight = SETTINGS_COLOR) {
                    sfx.play(Sound.SELECT)
                    sfx.vibrateShort()
                    when (field) {
                        Field.WEIGHT -> profile.saveWeight(value)
                        Field.HEIGHT -> profile.saveHeight(value.roundToInt())
                        Field.AGE -> profile.saveAge(value.roundToInt())
                    }
                    onBack()
                }
            }
        }
    }
}

/** Date of a history entry: day/month in Portuguese and Spanish, month/day in English. */
private fun date(at: Long): String {
    val pattern = if (I18n.current == Language.EN) "MM/dd HH:mm" else "dd/MM HH:mm"

    return Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern))
}

/** Text of a history entry, with the weight difference from the previous entry. */
fun describe(e: Entry, previous: Float?): String = when (e.field) {
    "weight" -> {
        val v = e.value.toFloatOrNull() ?: 0f
        val diff = previous?.let { v - it }
        val change = if (diff != null && abs(diff) >= 0.05f) " (${if (diff > 0) "+" else "−"}${Health.num(abs(diff))})" else ""
        "${Field.WEIGHT.title} ${Health.num(v)} kg$change"
    }

    "height" -> "${Field.HEIGHT.title} ${e.value} cm"
    "age" -> "${Field.AGE.title} ${e.value} ${Field.AGE.unit}"
    "sex" -> tr("Sexo", "Sex", "Sexo") + " " + (Sex.entries.firstOrNull { it.name == e.value }?.label ?: e.value)
    "name" -> tr("Nome", "Name", "Nombre") + " " + e.value
    else -> "${e.field} ${e.value}"
}

/** Progress: weight chart over time and the history of every change, newest first. */
@Composable
fun HistoryScreen(profile: Profile) {
    val weights = History.series(profile.history, "weight")
    BlackBackground {
        ScreenList(center = 1, spacing = 5) {
            item { UiText(tr("Evolução", "Progress", "Evolución"), 16.sp, SETTINGS_COLOR, weight = FontWeight.Bold, align = TextAlign.Center) }
            item {
                GtaCard {
                    if (weights.isEmpty()) {
                        UiText(tr("Salva o peso pra começar o gráfico", "Save your weight to start the chart", "Guarda tu peso para empezar el gráfico"), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 2)

                        return@GtaCard
                    }
                    val last = weights.last().second
                    val diff = last - weights.first().second
                    Row(verticalAlignment = Alignment.Bottom) {
                        UiText("${Health.num(last)} kg", 18.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                        Spacer(Modifier.width(6.dp))
                        if (weights.size > 1) {
                            val sign = if (diff > 0) "+" else if (diff < 0) "−" else ""
                            val since = date(weights.first().first).take(5)
                            UiText(
                                sign + tr("${Health.num(abs(diff))} kg desde $since", "${Health.num(abs(diff))} kg since $since", "${Health.num(abs(diff))} kg desde $since"),
                                10.sp,
                                Gta.Gray,
                                Modifier.padding(bottom = 3.dp),
                                FontWeight.Medium,
                                lines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    WeightChart(weights.map { it.second }, Modifier.fillMaxWidth().height(56.dp))
                    profile.bmi?.let { bmi ->
                        UiText("${bmiLabel()} ${Health.num(bmi)} · ${Health.bmiClass(bmi)}", 11.sp, bmiColor(bmi), weight = FontWeight.SemiBold, lines = 1)
                    }
                }
            }
            if (profile.history.isNotEmpty()) {
                item { UiText(tr("Histórico", "History", "Historial"), 12.sp, Gta.Gray, Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), FontWeight.Medium) }
            }
            // the previous of each weight is computed in time order, shown newest to oldest
            val rows = mutableListOf<Pair<Entry, String>>()
            var prevWeight: Float? = null
            profile.history.forEach { e ->
                rows += e to describe(e, if (e.field == "weight") prevWeight else null)
                if (e.field == "weight") {
                    prevWeight = e.value.toFloatOrNull()
                }
            }
            rows.asReversed().forEach { (e, text) ->
                item {
                    GtaCard {
                        UiText(text, 13.sp, Gta.White, weight = FontWeight.SemiBold, lines = 1)
                        UiText(date(e.at), 10.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightChart(values: List<Float>, modifier: Modifier) {
    Canvas(modifier) {
        val min = values.min()
        val max = values.max()
        val range = (max - min).coerceAtLeast(1f)
        fun point(i: Int): Offset {
            val x = if (values.size == 1) size.width / 2 else size.width * i / (values.size - 1)
            val y = size.height * (1f - (values[i] - min) / range) * 0.8f + size.height * 0.1f

            return Offset(x, y)
        }
        drawLine(Gta.DarkGray, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        val path = Path()
        values.indices.forEach { i ->
            val p = point(i)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, SETTINGS_COLOR, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        values.indices.forEach { i -> drawCircle(Color.White, 2.5.dp.toPx(), point(i)) }
    }
}
