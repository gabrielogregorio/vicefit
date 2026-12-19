package app.vicefit

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Live counting state, read by the screen. */
class RepReading {
    var reps by mutableIntStateOf(0)
    var charge by mutableFloatStateOf(0f)
    var calibrated by mutableStateOf(false)
    var noSensor by mutableStateOf(false)

    /** Last ~3 s of the normalized signal (-1..1), for the chart. */
    val wave = FloatArray(150)
    var head by mutableIntStateOf(0)
}

/** Folder (inside the app's external files) where each set is saved as CSV. */
const val SENSOR_DIR = "sensors"

/** CSV header of a recorded set: raw sensors, the signal the counter used and the live count. */
const val CSV_HEADER = "t,ax,ay,az,gx,gy,gz,signal,reps\n"

/**
 * Turns on accelerometer + gravity while the set is on screen and counts the repetitions. Saves the raw data as CSV (Android/data/app.vicefit/files/sensors) to tune the thresholds with real movement.
 */
@Composable
fun rememberRepCounter(ex: Exercise, set: Int, delayMs: Long = 0L, onRep: (Int) -> Unit): RepReading {
    val ctx = LocalContext.current
    val reading = remember(ex.id, set) { RepReading() }
    val det = ex.detection ?: return reading

    DisposableEffect(ex.id, set) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val grav = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val counter = RepCounter(det, calibration = 2.6f)
        val g = floatArrayOf(0f, 9.81f, 0f)
        var hasGrav = false
        var tStart = -1L
        val csv = StringBuilder(CSV_HEADER)
        val scale = when (det) {
            is Detection.Vertical -> 1f / (det.minimum * 4f)
            is Detection.Angle -> 1f / det.high
            is Detection.Impact -> 1f / (det.minimum * 3f)
            is Detection.Jump -> 1f / 12f
        }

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
                // time relative to the start of the set: a Float with seconds since boot loses precision
                if (tStart < 0L) {
                    tStart = e.timestamp
                }
                val t = (e.timestamp - tStart) / 1e9f
                val counted = counter.sample(t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2])
                reading.calibrated = counter.calibrated
                reading.charge = counter.charge
                val norm = when (det) {
                    is Detection.Vertical -> counter.signal * scale
                    is Detection.Angle -> counter.signal * scale * 2f - 1f
                    is Detection.Impact -> counter.signal * scale * 2f - 1f
                    is Detection.Jump -> counter.signal * scale
                }
                reading.wave[reading.head % reading.wave.size] = norm.coerceIn(-1f, 1f)
                reading.head += 1
                if (csv.length < 600_000) {
                    csv.append("%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d\n".format(
                        java.util.Locale.US,
                        t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2], counter.signal, counter.reps,
                    ))
                }
                if (counted) {
                    reading.reps = counter.reps
                    onRep(counter.reps)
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
            // only starts after the person had time to get into position: calibration takes the end of the countdown
            handler.postDelayed(start, delayMs)
        }

        onDispose {
            handler.removeCallbacks(start)
            sm.unregisterListener(listener)
            val name = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) +
                "-${ex.id}-s${set + 1}-r${reading.reps}.csv"
            saveCsv(ctx, name, csv.toString())
        }
    }

    return reading
}

/** Writes the set in the app's external folder (adb pulls it without a debuggable build), off the main thread. */
fun saveCsv(ctx: Context, name: String, data: String) {
    Thread {
        runCatching {
            val dir = (ctx.getExternalFilesDir(SENSOR_DIR) ?: File(ctx.filesDir, SENSOR_DIR)).apply { mkdirs() }
            File(dir, name).writeText(data)
        }
    }.start()
}
