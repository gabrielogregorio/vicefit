package app.vicefit

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
internal fun FocusSet(progress: Progress, ex: Exercise, focus: Focus, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    when (focus) {
        Focus.Aim, Focus.Balance -> SteadySet(ex, focus, level, color, n, total, sfx, onDone)
        Focus.Reflex -> ReflexSet(progress, ex, level, color, n, total, sfx, onDone)
        Focus.Breathing -> BreathingSet(ex, level, color, n, total, sfx, onDone)
        Focus.BreathHold -> BreathHoldSet(progress, ex, level, color, n, total, sfx, onDone)
    }
}

@Composable
private fun Header(ex: Exercise, level: Int, color: Color, n: Int, total: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        UiText(setLabel(n + 1, total), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
        UiText(ex.name(level), 12.sp, color, Modifier.padding(horizontal = 40.dp), align = TextAlign.Center, lines = 1)
    }
}

@Composable
private fun FinishButton(sfx: Sfx, onDone: () -> Unit) {
    Box(Modifier.width(86.dp)) {
        GtaButton(finishText(), height = 28.dp) {
            sfx.play(Sound.SELECT)
            onDone()
        }
    }
}

private fun newRecordText() = tr("NOVO RECORDE", "NEW RECORD", "NUEVO RÉCORD")

private fun recordText(value: String) = tr("Recorde $value", "Record $value", "Récord $value")

// ---------------------------------------------------------------- steady aim / balance

/** Live stability state, read by the screen. */
class FocusReading {
    var dx by mutableFloatStateOf(0f)
    var dy by mutableFloatStateOf(0f)
    var stable by mutableStateOf(false)
    var calibrated by mutableStateOf(false)
    var noSensor by mutableStateOf(false)

    /** Seconds inside (goes into the CSV name in place of the reps; -nN = level, which sets the tolerance). */
    var seconds = 0
}

/** Like rememberRepCounter: turns on accelerometer + gravity and saves the raw data as CSV (signal = deviation in degrees). */
@Composable
private fun rememberStability(ex: Exercise, set: Int, level: Int, toleranceDeg: Float, toleranceAccel: Float, delayMs: Long): FocusReading {
    val ctx = LocalContext.current
    val reading = remember(ex.id, set) { FocusReading() }

    DisposableEffect(ex.id, set) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val grav = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val stability = Stability(toleranceDeg, toleranceAccel)
        val g = floatArrayOf(0f, 9.81f, 0f)
        var hasGrav = false
        var tStart = -1L
        val csv = StringBuilder(CSV_HEADER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.sensor.type == Sensor.TYPE_GRAVITY) {
                    g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2]
                    hasGrav = true

                    return
                }
                if (!hasGrav) {
                    return
                }
                if (tStart < 0L) {
                    tStart = e.timestamp
                }
                val t = (e.timestamp - tStart) / 1e9f
                stability.sample(t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2])
                reading.calibrated = stability.calibrated
                reading.stable = stability.stable
                reading.dx = stability.dx
                reading.dy = stability.dy
                if (csv.length < 900_000) {
                    csv.append("%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d\n".format(
                        java.util.Locale.US,
                        t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2], stability.deviation, if (stability.stable) 1 else 0,
                    ))
                }
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val start = Runnable {
            sm.registerListener(listener, grav, SensorManager.SENSOR_DELAY_GAME)
            sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        }
        if (accel == null || grav == null) {
            reading.noSensor = true
        } else {
            handler.postDelayed(start, delayMs)
        }

        onDispose {
            handler.removeCallbacks(start)
            sm.unregisterListener(listener)
            val name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) +
                "-${ex.id}-s${set + 1}-n$level-r${reading.seconds}.csv"
            saveCsv(ctx, name, csv.toString())
        }
    }

    return reading
}

