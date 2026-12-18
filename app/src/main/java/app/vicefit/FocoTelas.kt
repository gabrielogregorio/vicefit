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
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

@Composable
internal fun SerieFoco(prog: Progresso, ex: Exercicio, foco: Foco, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    when (foco) {
        Foco.Mira, Foco.Equilibrio -> SerieEstavel(ex, foco, nivel, cor, n, total, sfx, aoFeito)
        Foco.Reflexo -> SerieReflexo(prog, ex, nivel, cor, n, total, sfx, aoFeito)
        Foco.Respiracao -> SerieRespiracao(ex, nivel, cor, n, total, sfx, aoFeito)
        Foco.Folego -> SerieFolego(prog, ex, nivel, cor, n, total, sfx, aoFeito)
    }
}

@Composable
private fun Cabecalho(ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Ui("Série ${n + 1}/$total", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        Ui(ex.nome(nivel), 12.sp, cor, Modifier.padding(horizontal = 40.dp), alinhar = TextAlign.Center, linhas = 1)
    }
}

@Composable
private fun BotaoTerminar(sfx: Sfx, aoFeito: () -> Unit) {
    Box(Modifier.width(86.dp)) {
        BotaoGta("Terminar", altura = 28.dp) {
            sfx.tocar(Som.SELECT)
            aoFeito()
        }
    }
}

// ---------------------------------------------------------------- mira firme / equilibrio

/** Estado ao vivo da estabilidade, lido pela tela. */
class LeituraFoco {
    var dx by mutableFloatStateOf(0f)
    var dy by mutableFloatStateOf(0f)
    var estavel by mutableStateOf(false)
    var calibrado by mutableStateOf(false)
    var semSensor by mutableStateOf(false)

    /** Segundos dentro (vai pro nome do CSV no lugar das reps; -nN = nivel, que define a tolerancia). */
    var segundos = 0
}

/** Igual ao rememberContagem: liga acelerometro + gravidade e grava o bruto em CSV (sinal = desvio em graus). */
@Composable
private fun rememberEstabilidade(ex: Exercicio, serie: Int, nivel: Int, tolGraus: Float, tolAcel: Float, atrasoMs: Long): LeituraFoco {
    val ctx = LocalContext.current
    val leitura = remember(ex.id, serie) { LeituraFoco() }

    DisposableEffect(ex.id, serie) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val acel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val grav = sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val est = Estabilidade(tolGraus, tolAcel)
        val g = floatArrayOf(0f, 9.81f, 0f)
        var temGrav = false
        var tInicio = -1L
        val csv = StringBuilder("t,ax,ay,az,gx,gy,gz,sinal,reps\n")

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
                if (tInicio < 0L) {
                    tInicio = e.timestamp
                }
                val t = (e.timestamp - tInicio) / 1e9f
                est.amostra(t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2])
                leitura.calibrado = est.calibrado
                leitura.estavel = est.estavel
                leitura.dx = est.dx
                leitura.dy = est.dy
                if (csv.length < 900_000) {
                    csv.append("%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d\n".format(
                        java.util.Locale.US,
                        t, e.values[0], e.values[1], e.values[2], g[0], g[1], g[2], est.desvio, if (est.estavel) 1 else 0,
                    ))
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
            handler.postDelayed(ligar, atrasoMs)
        }

        onDispose {
            handler.removeCallbacks(ligar)
            sm.unregisterListener(ouvinte)
            val nome = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) +
                "-${ex.id}-s${serie + 1}-n$nivel-r${leitura.segundos}.csv"
            val dados = csv.toString()
            Thread {
                runCatching {
                    val dir = (ctx.getExternalFilesDir("sensores") ?: File(ctx.filesDir, "sensores")).apply { mkdirs() }
                    File(dir, nome).writeText(dados)
                }
            }.start()
        }
    }

    return leitura
}

