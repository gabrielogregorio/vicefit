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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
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

private fun formaFisica(nivel: Int) = when {
    nivel <= 5 -> "Começando"
    nivel <= 12 -> "Em forma"
    nivel <= 22 -> "Definido"
    else -> "Sarado"
}

private fun fracaoDiaRestante(): Float {
    val agora = LocalTime.now().toSecondOfDay()

    return 1f - agora / 86400f
}

@Composable
private fun Lista(
    centro: Int = 0,
    espaco: Int = 6,
    lateral: Int = 10,
    content: ScalingLazyListScope.() -> Unit,
) {
    val estado = rememberScalingLazyListState(initialCenterItemIndex = centro)
    ScalingLazyColumn(
        Modifier.fillMaxSize(),
        state = estado,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(espaco.dp),
        contentPadding = PaddingValues(horizontal = lateral.dp, vertical = 26.dp),
        content = content,
    )
}

// ---------------------------------------------------------------- home do celular

private data class App(val rota: String, val nome: String, val icone: Icone, val fundo: Brush)

@Composable
fun TelaHome(prog: Progresso, sfx: Sfx, abrir: (String) -> Unit) {
    val apps = remember {
        listOf(
            App("fitness", "Fitness", Icone.CORACAO, Brush.linearGradient(listOf(Color(0xFFFFC43D), Color(0xFFF26B3A)))),
            App("objetivos", "Objetivos", Icone.ESTRELA, Brush.linearGradient(listOf(Color(0xFF39B6E8), Color(0xFF1667B8)))),
            App("status", "Status", Icone.PESSOA, Brush.linearGradient(listOf(Color(0xFF8E5BD8), Color(0xFF3A2B8C)))),
        )
    }
    var foco by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val hora = remember { LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) }
    LaunchedEffect(Unit) { prog.atualizarDia() }
    val pendentes = prog.objetivos.size - prog.objetivosFeitos()

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { desenharWallpaper() }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = 22.dp, start = 26.dp, end = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Ui(hora, 20.sp, Color.White, peso = FontWeight.Medium, alinhar = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xE61A1B22))
                    .clickable { abrir(if (pendentes > 0) "fitness" else "status") }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Flor(Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Ui("Lembretes", 15.sp, Color.White, peso = FontWeight.Bold)
                }
                val txt = when {
                    prog.missaoCumpridaHoje() -> "Missão do dia cumprida"
                    pendentes == 1 -> "1 objetivo pra hoje"
                    else -> "$pendentes objetivos pra hoje"
                }
                Ui(txt, 12.sp, Color(0xFFDADAE2), peso = FontWeight.Medium, linhas = 1)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                apps.forEachIndexed { i, app ->
                    Box(Modifier.size(48.dp)) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(app.fundo)
                                .then(if (foco == i) Modifier.border(2.dp, Color.White, CircleShape) else Modifier)
                                .clickable {
                                    foco = i
                                    sfx.tocar(Som.TICK)
                                    scope.launch {
                                        delay(140)
                                        abrir(app.rota)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (app.icone == Icone.CORACAO) {
                                Box(
                                    Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .border(2.dp, Color.White, RoundedCornerShape(6.dp)),
                                    contentAlignment = Alignment.Center,
                                ) { IconeGta(Icone.CORACAO, Color.White, tamanho = 12.dp) }
                            } else {
                                IconeGta(app.icone, Color.White, tamanho = 22.dp)
                            }
                        }
                        if (app.rota == "fitness" && pendentes > 0 && !prog.missaoCumpridaHoje()) {
                            Box(
                                Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(Gta.Ponto)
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
                Ui(apps[foco].nome, 13.sp, Color.White, peso = FontWeight.SemiBold, linhas = 1)
            }
        }
    }
}

/** Flor colorida do card de lembretes. */
@Composable
private fun Flor(modifier: Modifier) {
    val cores = listOf(Color(0xFFFF6FA8), Color(0xFFFFB34D), Color(0xFF6FE0C8), Color(0xFF6FA8FF), Color(0xFFB98CFF), Color(0xFFFF8C6F))
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2
        drawCircle(Color.White, r, c)
        cores.forEachIndexed { i, cor ->
            val a = Math.toRadians((i * 60 - 90).toDouble())
            drawCircle(cor, r * 0.3f, c + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.48f))
        }
        drawCircle(Color.White, r * 0.22f, c)
    }
}