@Composable
private fun SteadySet(ex: Exercise, focus: Focus, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    val aim = focus == Focus.Aim
    val target = ex.target(level)
    val tol = if (aim) FocusRules.aimTolerance(level) else FocusRules.balanceTolerance(level)
    val accel = if (aim) FocusRules.AIM_ACCEL else FocusRules.BALANCE_ACCEL
    // the sensor starts 1.5 s before the end of the countdown: the reference is the pose of the last seconds
    val reading = rememberStability(ex, n, level, tol, accel, delayMs = START_COUNTDOWN * 1000L - 1500L)
    var countdown by remember(n) { mutableIntStateOf(START_COUNTDOWN) }
    var inside by remember(n) { mutableFloatStateOf(0f) }
    var finished by remember(n) { mutableStateOf(false) }

    LaunchedEffect(n) {
        while (countdown > 0) {
            sfx.play(if (countdown <= 3) Sound.BEEP else Sound.TICK)
            delay(1000)
            countdown -= 1
        }
        sfx.play(Sound.GO)
        sfx.vibrateShort()
        var wasOk = true
        var lastWarning = 0L
        while (!finished && inside < target) {
            delay(100)
            val ok = reading.stable || reading.noSensor
            if (ok) {
                inside += 0.1f
                reading.seconds = inside.toInt()
            }
            // left the crosshair: beep + vibration (at most 1 per second), came back: tick
            val now = System.currentTimeMillis()
            if (wasOk && !ok && now - lastWarning > 1000) {
                sfx.play(Sound.BEEP)
                sfx.vibrateShort()
                lastWarning = now
            } else if (!wasOk && ok) {
                sfx.play(Sound.TICK, 0.6f)
            }
            wasOk = ok
        }
        if (!finished) {
            finished = true
            sfx.play(Sound.GO)
            sfx.vibrateStrong()
            onDone()
        }
    }

    EdgeRing(inside / target, color)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Header(ex, level, color, n, total)
        val out = countdown == 0 && !reading.stable && !reading.noSensor
        Box(contentAlignment = Alignment.Center) {
            Crosshair(reading.dx / tol, reading.dy / tol, if (out) Gta.Fail else color, Modifier.size(104.dp))
            if (countdown > 0) {
                UiText("$countdown", 30.sp, Gta.White, weight = FontWeight.ExtraBold, align = TextAlign.Center, lines = 1)
            }
        }
        when {
            reading.noSensor -> UiText(noSensorText(), 12.sp, Gta.Gray, lines = 1)
            countdown > 0 -> UiText(countdownHint(countdown), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
            out -> {
                val warning = if (aim) tr("FORA DA MIRA", "OFF TARGET", "FUERA DE MIRA") else tr("SAIU DO EIXO", "OFF BALANCE", "FUERA DE EJE")
                UiText(warning, 13.sp, Gta.Fail, weight = FontWeight.ExtraBold, lines = 1)
            }

            else -> UiText("${inside.toInt()} / $target s", 20.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
        }
        FinishButton(sfx) {
            if (!finished) {
                finished = true
                onDone()
            }
        }
    }
}

/** Game crosshair: tolerance circle, cross and the dot. [x]/[y] in tolerance units (1 = edge). */
@Composable
private fun Crosshair(x: Float, y: Float, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.3f
        val stroke = 2.dp.toPx()
        drawCircle(color.copy(alpha = 0.12f), r, c)
        drawCircle(color, r, c, style = Stroke(stroke))
        val arm = size.minDimension * 0.48f
        drawLine(Gta.Divider, Offset(c.x - arm, c.y), Offset(c.x - r * 0.4f, c.y), stroke, StrokeCap.Round)
        drawLine(Gta.Divider, Offset(c.x + r * 0.4f, c.y), Offset(c.x + arm, c.y), stroke, StrokeCap.Round)
        drawLine(Gta.Divider, Offset(c.x, c.y - arm), Offset(c.x, c.y - r * 0.4f), stroke, StrokeCap.Round)
        drawLine(Gta.Divider, Offset(c.x, c.y + r * 0.4f), Offset(c.x, c.y + arm), stroke, StrokeCap.Round)
        // dot capped at 1.6x the radius so it never leaves the screen
        var px = x * r
        var py = y * r
        val d = hypot(px, py)
        if (d > r * 1.6f) {
            px *= r * 1.6f / d
            py *= r * 1.6f / d
        }
        val p = Offset(c.x + px, c.y + py)
        drawCircle(Color.White.copy(alpha = 0.25f), stroke * 3.5f, p)
        drawCircle(Color.White, stroke * 1.8f, p)
    }
}

// ---------------------------------------------------------------- reflex

private enum class ReflexState { READY, WAIT, TARGET, DECOY, RESULT, END }

