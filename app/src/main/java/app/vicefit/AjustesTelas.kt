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
import kotlin.math.abs
import kotlin.math.roundToInt

/** Campos numericos editaveis: faixa, passos dos botoes e passo da coroa. */
enum class Campo(val rota: String, val titulo: String, val unidade: String, val min: Float, val max: Float, val padrao: Float, val passos: List<Float>, val casas: Int) {
    PESO("peso", "Peso", "kg", 30f, 250f, 75f, listOf(-1f, -0.1f, 0.1f, 1f), 1),
    ALTURA("altura", "Altura", "cm", 120f, 220f, 170f, listOf(-5f, -1f, 1f, 5f), 0),
    IDADE("idade", "Idade", "anos", 14f, 99f, 30f, listOf(-5f, -1f, 1f, 5f), 0),
}

private fun Campo.atual(p: Perfil): Float = when (this) {
    Campo.PESO -> p.peso
    Campo.ALTURA -> p.altura.toFloat()
    Campo.IDADE -> p.idade.toFloat()
}

private val COR_AJUSTES = Color(0xFF9AA4B8)

/** Tela de ajustes: nome, peso, altura, idade, sexo, IMC ao vivo e atalho pra evolucao. */
@Composable
fun TelaAjustes(prog: Progresso, perfil: Perfil, sfx: Sfx, abrir: (String) -> Unit) {
    var semTeclado by remember { mutableStateOf(false) }
    val lancar = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val txt = r.data?.let { RemoteInput.getResultsFromIntent(it) }?.getCharSequence(CHAVE_NOME)?.toString()
        if (!txt.isNullOrBlank()) {
            prog.renomear(txt)
            perfil.registrar("nome", prog.nome)
            sfx.tocar(Som.SELECT)
        }
    }

    fun pedirNome() {
        // entrada de texto do sistema (teclado, voz, escrita a mao): a mesma que o wear-input abre
        val ri = RemoteInput.Builder(CHAVE_NOME).setLabel("Seu nome").build()
        val i = Intent("android.support.wearable.input.action.REMOTE_INPUT")
            .putExtra("android.support.wearable.input.extra.REMOTE_INPUTS", arrayOf(ri))
        runCatching { lancar.launch(i) }.onFailure { semTeclado = true }
    }

    FundoPreto {
        Lista(centro = 1, espaco = 5) {
            item { Ui("Ajustes", 16.sp, COR_AJUSTES, peso = FontWeight.Bold, alinhar = TextAlign.Center) }
            item {
                LinhaAjuste("Nome", prog.nome, if (semTeclado) "Teclado indisponível" else null) {
                    sfx.tocar(Som.TICK)
                    pedirNome()
                }
            }
            item {
                LinhaAjuste("Peso", if (perfil.peso > 0f) "${Saude.num(perfil.peso)} kg" else "Informar") {
                    sfx.tocar(Som.TICK)
                    abrir("ajustar/${Campo.PESO.rota}")
                }
            }
            item {
                LinhaAjuste("Altura", if (perfil.altura > 0) "${perfil.altura} cm" else "Informar") {
                    sfx.tocar(Som.TICK)
                    abrir("ajustar/${Campo.ALTURA.rota}")
                }
            }
            item {
                LinhaAjuste("Idade", if (perfil.idade > 0) "${perfil.idade} anos" else "Informar") {
                    sfx.tocar(Som.TICK)
                    abrir("ajustar/${Campo.IDADE.rota}")
                }
            }
            item {
                // toque alterna; cada troca vai pro historico
                LinhaAjuste("Sexo", perfil.sexo?.nome ?: "Informar", "Toca pra trocar") {
                    sfx.tocar(Som.SELECT)
                    perfil.salvarSexo(if (perfil.sexo == Sexo.MASCULINO) Sexo.FEMININO else Sexo.MASCULINO)
                }
            }
            item { CardImc(perfil) }
            item {
                BotaoGta("Evolução", Modifier.padding(horizontal = 18.dp), altura = 34.dp, destaque = COR_AJUSTES) {
                    sfx.tocar(Som.SELECT)
                    abrir("evolucao")
                }
            }
        }
    }
}

private const val CHAVE_NOME = "nome"

@Composable
private fun LinhaAjuste(nome: String, valor: String, dica: String? = null, onClick: () -> Unit) {
    CardGta(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ui(nome, 12.sp, Gta.Cinza, Modifier.weight(1f), FontWeight.Medium, linhas = 1)
            Ui(valor, 14.sp, Gta.Branco, peso = FontWeight.Bold, linhas = 1)
        }
        if (dica != null) {
            Ui(dica, 10.sp, Gta.Cinza.copy(alpha = 0.7f), peso = FontWeight.Medium, linhas = 1)
        }
    }
}