// ---------------------------------------------------------------- app Fitness

@Composable
fun TelaFitness(prog: Progresso, sfx: Sfx, abrirCategoria: (Categoria) -> Unit, abrirObjetivos: () -> Unit) {
    LaunchedEffect(Unit) { prog.atualizarDia() }
    val nivel = prog.nivel
    FundoPreto {
        Lista {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        NomeEditavel(prog, 15.sp, menu = false)
                        Ui(if (prog.missaoCumpridaHoje()) "Treinado" else "Saudável", 12.sp, Gta.Saudavel, peso = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF8A7768), Color(0xFF3B302B))))
                            .border(1.5.dp, Gta.Divisor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Ui(prog.nome.first().uppercase(), 13.sp, Color.White, peso = FontWeight.Bold) }
                }
            }
            item { Ui("Fitness", 12.sp, Gta.Cinza, Modifier.fillMaxWidth().padding(start = 8.dp), peso = FontWeight.Medium) }
            item {
                val total = prog.objetivos.size
                val feitos = prog.objetivosFeitos()
                CardGta(selecionado = true, onClick = {
                    sfx.tocar(Som.TICK)
                    abrirObjetivos()
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Ui("Missão do dia", 14.sp, Gta.MenuRosa)
                            Ui("Nível $nivel · $feitos/$total", 13.sp, Gta.Cinza, peso = FontWeight.Medium)
                        }
                        Anel(if (total == 0) 0f else feitos / total.toFloat(), Gta.MenuRosa, Icone.ESTRELA)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (prog.missaoCumpridaHoje()) {
                        CardInterno(Gta.Cinza) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Ui("Treino concluído.\nDescanse e recupere.", 12.sp, Gta.Branco, Modifier.weight(1f), FontWeight.Medium)
                                IconeGta(Icone.RELOGIO, Gta.Branco)
                            }
                        }
                    } else {
                        CardInterno(Gta.MenuRosa) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Ui("Janela de treino", 12.sp, Gta.Forca, Modifier.weight(1f), FontWeight.Medium)
                                IconeGta(Icone.AMPULHETA, Gta.Forca, tamanho = 12.dp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Barra(fracaoDiaRestante(), Gta.Forca)
                        }
                    }
                }
            }
            Categoria.entries.forEach { cat ->
                item {
                    val cor = Gta.cor(cat)
                    val lista = Catalogo.daCategoria(cat)
                    val feitos = prog.feitosNaCategoria(cat)
                    CardGta(onClick = {
                        sfx.tocar(Som.TICK)
                        abrirCategoria(cat)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Ui(cat.nome, 14.sp, cor)
                                Ui("Nível $nivel", 13.sp, Gta.Cinza, peso = FontWeight.Medium)
                                Ui("$feitos de ${lista.size} hoje", 11.sp, Gta.Cinza.copy(alpha = 0.7f), peso = FontWeight.Medium)
                            }
                            val icone = when (cat) {
                                Categoria.FORCA -> Icone.CORACAO
                                Categoria.CARDIO -> Icone.RAIO
                                Categoria.CORE -> Icone.OLHO
                                Categoria.BARRA -> Icone.HALTER
                                Categoria.CORRIDA -> Icone.PESSOA
                                Categoria.FOCO -> Icone.MIRA
                            }
                            Anel(feitos / lista.size.toFloat(), cor, icone)
                        }
                    }
                }
            }
            item { Ui("Corpo e constância", 12.sp, Gta.Cinza, Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), peso = FontWeight.Medium) }
            item {
                CardGta {
                    Ui(formaFisica(nivel), 14.sp, Gta.Branco, peso = FontWeight.ExtraBold)
                    Ui("Sequência - ${prog.sequencia} ${if (prog.sequencia == 1) "dia" else "dias"}", 13.sp, Gta.Branco, peso = FontWeight.Medium)
                    Ui("Melhor - ${prog.melhorSequencia} dias", 13.sp, Gta.Branco, peso = FontWeight.Medium)
                    Ui("Ritmo - ${Progressao.ritmo(nivel).lowercase().replaceFirstChar { it.uppercase() }}", 13.sp, Gta.Branco, peso = FontWeight.Medium)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- lista da categoria

@Composable
fun TelaCategoria(prog: Progresso, sfx: Sfx, cat: Categoria, abrirExercicio: (String) -> Unit) {
    val cor = Gta.cor(cat)
    val n = prog.nivel
    FundoPreto {
        Lista(centro = 1) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Ui(cat.nome, 16.sp, cor, peso = FontWeight.Bold, alinhar = TextAlign.Center)
                    Ui("Nível $n · ${Progressao.series(n)} séries", 12.sp, Gta.Cinza, peso = FontWeight.Medium, alinhar = TextAlign.Center)
                }
            }
            Catalogo.daCategoria(cat).forEach { ex ->
                item {
                    LinhaExercicio(ex, n, cor, ex.id in prog.feitosHoje, ex.id in prog.objetivos) {
                        sfx.tocar(Som.TICK)
                        abrirExercicio(ex.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun LinhaExercicio(ex: Exercicio, nivel: Int, cor: Color, feito: Boolean, objetivo: Boolean, onClick: () -> Unit) {
    CardGta(selecionado = objetivo && !feito, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Boneco(ex.anim, ex.halter, Modifier.size(34.dp), rodando = false, cor = cor, barra = ex.barra)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Ui(ex.nome(nivel), 13.sp, Gta.Branco, peso = FontWeight.SemiBold)
                Ui("${Progressao.series(nivel)} × ${ex.alvoTexto(nivel)}", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
            }
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                when {
                    feito -> {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(cor), contentAlignment = Alignment.Center) {
                            IconeGta(Icone.CHECK, Color(0xFF0B0B0D), tamanho = 12.dp)
                        }
                    }

                    objetivo -> IconeGta(Icone.ESTRELA, Gta.MenuRosa, tamanho = 15.dp)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- objetivos

@Composable
fun TelaObjetivos(prog: Progresso, sfx: Sfx) {
    FundoPreto {
        Lista(centro = 1, espaco = 5) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Ui("Objetivos", 16.sp, Gta.MenuRosa, peso = FontWeight.Bold, alinhar = TextAlign.Center)
                    Ui("${prog.objetivos.size} na missão do dia", 12.sp, Gta.Cinza, peso = FontWeight.Medium, alinhar = TextAlign.Center)
                }
            }
            Catalogo.todos.forEach { ex ->
                item {
                    val marcado = ex.id in prog.objetivos
                    val cor = Gta.cor(ex.cat)
                    CardGta(selecionado = marcado, onClick = {
                        sfx.tocar(Som.SELECT)
                        sfx.vibrarCurto()
                        prog.alternarObjetivo(ex.id)
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Ui(ex.nome(prog.nivel), 13.sp, Gta.Branco)
                                Ui(ex.cat.curto, 11.sp, cor, peso = FontWeight.Medium, linhas = 1)
                            }
                            IconeGta(Icone.ESTRELA, if (marcado) Gta.MenuRosa else Gta.Divisor, tamanho = 16.dp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- fazer um exercicio

private sealed interface Etapa {
    data object Pronto : Etapa
    data class Serie(val n: Int) : Etapa
    data class Descanso(val proxima: Int, val total: Int) : Etapa
    data object Concluido : Etapa
}

@Composable
fun TelaExercicio(prog: Progresso, sfx: Sfx, id: String, aoMissao: (Resultado) -> Unit, aoVoltar: () -> Unit) {
    val ex = Catalogo.porId(id)
    val cor = Gta.cor(ex.cat)
    val nivel = prog.nivel
    val series = Progressao.series(nivel)
    // foco cansa a cabeca, nao o musculo: descanso curto
    val descanso = if (ex.cat == Categoria.FOCO) 30 else Progressao.descanso(nivel)
    var etapa by remember { mutableStateOf<Etapa>(Etapa.Pronto) }
    val ctx = LocalContext.current
    DisposableEffect(Unit) {
        val w = (ctx as Activity).window
        w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    fun serieFeita(n: Int) {
        if (n + 1 < series) {
            etapa = Etapa.Descanso(n + 1, descanso)

            return
        }
        val res = prog.marcarFeito(id)
        if (res != null) {
            aoMissao(res)
        } else {
            etapa = Etapa.Concluido
        }
    }

    FundoPreto {
        when (val e = etapa) {
            Etapa.Pronto -> Lista(centro = 0, espaco = 5, lateral = 14) {
                item { Boneco(ex.anim, ex.halter, Modifier.size(96.dp), cor = cor, barra = ex.barra) }
                item { Ui(ex.nome(nivel), 16.sp, cor, peso = FontWeight.Bold, alinhar = TextAlign.Center) }
                item {
                    Ui(
                        "$series séries × ${ex.alvoTexto(nivel)}\ndescanso $descanso s",
                        12.sp,
                        Gta.Cinza,
                        peso = FontWeight.Medium,
                        alinhar = TextAlign.Center,
                    )
                }
                if (ex.id in prog.feitosHoje) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconeGta(Icone.CHECK, cor, tamanho = 12.dp)
                            Spacer(Modifier.width(4.dp))
                            Ui("Feito hoje", 12.sp, cor, linhas = 1)
                        }
                    }
                }
                item {
                    BotaoGta("Começar", Modifier.padding(horizontal = 10.dp), destaque = cor) {
                        sfx.tocar(Som.GO)
                        sfx.vibrarCurto()
                        etapa = Etapa.Serie(0)
                    }
                }
                item {
                    val marcado = ex.id in prog.objetivos
                    BotaoGta(if (marcado) "★ Objetivo" else "☆ Marcar objetivo", Modifier.padding(horizontal = 16.dp), altura = 34.dp) {
                        sfx.tocar(Som.SELECT)
                        prog.alternarObjetivo(ex.id)
                    }
                }
                item { CardGta { Ui(ex.faixa(nivel).nota, 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 4) } }
                val prox = ex.faixas.firstOrNull { it.nivel > nivel }
                if (prox != null) {
                    item { Ui("Nível ${prox.nivel}: vira ${prox.nome}", 11.sp, Gta.Cinza.copy(alpha = 0.75f), peso = FontWeight.Medium, alinhar = TextAlign.Center) }
                }
            }

            is Etapa.Serie -> SerieAtiva(prog, ex, nivel, cor, e.n, series, sfx) { serieFeita(e.n) }
            is Etapa.Descanso -> Descanso(e, cor, series, sfx) { etapa = Etapa.Serie(e.proxima) }
            Etapa.Concluido -> Concluido(prog, cor, sfx, aoVoltar)
        }
    }
}

/** Contorno fino da tela com as series feitas e o tracinho branco na ponta. */
@Composable
internal fun AnelBorda(fracao: Float, cor: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val traco = 4.dp.toPx()
        val tl = Offset(traco, traco)
        val sz = Size(size.width - traco * 2, size.height - traco * 2)
        drawArc(Color(0xFF17171B), 0f, 360f, false, tl, sz, style = Stroke(traco))
        if (fracao > 0f) {
            val ang = 360f * fracao
            drawArc(cor.copy(alpha = 0.8f), -90f, ang, false, tl, sz, style = Stroke(traco))
            val a = Math.toRadians((-90f + ang).toDouble())
            val c = Offset(size.width / 2, size.height / 2)
            val r = sz.width / 2
            val d = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color.White, c + d * (r - traco), c + d * (r + traco * 0.8f), traco * 0.7f, StrokeCap.Round)
        }
    }
}

@Composable
private fun SerieAtiva(prog: Progresso, ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    if (ex.foco != null) {
        SerieFoco(prog, ex, ex.foco, nivel, cor, n, total, sfx, aoFeito)

        return
    }
    if (ex.tipo == Tipo.REPS && ex.deteccao != null) {
        SerieSensor(ex, nivel, cor, n, total, sfx, aoFeito)

        return
    }
    var restante by remember(n) { mutableIntStateOf(ex.alvo(nivel)) }
    var pausado by remember(n) { mutableStateOf(false) }
    if (ex.tipo == Tipo.TEMPO) {
        LaunchedEffect(n, pausado) {
            while (!pausado && restante > 0) {
                delay(1000)
                restante -= 1
                if (restante in 1..3) {
                    sfx.tocar(Som.BEEP)
                }
            }
            if (restante == 0) {
                sfx.tocar(Som.GO)
                sfx.vibrarForte()
                aoFeito()
            }
        }
    }
    AnelBorda(n / total.toFloat(), cor)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 22.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Ui("Série ${n + 1}/$total", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        Boneco(ex.anim, ex.halter, Modifier.size(78.dp), cor = cor, barra = ex.barra)
        Ui(ex.nome(nivel), 13.sp, cor, Modifier.padding(horizontal = 30.dp), alinhar = TextAlign.Center)
        if (ex.tipo == Tipo.TEMPO) {
            Ui("$restante s", 30.sp, Gta.Branco, Modifier.clickable { pausado = !pausado }, FontWeight.ExtraBold, TextAlign.Center, 1)
            Box(Modifier.padding(horizontal = 60.dp)) {
                BotaoGta(if (pausado) "Continuar" else "Pular", altura = 30.dp) {
                    sfx.tocar(Som.TICK)
                    if (pausado) {
                        pausado = false
                    } else {
                        restante = -1
                        aoFeito()
                    }
                }
            }
        } else {
            Ui(ex.alvoTexto(nivel), 28.sp, Gta.Branco, peso = FontWeight.ExtraBold, alinhar = TextAlign.Center, linhas = 1)
            Box(Modifier.padding(horizontal = 58.dp)) {
                BotaoGta("Feito", altura = 34.dp, destaque = cor) {
                    sfx.tocar(Som.SELECT)
                    sfx.vibrarCurto()
                    aoFeito()
                }
            }
        }
    }
}

/** Serie contada pelo sensor: o numero sobe sozinho a cada repeticao. */
@Composable
private fun SerieSensor(ex: Exercicio, nivel: Int, cor: Color, n: Int, total: Int, sfx: Sfx, aoFeito: () -> Unit) {
    val alvo = ex.alvo(nivel) * (if (ex.porLado) 2 else 1)
    var ajuste by remember(n) { mutableIntStateOf(0) }
    var fim by remember(n) { mutableStateOf(false) }
    var contagem by remember(n) { mutableIntStateOf(CONTAGEM_INICIAL) }
    val pulo = remember(n) { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val rapido = ex.deteccao is Deteccao.Impacto || ex.deteccao is Deteccao.Salto
    val leitura = rememberContagem(ex, n, atrasoMs = (CONTAGEM_INICIAL * 1000L - 2600L).coerceAtLeast(0L)) { r ->
        sfx.tocar(Som.TICK)
        // pulo/passada vem rapido demais pra vibrar em todos: vibra a cada 10
        if (!rapido || r % 10 == 0) {
            sfx.vibrarCurto()
        }
        scope.launch {
            pulo.snapTo(1.35f)
            pulo.animateTo(1f, tween(220))
        }
    }
    val feitas = (leitura.reps + ajuste).coerceAtLeast(0)
    LaunchedEffect(n) {
        while (contagem > 0) {
            // bip forte so nos 3 ultimos; antes disso um tique pra dar tempo de se posicionar
            sfx.tocar(if (contagem <= 3) Som.BEEP else Som.TICK)
            delay(1000)
            contagem -= 1
        }
        sfx.tocar(Som.GO)
        sfx.vibrarCurto()
    }
    LaunchedEffect(feitas) {
        if (!fim && feitas >= alvo) {
            fim = true
            delay(350)
            sfx.tocar(Som.GO)
            sfx.vibrarForte()
            aoFeito()
        }
    }

    AnelBorda(feitas / alvo.toFloat(), cor)
    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 20.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Ui("Série ${n + 1}/$total", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        Boneco(ex.anim, ex.halter, Modifier.size(50.dp), cor = cor, barra = ex.barra)
        Ui(ex.nome(nivel), 12.sp, cor, Modifier.padding(horizontal = 34.dp), alinhar = TextAlign.Center, linhas = 1)
        if (leitura.semSensor) {
            Ui("Sensor indisponível", 12.sp, Gta.Cinza, alinhar = TextAlign.Center, linhas = 1)
        } else if (contagem > 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Ui(if (contagem > 3) "Se posiciona" else "Fica parado", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                Ui("$contagem", 32.sp, Gta.Branco, peso = FontWeight.ExtraBold, alinhar = TextAlign.Center, linhas = 1)
            }
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Ui("$feitas", 38.sp, Gta.Branco, Modifier.scale(pulo.value), FontWeight.ExtraBold, TextAlign.Center, 1)
                Ui(" / $alvo", 16.sp, Gta.Cinza, Modifier.padding(bottom = 7.dp), FontWeight.Bold, linhas = 1)
            }
        }
        Onda(leitura, cor, Modifier.width(118.dp).height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(38.dp)) {
                BotaoGta("−1", altura = 28.dp) {
                    sfx.tocar(Som.TICK)
                    ajuste -= 1
                }
            }
            Box(Modifier.width(76.dp)) {
                BotaoGta("Terminar", altura = 28.dp) {
                    sfx.tocar(Som.SELECT)
                    if (!fim) {
                        fim = true
                        aoFeito()
                    }
                }
            }
            Box(Modifier.width(38.dp)) {
                BotaoGta("+1", altura = 28.dp) {
                    sfx.tocar(Som.TICK)
                    ajuste += 1
                }
            }
        }
    }
}

/** Grafico do sinal do sensor nos ultimos ~3 s. */
@Composable
private fun Onda(leitura: LeituraReps, cor: Color, modifier: Modifier) {
    val cabeca = leitura.cabeca
    Canvas(modifier) {
        val n = leitura.onda.size
        val meio = size.height / 2
        drawLine(Gta.CinzaEscuro, Offset(0f, meio), Offset(size.width, meio), 1.dp.toPx())
        if (cabeca < 2) {
            return@Canvas
        }
        val qtd = minOf(cabeca, n)
        val path = androidx.compose.ui.graphics.Path()
        for (k in 0 until qtd) {
            val v = leitura.onda[(cabeca - qtd + k) % n]
            val x = size.width * (k + (n - qtd)) / (n - 1)
            val y = meio - v * meio * 0.9f
            if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, cor, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Descanso(e: Etapa.Descanso, cor: Color, total: Int, sfx: Sfx, aoFim: () -> Unit) {
    var tempoTotal by remember(e) { mutableIntStateOf(e.total) }
    var restante by remember(e) { mutableIntStateOf(e.total) }
    LaunchedEffect(e) {
        while (restante > 0) {
            delay(1000)
            restante -= 1
            if (restante in 1..3) {
                sfx.tocar(Som.BEEP)
            }
        }
        sfx.tocar(Som.FIM_DESCANSO)
        sfx.vibrarForte()
        aoFim()
    }
    AnelBorda(e.proxima / total.toFloat(), cor)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Ui("Descanso", 13.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        Spacer(Modifier.height(4.dp))
        Anel(restante / tempoTotal.toFloat(), Gta.Cardio, Icone.RELOGIO, tamanho = 84.dp)
        Spacer(Modifier.height(2.dp))
        Ui("$restante s", 24.sp, Gta.Branco, peso = FontWeight.ExtraBold, alinhar = TextAlign.Center, linhas = 1)
        Ui("Próxima: série ${e.proxima + 1}/$total", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.width(54.dp)) {
                BotaoGta("+15", altura = 28.dp) {
                    sfx.tocar(Som.TICK)
                    restante += 15
                    tempoTotal += 15
                }
            }
            Box(Modifier.width(62.dp)) {
                BotaoGta("Pular", altura = 28.dp) {
                    sfx.tocar(Som.TICK)
                    restante = 0
                }
            }
        }
    }
}

@Composable
private fun Concluido(prog: Progresso, cor: Color, sfx: Sfx, aoVoltar: () -> Unit) {
    LaunchedEffect(Unit) {
        sfx.tocar(Som.NIVEL, 0.8f)
        sfx.vibrarCurto()
    }
    val total = prog.objetivos.size
    val feitos = prog.objetivosFeitos()
    Column(
        Modifier
            .fillMaxSize()
            .clickable { aoVoltar() }
            .padding(horizontal = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(cor), contentAlignment = Alignment.Center) {
            IconeGta(Icone.CHECK, Color(0xFF0B0B0D), tamanho = 26.dp)
        }
        Spacer(Modifier.height(8.dp))
        Ui("Exercício concluído", 15.sp, Gta.Branco, peso = FontWeight.Bold, alinhar = TextAlign.Center)
        Ui("Objetivos de hoje $feitos/$total", 12.sp, Gta.Cinza, peso = FontWeight.Medium, alinhar = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Barra(if (total == 0) 0f else feitos / total.toFloat(), Gta.MenuRosa, Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(12.dp))
        Box(Modifier.padding(horizontal = 30.dp)) {
            BotaoGta("Voltar", altura = 32.dp) {
                sfx.tocar(Som.TICK)
                aoVoltar()
            }
        }
    }
}

// ---------------------------------------------------------------- status (menu de pausa)

@Composable
fun TelaStatus(prog: Progresso) {
    FundoMenu {
        Lista(centro = 1, espaco = 0, lateral = 22) {
            item {
                Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    NomeEditavel(prog, 22.sp, menu = true)
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(Gta.MenuRosa))
                }
            }
            val linhas = listOf(
                "Nível" to "${prog.nivel}",
                "Patente" to Progressao.patente(prog.nivel),
                "Forma" to formaFisica(prog.nivel),
                "Sequência" to "${prog.sequencia} ${if (prog.sequencia == 1) "dia" else "dias"}",
                "Melhor" to "${prog.melhorSequencia} dias",
                "Missões" to "${prog.totalMissoes}",
                "Exercícios" to "${prog.totalExercicios}",
                "Ritmo" to Progressao.ritmo(prog.nivel),
                "Séries" to "${Progressao.series(prog.nivel)}",
                "Descanso" to "${Progressao.descanso(prog.nivel)} s",
            )
            linhas.forEach { (k, v) -> item { LinhaMenu(k, v) } }
            Categoria.entries.forEach { c ->
                item { LinhaMenu(c.curto, "Lvl ${prog.nivel}", apagado = true) }
            }
        }
    }
}

/** Nome do jogador (Fitness e Status): toca e vira campo de texto com o teclado do relogio; Ok ou Enter salva. */
@Composable
private fun NomeEditavel(prog: Progresso, tamanho: TextUnit, menu: Boolean) {
    var editando by remember { mutableStateOf(false) }
    if (!editando) {
        val m = Modifier.fillMaxWidth().clickable { editando = true }
        if (menu) {
            Menu(prog.nome, tamanho, Gta.Branco, m)
        } else {
            Ui(prog.nome, tamanho, Gta.Branco, m, FontWeight.Bold, linhas = 1)
        }

        return
    }
    // abre vazio com o nome atual apagado por baixo: o teclado do relogio ignora a posicao do cursor
    var texto by remember { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    fun salvar() {
        if (texto.isNotBlank()) {
            prog.renomear(texto)
        }
        editando = false
    }
    LaunchedEffect(Unit) { foco.requestFocus() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            texto,
            { texto = it.take(Progresso.NOME_MAX) },
            Modifier.weight(1f).focusRequester(foco),
            singleLine = true,
            textStyle = TextStyle(color = Gta.Branco, fontSize = tamanho, fontFamily = if (menu) Gta.Barlow else Gta.Manrope, fontWeight = FontWeight.SemiBold),
            cursorBrush = SolidColor(Gta.MenuRosa),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { salvar() }),
            decorationBox = { campo ->
                Box {
                    if (texto.isEmpty()) {
                        Ui(prog.nome, tamanho, Gta.Branco.copy(alpha = 0.4f), linhas = 1)
                    }
                    campo()
                }
            },
        )
        Box(Modifier.width(40.dp)) {
            BotaoGta("Ok", altura = 26.dp, destaque = Gta.MenuRosa) { salvar() }
        }
    }
}

@Composable
private fun LinhaMenu(nome: String, valor: String, apagado: Boolean = false) {
    val cor = if (apagado) Gta.Branco.copy(alpha = 0.5f) else Gta.Branco
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Menu(nome, 14.sp, cor, Modifier.weight(1f))
            Menu(valor, 14.sp, cor, alinhar = TextAlign.End)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Gta.MenuLinha))
    }
}

// ---------------------------------------------------------------- missao cumprida

@Composable
fun TelaMissaoCumprida(res: Resultado, sfx: Sfx, aoContinuar: () -> Unit) {
    var etapa by remember { mutableIntStateOf(0) }
    val linha = remember { Animatable(0f) }
    val titulo = remember { Animatable(1.6f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        sfx.tocar(Som.MISSAO)
        sfx.vibrarForte()
        etapa = 1
        scope.launch { titulo.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) }
        delay(300)
        linha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        for (i in 2..4) {
            delay(450)
            etapa = i
            sfx.tocar(Som.TICK, 0.7f)
        }
        delay(700)
        sfx.tocar(Som.NIVEL)
        etapa = 5
    }
    FundoMenu {
        Column(
            Modifier
                .fillMaxSize()
                .clickable(enabled = etapa >= 5) { aoContinuar() }
                .padding(top = 30.dp, start = 38.dp, end = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.alpha(if (etapa >= 1) 1f else 0f).scale(titulo.value)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Menu("Missão", 27.sp, Gta.MenuRosa, alinhar = TextAlign.Center)
                    Menu("cumprida", 27.sp, Gta.Branco, alinhar = TextAlign.Center)
                }
            }
            Box(Modifier.fillMaxWidth(linha.value).height(1.5.dp).background(Gta.MenuRosa))
            Spacer(Modifier.height(4.dp))
            val linhas = listOf(
                "Nível" to "${res.nivelAntes} → ${res.nivelDepois}",
                "Sequência" to "${res.sequencia} ${if (res.sequencia == 1) "dia" else "dias"}",
                "Exercícios" to "${res.exercicios}",
            )
            linhas.forEachIndexed { i, (k, v) ->
                AnimatedVisibility(etapa >= i + 2, enter = fadeIn() + slideInHorizontally { it / 3 }) {
                    LinhaMenu(k, v)
                }
            }
            Spacer(Modifier.height(6.dp))
            AnimatedVisibility(etapa >= 5, enter = fadeIn()) {
                Menu("Toque pra continuar", 12.sp, Gta.Branco.copy(alpha = 0.7f), alinhar = TextAlign.Center)
            }
        }
    }
}

// ---------------------------------------------------------------- wasted

@Composable
fun TelaWasted(nivel: Int, sfx: Sfx, aoContinuar: () -> Unit) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        sfx.tocar(Som.WASTED)
        sfx.vibrarForte()
        anim.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF151515), Color(0xFF3A1016))))
            .clickable { aoContinuar() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(anim.value)) {
            Menu("Wasted", 52.sp, Color(0xFFD2283D), Modifier.scale(1.4f - 0.4f * anim.value), alinhar = TextAlign.Center)
            Menu("Sequência perdida", 15.sp, Gta.Branco, alinhar = TextAlign.Center)
            Ui("Nível $nivel mantido.", 12.sp, Gta.Cinza, peso = FontWeight.Medium, alinhar = TextAlign.Center)
        }
    }
}

/** Segundos da contagem antes da serie com sensor. O relogio calibra a posicao nos ultimos 2,6 s. */
internal const val CONTAGEM_INICIAL = 8