@Composable
private fun SerieEstavel(ex: Exercicio, foco: Foco, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    val mira = foco == Foco.Mira
    val alvo = ex.alvo(nivel)
    val tol = if (mira) FocoRegras.tolMira(nivel) else FocoRegras.tolEquilibrio(nivel)
    val acel = if (mira) FocoRegras.ACEL_MIRA else FocoRegras.ACEL_EQUILIBRIO
    // sensor liga 1,5 s antes do fim da contagem: a referencia e a pose dos ultimos segundos
    val leitura = rememberEstabilidade(ex, n, nivel, tol, acel, atrasoMs = CONTAGEM_INICIAL * 1000L - 1500L)
    var contagem by remember(n) { mutableIntStateOf(CONTAGEM_INICIAL) }
    var dentro by remember(n) { mutableFloatStateOf(0f) }
    var fim by remember(n) { mutableStateOf(false) }

    LaunchedEffect(n) {
        while (contagem > 0) {
            sfx.tocar(if (contagem <= 3) Som.BEEP else Som.TICK)
            delay(1000)
            contagem -= 1
        }
        sfx.tocar(Som.GO)
        sfx.vibrarCurto()
        var antes = true
        var ultimoAviso = 0L
        while (!fim && dentro < alvo) {
            delay(100)
            val ok = leitura.estavel || leitura.semSensor
            if (ok) {
                dentro += 0.1f
                leitura.segundos = dentro.toInt()
            }
            // saiu da mira: bipe + vibracao (no maximo 1 por segundo), voltou: tique
            val agora = System.currentTimeMillis()
            if (antes && !ok && agora - ultimoAviso > 1000) {
                sfx.tocar(Som.BEEP)
                sfx.vibrarCurto()
                ultimoAviso = agora
            } else if (!antes && ok) {
                sfx.tocar(Som.TICK, 0.6f)
            }
            antes = ok
        }
        if (!fim) {
            fim = true
            sfx.tocar(Som.GO)
            sfx.vibrarForte()
            aoFeito()
        }
    }

    AnelBorda(dentro / alvo, cor)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Cabecalho(ex, nivel, cor, n, total)
        val fora = contagem == 0 && !leitura.estavel && !leitura.semSensor
        Box(contentAlignment = Alignment.Center) {
            Mira(leitura.dx / tol, leitura.dy / tol, if (fora) Gta.Falha else cor, Modifier.size(104.dp))
            if (contagem > 0) {
                Ui("$contagem", 30.sp, Gta.Branco, peso = FontWeight.ExtraBold, alinhar = TextAlign.Center, linhas = 1)
            }
        }
        when {
            leitura.semSensor -> Ui("Sensor indisponível", 12.sp, Gta.Cinza, linhas = 1)
            contagem > 0 -> Ui(if (contagem > 3) "Se posiciona" else "Fica parado", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
            fora -> Ui(if (mira) "FORA DA MIRA" else "SAIU DO EIXO", 13.sp, Gta.Falha, peso = FontWeight.ExtraBold, linhas = 1)
            else -> Ui("${dentro.toInt()} / $alvo s", 20.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
        }
        BotaoTerminar(sfx) {
            if (!fim) {
                fim = true
                aoFeito()
            }
        }
    }
}

/** Mira do jogo: circulo da tolerancia, cruz e o ponto. [x]/[y] em unidades de tolerancia (1 = borda). */
@Composable
private fun Mira(x: Float, y: Float, cor: Color, modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.3f
        val traco = 2.dp.toPx()
        drawCircle(cor.copy(alpha = 0.12f), r, c)
        drawCircle(cor, r, c, style = Stroke(traco))
        val braco = size.minDimension * 0.48f
        drawLine(Gta.Divisor, Offset(c.x - braco, c.y), Offset(c.x - r * 0.4f, c.y), traco, StrokeCap.Round)
        drawLine(Gta.Divisor, Offset(c.x + r * 0.4f, c.y), Offset(c.x + braco, c.y), traco, StrokeCap.Round)
        drawLine(Gta.Divisor, Offset(c.x, c.y - braco), Offset(c.x, c.y - r * 0.4f), traco, StrokeCap.Round)
        drawLine(Gta.Divisor, Offset(c.x, c.y + r * 0.4f), Offset(c.x, c.y + braco), traco, StrokeCap.Round)
        // ponto limitado a 1,6x o raio pra nao sumir da tela
        var px = x * r
        var py = y * r
        val d = hypot(px, py)
        if (d > r * 1.6f) {
            px *= r * 1.6f / d
            py *= r * 1.6f / d
        }
        val p = Offset(c.x + px, c.y + py)
        drawCircle(Color.White.copy(alpha = 0.25f), traco * 3.5f, p)
        drawCircle(Color.White, traco * 1.8f, p)
    }
}

// ---------------------------------------------------------------- reflexo