@Composable
private fun ReflexSet(progress: Progress, ex: Exercise, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    val target = ex.target(level)
    val window = FocusRules.reflexWindow(level)
    val taps = remember(n) { Channel<Long>(Channel.CONFLATED) }
    var state by remember(n) { mutableStateOf(ReflexState.READY) }
    var hits by remember(n) { mutableIntStateOf(0) }
    var message by remember(n) { mutableStateOf("") }
    var messageColor by remember(n) { mutableStateOf(Gta.White) }
    var average by remember(n) { mutableIntStateOf(0) }
    var newRecord by remember(n) { mutableStateOf(false) }
    var finished by remember(n) { mutableStateOf(false) }

    fun drain() {
        while (taps.tryReceive().isSuccess) {
            // drops stale taps
        }
    }

    LaunchedEffect(n) {
        val rnd = Random(System.nanoTime())
        val times = mutableListOf<Long>()
        for (i in 3 downTo 1) {
            message = "$i"
            sfx.play(Sound.BEEP)
            delay(1000)
        }
        while (!finished && hits < target) {
            state = ReflexState.WAIT
            message = ""
            drain()
            val early = withTimeoutOrNull(FocusRules.wait(rnd)) { taps.receive() }
            if (early != null) {
                state = ReflexState.RESULT
                message = tr("Queimou a largada", "False start", "Salida en falso")
                messageColor = Gta.Fail
                sfx.play(Sound.BEEP)
                sfx.vibrateShort()
                delay(900)
                continue
            }
            val decoy = FocusRules.isDecoy(level, rnd)
            state = if (decoy) ReflexState.DECOY else ReflexState.TARGET
            drain()
            // when the target hit the screen (same clock as the tap's System.nanoTime)
            val shown = withFrameNanos { it }
            val reacted = withTimeoutOrNull(window) { taps.receive() }
            state = ReflexState.RESULT
            when {
                decoy && reacted != null -> {
                    message = tr("Era isca", "It was a decoy", "Era un señuelo")
                    messageColor = Gta.Fail
                    sfx.play(Sound.BEEP)
                    sfx.vibrateShort()
                }

                decoy -> {
                    message = tr("Segurou a isca", "Decoy dodged", "Señuelo esquivado")
                    messageColor = color
                    sfx.play(Sound.TICK)
                }

                reacted == null -> {
                    message = tr("Lento", "Too slow", "Lento")
                    messageColor = Gta.Fail
                    sfx.play(Sound.BEEP)
                }

                else -> {
                    val ms = ((reacted - shown) / 1_000_000L).coerceAtLeast(0L)
                    times += ms
                    hits += 1
                    average = times.average().roundToInt()
                    message = "$ms ms"
                    messageColor = Gta.White
                    sfx.play(Sound.TICK)
                    sfx.vibrateShort()
                }
            }
            delay(700)
        }
        if (finished) {
            return@LaunchedEffect
        }
        state = ReflexState.END
        newRecord = average > 0 && progress.saveRecord("reflex", average, lowerIsBetter = true)
        sfx.play(if (newRecord) Sound.LEVEL_UP else Sound.GO)
        sfx.vibrateStrong()
        delay(2200)
        finished = true
        onDone()
    }

    EdgeRing(hits / target.toFloat(), color)
    Column(
        Modifier
            .fillMaxSize()
            // a tap counts when the finger touches, not when it lifts: that is what measures reaction
            .pointerInput(n) { detectTapGestures(onPress = { taps.trySend(System.nanoTime()) }) }
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Header(ex, level, color, n, total)
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            when (state) {
                ReflexState.TARGET -> Target(Gta.Focus, Modifier.size(104.dp))
                ReflexState.DECOY -> Target(Gta.Fail, Modifier.size(104.dp))
                ReflexState.END -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UiText(tr("Média", "Average", "Promedio"), 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    UiText("$average ms", 26.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                    if (newRecord) {
                        UiText(newRecordText(), 12.sp, color, weight = FontWeight.ExtraBold, lines = 1)
                    } else if (progress.record("reflex") > 0) {
                        UiText(recordText("${progress.record("reflex")} ms"), 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    }
                }

                else -> {
                    GtaIcon(Icon.CROSSHAIR, Gta.Divider, diameter = 64.dp)
                    UiText(message, if (state == ReflexState.READY) 30.sp else 15.sp, messageColor, weight = FontWeight.ExtraBold, align = TextAlign.Center, lines = 2)
                }
            }
        }
        UiText(
            if (state == ReflexState.WAIT) tr("Aguarda...", "Wait...", "Espera...") else "$hits / $target" + if (average > 0) " · $average ms" else "",
            13.sp,
            Gta.Gray,
            weight = FontWeight.Bold,
            lines = 1,
        )
        FinishButton(sfx) {
            if (!finished) {
                finished = true
                onDone()
            }
        }
    }
}

@Composable
private fun Target(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(color.copy(alpha = 0.25f), r, c)
        drawCircle(color, r * 0.72f, c)
        drawCircle(Gta.Black, r * 0.46f, c)
        drawCircle(color, r * 0.22f, c)
    }
}