@Composable
private fun CardImc(perfil: Perfil) {
    val imc = perfil.imc
    CardGta {
        Ui("IMC", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        if (imc == null) {
            Ui("Informa peso e altura", 13.sp, Gta.Branco, peso = FontWeight.Medium, linhas = 2)

            return@CardGta
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Ui(Saude.num(imc), 24.sp, corImc(imc), peso = FontWeight.ExtraBold, linhas = 1)
            Spacer(Modifier.width(6.dp))
            Ui(Saude.faixa(imc), 12.sp, Gta.Branco, Modifier.padding(bottom = 4.dp), FontWeight.SemiBold, linhas = 1)
        }
        val g = Saude.gordura(imc, perfil.idade, perfil.sexo)
        if (g != null) {
            Ui("Gordura estimada ${Saude.num(g)}%", 11.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
        } else {
            Ui("Idade e sexo dão a gordura estimada", 10.sp, Gta.Cinza.copy(alpha = 0.7f), peso = FontWeight.Medium, linhas = 2)
        }
    }
}

private fun corImc(imc: Float): Color = when {
    imc < 18.5f -> Gta.Corrida
    imc < 25f -> Gta.Saudavel
    imc < 30f -> Gta.CorBarra
    else -> Gta.Falha
}

/** Ajusta um numero com botoes e com a coroa/bisel; so grava (e entra no historico) no Salvar. */
@Composable
fun TelaAjustar(perfil: Perfil, campo: Campo, sfx: Sfx, aoVoltar: () -> Unit) {
    var valor by remember { mutableFloatStateOf(campo.atual(perfil).takeIf { it > 0f } ?: campo.padrao) }
    var giro by remember { mutableFloatStateOf(0f) }
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }

    fun mudar(d: Float) {
        val novo = ((valor + d).coerceIn(campo.min, campo.max) * 10f).roundToInt() / 10f
        if (novo != valor) {
            valor = novo
            sfx.tocar(Som.TICK, 0.5f)
        }
    }

    FundoPreto {
        Column(
            Modifier
                .fillMaxSize()
                .onRotaryScrollEvent { e ->
                    // cada ~40 px de giro = menor passo do campo
                    giro += e.verticalScrollPixels
                    val passo = campo.passos.minOf { abs(it) }
                    while (abs(giro) >= 40f) {
                        mudar(if (giro > 0) passo else -passo)
                        giro -= if (giro > 0) 40f else -40f
                    }
                    true
                }
                .focusRequester(foco)
                .focusable()
                .padding(top = 26.dp, bottom = 22.dp, start = 18.dp, end = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Ui(campo.titulo, 14.sp, COR_AJUSTES, peso = FontWeight.Bold, linhas = 1)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Ui(Saude.num(valor, campo.casas), 34.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                    Spacer(Modifier.width(4.dp))
                    Ui(campo.unidade, 13.sp, Gta.Cinza, Modifier.padding(bottom = 6.dp), FontWeight.Bold, linhas = 1)
                }
                // IMC ao vivo enquanto ajusta peso ou altura
                val imc = when (campo) {
                    Campo.PESO -> Saude.imc(valor, perfil.altura)
                    Campo.ALTURA -> Saude.imc(perfil.peso, valor.roundToInt())
                    Campo.IDADE -> null
                }
                if (imc != null) {
                    Ui("IMC ${Saude.num(imc)} · ${Saude.faixa(imc)}", 11.sp, corImc(imc), peso = FontWeight.SemiBold, linhas = 1)
                } else {
                    Ui("Gira a coroa ou usa os botões", 10.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                campo.passos.forEach { p ->
                    Box(Modifier.width(42.dp)) {
                        val txt = (if (p > 0) "+" else "−") + Saude.num(abs(p), if (abs(p) < 1f) 1 else 0)
                        BotaoGta(txt, altura = 30.dp) { mudar(p) }
                    }
                }
            }
            Box(Modifier.width(110.dp)) {
                BotaoGta("Salvar", altura = 32.dp, destaque = COR_AJUSTES) {
                    sfx.tocar(Som.SELECT)
                    sfx.vibrarCurto()
                    when (campo) {
                        Campo.PESO -> perfil.salvarPeso(valor)
                        Campo.ALTURA -> perfil.salvarAltura(valor.roundToInt())
                        Campo.IDADE -> perfil.salvarIdade(valor.roundToInt())
                    }
                    aoVoltar()
                }
            }
        }
    }
}

private val DATA = DateTimeFormatter.ofPattern("dd/MM HH:mm")

private fun data(quando: Long): String = Instant.ofEpochMilli(quando).atZone(ZoneId.systemDefault()).format(DATA)

/** Texto de um registro do historico, com a diferenca de peso pro registro anterior. */
fun descrever(r: Registro, anterior: Float?): String = when (r.campo) {
    "peso" -> {
        val v = r.valor.toFloatOrNull() ?: 0f
        val dif = anterior?.let { v - it }
        "Peso ${Saude.num(v)} kg" + if (dif != null && abs(dif) >= 0.05f) " (${if (dif > 0) "+" else "−"}${Saude.num(abs(dif))})" else ""
    }

    "altura" -> "Altura ${r.valor} cm"
    "idade" -> "Idade ${r.valor} anos"
    "sexo" -> "Sexo ${Sexo.entries.firstOrNull { it.name == r.valor }?.nome ?: r.valor}"
    "nome" -> "Nome ${r.valor}"
    else -> "${r.campo} ${r.valor}"
}

/** Evolucao: grafico do peso no tempo e o historico de todas as mudancas, mais novo primeiro. */
@Composable
fun TelaEvolucao(perfil: Perfil) {
    val pesos = Historico.serie(perfil.historico, "peso")
    FundoPreto {
        Lista(centro = 1, espaco = 5) {
            item { Ui("Evolução", 16.sp, COR_AJUSTES, peso = FontWeight.Bold, alinhar = TextAlign.Center) }
            item {
                CardGta {
                    if (pesos.isEmpty()) {
                        Ui("Salva o peso pra começar o gráfico", 12.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 2)

                        return@CardGta
                    }
                    val ultimo = pesos.last().second
                    val dif = ultimo - pesos.first().second
                    Row(verticalAlignment = Alignment.Bottom) {
                        Ui("${Saude.num(ultimo)} kg", 18.sp, Gta.Branco, peso = FontWeight.ExtraBold, linhas = 1)
                        Spacer(Modifier.width(6.dp))
                        if (pesos.size > 1) {
                            Ui(
                                (if (dif > 0) "+" else if (dif < 0) "−" else "") + "${Saude.num(abs(dif))} kg desde ${data(pesos.first().first).take(5)}",
                                10.sp,
                                Gta.Cinza,
                                Modifier.padding(bottom = 3.dp),
                                FontWeight.Medium,
                                linhas = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    GraficoPeso(pesos.map { it.second }, Modifier.fillMaxWidth().height(56.dp))
                    perfil.imc?.let { imc ->
                        Ui("IMC ${Saude.num(imc)} · ${Saude.faixa(imc)}", 11.sp, corImc(imc), peso = FontWeight.SemiBold, linhas = 1)
                    }
                }
            }
            if (perfil.historico.isNotEmpty()) {
                item { Ui("Histórico", 12.sp, Gta.Cinza, Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp), FontWeight.Medium) }
            }
            // anterior de cada peso calculado na ordem do tempo, exibido do mais novo pro mais velho
            val linhas = mutableListOf<Pair<Registro, String>>()
            var pesoAnt: Float? = null
            perfil.historico.forEach { r ->
                linhas += r to descrever(r, if (r.campo == "peso") pesoAnt else null)
                if (r.campo == "peso") {
                    pesoAnt = r.valor.toFloatOrNull()
                }
            }
            linhas.asReversed().forEach { (r, txt) ->
                item {
                    CardGta {
                        Ui(txt, 13.sp, Gta.Branco, peso = FontWeight.SemiBold, linhas = 1)
                        Ui(data(r.quando), 10.sp, Gta.Cinza, peso = FontWeight.Medium, linhas = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GraficoPeso(valores: List<Float>, modifier: Modifier) {
    Canvas(modifier) {
        val min = valores.min()
        val max = valores.max()
        val faixa = (max - min).coerceAtLeast(1f)
        fun ponto(i: Int): Offset {
            val x = if (valores.size == 1) size.width / 2 else size.width * i / (valores.size - 1)
            val y = size.height * (1f - (valores[i] - min) / faixa) * 0.8f + size.height * 0.1f

            return Offset(x, y)
        }
        drawLine(Gta.CinzaEscuro, Offset(0f, size.height - 1f), Offset(size.width, size.height - 1f), 1.dp.toPx())
        val path = Path()
        valores.indices.forEach { i ->
            val p = ponto(i)
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, COR_AJUSTES, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        valores.indices.forEach { i -> drawCircle(Color.White, 2.5.dp.toPx(), ponto(i)) }
    }
}