private enum class EstadoReflexo { PREPARA, ESPERA, ALVO, ISCA, RESULTADO, FIM }

@Composable
private fun SerieReflexo(prog: Progresso, ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    val alvo = ex.alvo(nivel)
    val janela = FocoRegras.janelaReflexo(nivel)
    val toque = remember(n) { Channel<Long>(Channel.CONFLATED) }
    var estado by remember(n) { mutableStateOf(EstadoReflexo.PREPARA) }
    var acertos by remember(n) { mutableIntStateOf(0) }
    var aviso by remember(n) { mutableStateOf("") }
    var avisoCor by remember(n) { mutableStateOf(Gta.Branco) }
    var media by remember(n) { mutableIntStateOf(0) }
    var recorde by remember(n) { mutableStateOf(false) }
    var fim by remember(n) { mutableStateOf(false) }

    fun limpar() {
        while (toque.tryReceive().isSuccess) {
            // descarta toque velho
        }
    }

    LaunchedEffect(n) {
        val rnd = Random(System.nanoTime())
        val tempos = mutableListOf<Long>()
        for (i in 3 downTo 1) {
            aviso = "$i"
            sfx.tocar(Som.BEEP)
            delay(1000)
        }
        while (!fim && acertos < alvo) {
            estado = EstadoReflexo.ESPERA
            aviso = ""
            limpar()
            val cedo = withTimeoutOrNull(FocoRegras.espera(rnd)) { toque.receive() }
            if (cedo != null) {
                estado = EstadoReflexo.RESULTADO
                aviso = "Queimou a largada"
                avisoCor = Gta.Falha
                sfx.tocar(Som.BEEP)
                sfx.vibrarCurto()
                delay(900)
                continue
            }
            val isca = FocoRegras.ehIsca(nivel, rnd)
            estado = if (isca) EstadoReflexo.ISCA else EstadoReflexo.ALVO
            limpar()
            // hora em que o alvo foi pro ar (mesmo relogio do System.nanoTime do toque)
            val apareceu = withFrameNanos { it }
            val reagiu = withTimeoutOrNull(janela) { toque.receive() }
            estado = EstadoReflexo.RESULTADO
            when {
                isca && reagiu != null -> {
                    aviso = "Era isca"
                    avisoCor = Gta.Falha
                    sfx.tocar(Som.BEEP)
                    sfx.vibrarCurto()
                }

                isca -> {
                    aviso = "Segurou a isca"
                    avisoCor = cor
                    sfx.tocar(Som.TICK)
                }

                reagiu == null -> {
                    aviso = "Lento"
                    avisoCor = Gta.Falha
                    sfx.tocar(Som.BEEP)
                }

                else -> {
                    val ms = ((reagiu - apareceu) / 1_000_000L).coerceAtLeast(0L)
                    tempos += ms
                    acertos += 1
                    media = tempos.average().roundToInt()
                    aviso = "$ms ms"
                    avisoCor = Gta.Branco
                    sfx.tocar(Som.TICK)
                    sfx.vibrarCurto()
                }
            }
            delay(700)
        }
        if (fim) {
            return@LaunchedEffect
        }
        estado = EstadoReflexo.FIM
        recorde = media > 0 && prog.registrarRecorde("reflexo", media, menorMelhor = true)
        sfx.tocar(if (recorde) Som.NIVEL else Som.GO)
        sfx.vibrarForte()
        delay(2200)
        fim = true
        aoFeito()
    }

    AnelBorda(acertos / alvo.toFloat(), cor)
    Column(
        Modifier
            .fillMaxSize()
            // toque vale no "dedo encostou", nao no soltar: e o que mede reacao
            .pointerInput(n) { detectTapGestures(onPress = { toque.trySend(System.nanoTime()) }) }
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Cabecalho(ex, nivel, cor, n, total)
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            when (estado) {
                EstadoReflexo.ALVO -> Alvo(Gta.Foco, Modifier.size(104.dp))
                EstadoReflexo.ISCA -> Alvo(Gta.Falha, Modifier.size(104.dp))
                EstadoReflexo.FIM -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ui("Média", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    Ui("$media ms", 26.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                    if (recorde) {
                        Ui("NOVO RECORDE", 12.sp, cor, peso = FontWeight.ExtraBold, linhas = 1)
                    } else if (prog.recorde("reflexo") > 0) {
                        Ui("Recorde ${prog.recorde("reflexo")} ms", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    }
                }

                else -> {
                    IconeGta(Icone.MIRA, Gta.Divisor, tamanho = 64.dp)
                    Ui(aviso, if (estado == EstadoReflexo.PREPARA) 30.sp else 15.sp, avisoCor, peso = FontWeight.ExtraBold, alinhar = TextAlign.Center, linhas = 2)
                }
            }
        }
        Ui(
            if (estado == EstadoReflexo.ESPERA) "Aguarda..." else "$acertos / $alvo" + if (media > 0) " · $media ms" else "",
            13.sp,
            Gta.Cinza,
            peso = FontWeight.Bold,
            linhas = 1,
        )
        BotaoTerminar(sfx) {
            if (!fim) {
                fim = true
                aoFeito()
            }
        }
    }
}

@Composable
private fun Alvo(cor: Color, modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(cor.copy(alpha = 0.25f), r, c)
        drawCircle(cor, r * 0.72f, c)
        drawCircle(Gta.Preto, r * 0.46f, c)
        drawCircle(cor, r * 0.22f, c)
    }
}

