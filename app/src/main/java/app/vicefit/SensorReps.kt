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

/** Estado ao vivo da contagem, lido pela tela. */
class LeituraReps {
    var reps by mutableIntStateOf(0)
    var carga by mutableFloatStateOf(0f)
    var calibrado by mutableStateOf(false)
    var semSensor by mutableStateOf(false)

    /** Ultimos ~3 s do sinal normalizado (-1..1), pro grafico. */
    val onda = FloatArray(150)
    var cabeca by mutableIntStateOf(0)
}

/**
 * Liga acelerometro + gravidade enquanto a serie esta na tela e conta as repeticoes. Grava o bruto em CSV (Android/data/app.vicefit/files/sensores) pra calibrar os limiares com movimento real.
 */
@Composable
fun rememberContagem(ex: Exercicio, serie: Int, atrasoMs: Long = 0L, aoRep: (Int) -> Unit): LeituraReps {
    val ctx = LocalContext.current
    val leitura = remember(ex.id, serie) { LeituraReps() }
    val det = ex.deteccao ?: return leitura

    DisposableEffect(ex.id, serie) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val grav = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val contador = ContadorReps(det, calibracao = 2.6f)
        val g = floatArrayOf(0f, 9.81f, 0f)
        var temGrav = false
        var tInicio = -1L
        val csv = StringBuilder("t,ax,ay,az,gx,gy,gz,sinal,reps\n")
        val escala = when (det) {
            is Deteccao.Vertical -> 1f / (det.minimo * 4f)
            is Deteccao.Angulo -> 1f / det.alto
            is Deteccao.Impacto -> 1f / (det.minimo * 3f)
            is Deteccao.Salto -> 1f / 12f
        }

        val ouvinte = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.sensor.type == Sensor.TYPE_GRAVITY) {
                    g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2]
                    temGrav = true

                    return
                }
                if (!temGrav) {
                    return
                }
                // tempo relativo ao inicio da serie: Float com segundos desde o boot perde precisao
                if (tInicio < 0L) {
                    tInicio = e.timestamp
                }
                val t = (e.timestamp - tInicio) / 1e9f
                val contou = contador.amostra(t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2])
                leitura.calibrado = contador.calibrado
                leitura.carga = contador.carga
                val norm = when (det) {
                    is Deteccao.Vertical -> contador.sinal * escala
                    is Deteccao.Angulo -> contador.sinal * escala * 2f - 1f
                    is Deteccao.Impacto -> contador.sinal * escala * 2f - 1f
                    is Deteccao.Salto -> contador.sinal * escala
                }
                leitura.onda[leitura.cabeca % leitura.onda.size] = norm.coerceIn(-1f, 1f)
                leitura.cabeca += 1
                if (csv.length < 600_000) {
                    csv.append("%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d\n".format(
                        java.util.Locale.US,
                        t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2], contador.sinal, contador.reps,
                    ))
                }
                if (contou) {
                    leitura.reps = contador.reps
                    aoRep(contador.reps)
                }
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val ligar = Runnable {
            sm.registerListener(ouvinte, grav, SensorManager.SENSOR_DELAY_GAME)
            sm.registerListener(ouvinte, acel, SensorManager.SENSOR_DELAY_GAME)
        }
        if (acel == null || grav == null) {
            leitura.semSensor = true
        } else {
            // so liga depois de a pessoa ter tempo de entrar na posicao: a calibracao pega o fim da contagem
            handler.postDelayed(ligar, atrasoMs)
        }

        onDispose {
            handler.removeCallbacks(ligar)
            sm.unregisterListener(ouvinte)
            val nome = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) +
                "-${ex.id}-s${serie + 1}-r${leitura.reps}.csv"
            val dados = csv.toString()
            Thread {
                runCatching {
                    // pasta externa do app: o adb puxa sem precisar de build debuggable
                    val dir = (ctx.getExternalFilesDir("sensores") ?: File(ctx.filesDir, "sensores"))
                        .apply { mkdirs() }
                    File(dir, nome).writeText(dados)
                }
            }.start()
        }
    }

    return leitura
}