// ---------------------------------------------------------------- box breathing

@Composable
private fun BreathingSet(ex: Exercise, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    val cycles = ex.target(level)
    val sec = FocusRules.phaseSeconds(level)
    var t by remember(n) { mutableFloatStateOf(-3f) }
    var finished by remember(n) { mutableStateOf(false) }

    LaunchedEffect(n) {
        for (i in 3 downTo 1) {
            sfx.play(Sound.TICK)
            delay(1000)
            t += 1f
        }
        t = 0f
        var prevPhase = -1
        val start = System.nanoTime()
        while (!finished && FocusRules.completedCycles(t, sec) < cycles) {
            t = (System.nanoTime() - start) / 1e9f
            val (p, _) = FocusRules.phase(t, sec)
            if (p != prevPhase) {
                // phase change: vibrates (works with eyes closed)
                sfx.vibrateShort()
                sfx.play(Sound.TICK, 0.5f)
                prevPhase = p
            }
            delay(50)
        }
        if (!finished) {
            finished = true
            sfx.play(Sound.GO)
            sfx.vibrateStrong()
            onDone()
        }
    }

    val started = t >= 0f
    val (phase, frac) = if (started) FocusRules.phase(t, sec) else (0 to 0f)
    val done = if (started) FocusRules.completedCycles(t, sec) else 0
    EdgeRing((if (started) t / (4f * sec) else 0f) / cycles, color)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Header(ex, level, color, n, total)
        Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            val radius = if (started) FocusRules.breathRadius(phase, frac) else 0.35f
            Canvas(Modifier.size(110.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                val rMax = size.minDimension / 2
                drawCircle(Gta.DarkGray, rMax, c, style = Stroke(1.5.dp.toPx()))
                drawCircle(color.copy(alpha = 0.18f), rMax * radius, c)
                drawCircle(color, rMax * radius, c, style = Stroke(2.5.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (started) {
                    UiText(FocusRules.phaseName(phase), 15.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                    UiText("${ceil(sec - frac * sec).toInt()}", 22.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                } else {
                    UiText(tr("Prepara", "Get ready", "Prepárate"), 13.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    UiText("${(-t).toInt()}", 26.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                }
            }
        }
        val cycle = (done + 1).coerceAtMost(cycles)
        UiText(tr("Ciclo $cycle / $cycles", "Cycle $cycle / $cycles", "Ciclo $cycle / $cycles"), 13.sp, Gta.Gray, weight = FontWeight.Bold, lines = 1)
        FinishButton(sfx) {
            if (!finished) {
                finished = true
                onDone()
            }
        }
    }
}

// ---------------------------------------------------------------- breath hold

private enum class HoldStep { PREP, HOLD, END }

@Composable
private fun BreathHoldSet(progress: Progress, ex: Exercise, level: Int, color: Color, n: Int, total: Int, sfx: Sfx, onDone: () -> Unit) {
    val target = ex.target(level)
    val phaseS = FocusRules.BREATH_HOLD_PHASE_S
    var step by remember(n) { mutableStateOf(HoldStep.PREP) }
    var tPrep by remember(n) { mutableFloatStateOf(0f) }
    var held by remember(n) { mutableFloatStateOf(0f) }
    var released by remember(n) { mutableStateOf(false) }
    var skipPrep by remember(n) { mutableStateOf(false) }
    var newRecord by remember(n) { mutableStateOf(false) }
    var finished by remember(n) { mutableStateOf(false) }
    val prepTotal = FocusRules.BREATH_HOLD_BREATHS * 2 * phaseS

    LaunchedEffect(n) {
        // 3 guided breaths: in 4 s, out 4 s
        val start = System.nanoTime()
        var prevPhase = -1
        while (!skipPrep && tPrep < prepTotal) {
            tPrep = (System.nanoTime() - start) / 1e9f
            val p = (tPrep / phaseS).toInt()
            if (p != prevPhase) {
                sfx.vibrateShort()
                prevPhase = p
            }
            delay(50)
        }
        step = HoldStep.HOLD
        sfx.play(Sound.GO)
        sfx.vibrateShort()
        val t0 = System.nanoTime()
        while (!released && !finished && held < target) {
            delay(100)
            held = (System.nanoTime() - t0) / 1e9f
        }
        if (finished) {
            return@LaunchedEffect
        }
        // hit the target: tells you to breathe, never go past the goal
        step = HoldStep.END
        newRecord = progress.saveRecord("breath_hold", held.toInt())
        sfx.play(if (newRecord) Sound.LEVEL_UP else Sound.GO)
        sfx.vibrateStrong()
        delay(2500)
        finished = true
        onDone()
    }

    EdgeRing(if (step == HoldStep.PREP) 0f else (held / target).coerceAtMost(1f), color)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(n) {
                detectTapGestures(onTap = {
                    if (step == HoldStep.HOLD) {
                        released = true
                    }
                })
            }
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Header(ex, level, color, n, total)
        Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            when (step) {
                HoldStep.PREP -> {
                    val cycle = tPrep / (2 * phaseS)
                    val inCycle = (tPrep % (2 * phaseS)) / phaseS
                    val breathingIn = inCycle < 1f
                    val radius = if (breathingIn) 0.35f + 0.65f * inCycle else 1f - 0.65f * (inCycle - 1f)
                    Canvas(Modifier.size(110.dp)) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val rMax = size.minDimension / 2
                        drawCircle(color.copy(alpha = 0.18f), rMax * radius, c)
                        drawCircle(color, rMax * radius, c, style = Stroke(2.5.dp.toPx()))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        UiText(FocusRules.phaseName(if (breathingIn) 0 else 2), 15.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                        val breaths = FocusRules.BREATH_HOLD_BREATHS
                        UiText("${(cycle.toInt() + 1).coerceAtMost(breaths)} / $breaths", 12.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    }
                }

                HoldStep.HOLD -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    UiText(tr("PRENDE", "HOLD", "AGUANTA"), 13.sp, color, weight = FontWeight.ExtraBold, lines = 1)
                    UiText("${held.toInt()} s", 32.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                    UiText(tr("meta $target s", "goal $target s", "meta $target s"), 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                }

                HoldStep.END -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val title = if (held >= target) tr("Solta o ar", "Breathe out", "Suelta el aire") else tr("Segurou", "You held", "Aguantaste")
                    UiText(title, 13.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    UiText("${held.toInt()} s", 30.sp, Gta.White, weight = FontWeight.ExtraBold, lines = 1)
                    if (newRecord) {
                        UiText(newRecordText(), 12.sp, color, weight = FontWeight.ExtraBold, lines = 1)
                    } else {
                        UiText(recordText("${progress.record("breath_hold")} s"), 11.sp, Gta.Gray, weight = FontWeight.Medium, lines = 1)
                    }
                }
            }
        }
        UiText(
            when (step) {
                HoldStep.PREP -> tr("Respira fundo", "Breathe deeply", "Respira hondo")
                HoldStep.HOLD -> tr("Toca quando soltar", "Tap when you let go", "Toca al soltar")
                HoldStep.END -> ""
            },
            12.sp,
            Gta.Gray,
            weight = FontWeight.Medium,
            lines = 1,
        )
        Box(Modifier.width(86.dp)) {
            when (step) {
                HoldStep.PREP -> GtaButton(tr("Pular", "Skip", "Saltar"), height = 28.dp) {
                    sfx.play(Sound.TICK)
                    skipPrep = true
                }

                HoldStep.HOLD -> GtaButton(tr("Soltei", "Released", "Solté"), height = 28.dp, highlight = color) {
                    released = true
                }

                HoldStep.END -> Unit
            }
        }
    }
}