// ---------------------------------------------------------------- respiracao caixa

@Composable
private fun SerieRespiracao(ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    val ciclos = ex.alvo(nivel)
    val seg = FocoRegras.segundosFase(nivel)
    var t by remember(n) { mutableFloatStateOf(-3f) }
    var fim by remember(n) { mutableStateOf(false) }

    LaunchedEffect(n) {
        for (i in 3 downTo 1) {
            sfx.tocar(Som.TICK)
            delay(1000)
            t += 1f
        }
        t = 0f
        var faseAnt = -1
        val inicio = System.nanoTime()
        while (!fim && FocoRegras.ciclosCompletos(t, seg) < ciclos) {
            t = (System.nanoTime() - inicio) / 1e9f
            val (f, _) = FocoRegras.fase(t, seg)
            if (f != faseAnt) {
                // troca de fase: vibra (da pra fazer de olho fechado)
                sfx.vibrarCurto()
                sfx.tocar(Som.TICK, 0.5f)
                faseAnt = f
            }
            delay(50)
        }
        if (!fim) {
            fim = true
            sfx.tocar(Som.GO)
            sfx.vibrarForte()
            aoFeito()
        }
    }

    val comecou = t >= 0f
    val (fase, frac) = if (comecou) FocoRegras.fase(t, seg) else (0 to 0f)
    val feitos = if (comecou) FocoRegras.ciclosCompletos(t, seg) else 0
    AnelBorda((if (comecou) t / (4f * seg) else 0f) / ciclos, cor)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Cabecalho(ex, nivel, cor, n, total)
        Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            val raio = if (comecou) FocoRegras.raioRespiracao(fase, frac) else 0.35f
            Canvas(Modifier.size(110.dp)) {
                val c = Offset(size.width / 2, size.height / 2)
                val rMax = size.minDimension / 2
                drawCircle(Gta.CinzaEscuro, rMax, c, style = Stroke(1.5.dp.toPx()))
                drawCircle(cor.copy(alpha = 0.18f), rMax * raio, c)
                drawCircle(cor, rMax * raio, c, style = Stroke(2.5.dp.toPx()))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (comecou) {
                    Ui(FocoRegras.FASES[fase], 15.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                    Ui("${ceil(seg - frac * seg).toInt()}", 22.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                } else {
                    Ui("Prepara", 13.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    Ui("${(-t).toInt()}", 26.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                }
            }
        }
        Ui("Ciclo ${(feitos + 1).coerceAtMost(ciclos)} / $ciclos", 13.sp, Gta.Cinza, peso = FontWeight.Bold, linhas = 1)
        BotaoTerminar(sfx) {
            if (!fim) {
                fim = true
                aoFeito()
            }
        }
    }
}

// ---------------------------------------------------------------- folego

private enum class EtapaFolego { PREPARO, PRENDE, FIM }

@Composable
private fun SerieFolego(prog: Progresso, ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    val alvo = ex.alvo(nivel)
    val faseS = FocoRegras.FASE_FOLEGO_S
    var etapa by remember(n) { mutableStateOf(EtapaFolego.PREPARO) }
    var tPrep by remember(n) { mutableFloatStateOf(0f) }
    var preso by remember(n) { mutableFloatStateOf(0f) }
    var soltou by remember(n) { mutableStateOf(false) }
    var pularPreparo by remember(n) { mutableStateOf(false) }
    var recorde by remember(n) { mutableStateOf(false) }
    var fim by remember(n) { mutableStateOf(false) }
    val preparoTotal = FocoRegras.RESPIRACOES_FOLEGO * 2 * faseS

    LaunchedEffect(n) {
        // 3 respiracoes guiadas: inspira 4 s, solta 4 s
        val inicio = System.nanoTime()
        var faseAnt = -1
        while (!pularPreparo && tPrep < preparoTotal) {
            tPrep = (System.nanoTime() - inicio) / 1e9f
            val f = (tPrep / faseS).toInt()
            if (f != faseAnt) {
                sfx.vibrarCurto()
                faseAnt = f
            }
            delay(50)
        }
        etapa = EtapaFolego.PRENDE
        sfx.tocar(Som.GO)
        sfx.vibrarCurto()
        val t0 = System.nanoTime()
        while (!soltou && !fim && preso < alvo) {
            delay(100)
            preso = (System.nanoTime() - t0) / 1e9f
        }
        if (fim) {
            return@LaunchedEffect
        }
        // bateu a meta: manda soltar, nada de passar do alvo
        etapa = EtapaFolego.FIM
        recorde = prog.registrarRecorde("folego", preso.toInt())
        sfx.tocar(if (recorde) Som.NIVEL else Som.GO)
        sfx.vibrarForte()
        delay(2500)
        fim = true
        aoFeito()
    }

    AnelBorda(if (etapa == EtapaFolego.PREPARO) 0f else (preso / alvo).coerceAtMost(1f), cor)
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(n) {
                detectTapGestures(onTap = {
                    if (etapa == EtapaFolego.PRENDE) {
                        soltou = true
                    }
                })
            }
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Cabecalho(ex, nivel, cor, n, total)
        Box(Modifier.size(110.dp), contentAlignment = Alignment.Center) {
            when (etapa) {
                EtapaFolego.PREPARO -> {
                    val ciclo = tPrep / (2 * faseS)
                    val dentroCiclo = (tPrep % (2 * faseS)) / faseS
                    val inspira = dentroCiclo < 1f
                    val raio = if (inspira) 0.35f + 0.65f * dentroCiclo else 1f - 0.65f * (dentroCiclo - 1f)
                    Canvas(Modifier.size(110.dp)) {
                        val c = Offset(size.width / 2, size.height / 2)
                        val rMax = size.minDimension / 2
                        drawCircle(cor.copy(alpha = 0.18f), rMax * raio, c)
                        drawCircle(cor, rMax * raio, c, style = Stroke(2.5.dp.toPx()))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Ui(if (inspira) "Inspira" else "Solta", 15.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                        Ui("${(ciclo.toInt() + 1).coerceAtMost(FocoRegras.RESPIRACOES_FOLEGO)} / ${FocoRegras.RESPIRACOES_FOLEGO}", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    }
                }

                EtapaFolego.PRENDE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ui("PRENDE", 13.sp, cor, peso = FontWeight.ExtraBold, linhas = 1)
                    Ui("${preso.toInt()} s", 32.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                    Ui("meta $alvo s", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                }

                EtapaFolego.FIM -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Ui(if (preso >= alvo) "Solta o ar" else "Segurou", 13.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    Ui("${preso.toInt()} s", 30.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                    if (recorde) {
                        Ui("NOVO RECORDE", 12.sp, cor, peso = FontWeight.ExtraBold, linhas = 1)
                    } else {
                        Ui("Recorde ${prog.recorde("folego")} s", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    }
                }
            }
        }
        Ui(
            when (etapa) {
                EtapaFolego.PREPARO -> "Respira fundo"
                EtapaFolego.PRENDE -> "Toca quando soltar"
                EtapaFolego.FIM -> ""
            },
            12.sp,
            Gta.Cinza,
            peso = FontWeight.Medium,
            linhas = 1,
        )
        Box(Modifier.width(86.dp)) {
            when (etapa) {
                EtapaFolego.PREPARO -> BotaoGta("Pular", altura = 28.dp) {
                    sfx.tocar(Som.TICK)
                    pularPreparo = true
                }

                EtapaFolego.PRENDE -> BotaoGta("Soltei", altura = 28.dp, destaque = cor) {
                    soltou = true
                }

                EtapaFolego.FIM -> Unit
            }
        }
    }
}
