@file:OptIn(ExperimentalTextApi::class)

package app.vicefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Paleta tirada dos prints do app Fitness do celular e do menu de status do GTA VI (referencias/ no projeto).
 */
object Gta {
    // app do celular
    val Preto = Color(0xFF000000)
    val Card = Color(0xFF111113)
    val CardInterno = Color(0xFF24232A)
    val Borda = Color(0xFFD6DCE0)
    val Branco = Color(0xFFF1F1F3)
    val Cinza = Color(0xFFA3A3AD)
    val CinzaEscuro = Color(0xFF2A2A31)
    val Divisor = Color(0xFF3A3A44)
    val Forca = Color(0xFFF2A8C7)
    val Cardio = Color(0xFF63E2C3)
    val Core = Color(0xFFB693FF)
    val Saudavel = Color(0xFF6CCB6F)
    val Ponto = Color(0xFFE5303C)

    // menu de status / pausa
    val MenuTopo = Color(0xFF26202E)
    val MenuMeio = Color(0xFF5B3557)
    val MenuBase = Color(0xFF8B4C7C)
    val MenuRosa = Color(0xFFF07BB2)
    val CorBarra = Color(0xFFFFC46B)
    val Corrida = Color(0xFF6FC3FF)
    val Foco = Color(0xFFF5E05A)
    val Falha = Color(0xFFE5484D)
    val MenuLinha = Color(0x55FFFFFF)

    val Manrope = FontFamily(
        Font(R.font.manrope, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.manrope, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.manrope, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.manrope, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
    )
    val Barlow = FontFamily(
        Font(R.font.barlow_cond_medium, FontWeight.Medium),
        Font(R.font.barlow_cond_semibold, FontWeight.SemiBold),
    )

    fun cor(c: Categoria) = when (c) {
        Categoria.FORCA -> Forca
        Categoria.CARDIO -> Cardio
        Categoria.CORE -> Core
        Categoria.BARRA -> CorBarra
        Categoria.CORRIDA -> Corrida
        Categoria.FOCO -> Foco
    }
}

enum class Icone { CORACAO, RAIO, OLHO, AMPULHETA, RELOGIO, ESTRELA, CHECK, PESSOA, HALTER, MENSAGEM, MIRA, ENGRENAGEM }

// ---------------------------------------------------------------- texto

@Composable
fun Ui(
    texto: String,
    tamanho: TextUnit = 13.sp,
    cor: Color = Gta.Branco,
    modifier: Modifier = Modifier,
    peso: FontWeight = FontWeight.SemiBold,
    alinhar: TextAlign = TextAlign.Start,
    linhas: Int = 2,
) {
    BasicText(
        texto,
        modifier,
        maxLines = linhas,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = cor, fontSize = tamanho, fontFamily = Gta.Manrope, fontWeight = peso, textAlign = alinhar, lineHeight = tamanho * 1.25f),
    )
}

/** Texto do menu de pausa: condensado, caixa alta. */
@Composable
fun Menu(
    texto: String,
    tamanho: TextUnit = 15.sp,
    cor: Color = Gta.Branco,
    modifier: Modifier = Modifier,
    alinhar: TextAlign = TextAlign.Start,
    peso: FontWeight = FontWeight.SemiBold,
) {
    BasicText(
        texto.uppercase(),
        modifier,
        maxLines = 1,
        style = TextStyle(color = cor, fontSize = tamanho, fontFamily = Gta.Barlow, fontWeight = peso, textAlign = alinhar, letterSpacing = 0.6.sp),
    )
}

// ---------------------------------------------------------------- blocos do app Fitness

/** Card grafite do app Fitness; [selecionado] desenha a borda clara do item em foco. */
@Composable
fun CardGta(
    modifier: Modifier = Modifier,
    selecionado: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val forma = RoundedCornerShape(14.dp)
    var m = modifier
        .fillMaxWidth()
        .clip(forma)
        .background(Gta.Card)
    if (selecionado) {
        m = m.border(1.5.dp, Gta.Borda, forma)
    }
    if (onClick != null) {
        m = m.clickable(onClick = onClick)
    }
    Column(m.padding(horizontal = 12.dp, vertical = 10.dp), content = content)
}

/** Sub-card tingido (o "Workout window" / "Workout complete"). */
@Composable
fun CardInterno(cor: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(lerpCor(Gta.Card, cor, 0.16f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        content = content,
    )
}

/** Anel de nivel com icone no meio e o tracinho branco na ponta, igual ao do jogo. */
@Composable
fun Anel(fracao: Float, cor: Color, icone: Icone, modifier: Modifier = Modifier, tamanho: Dp = 44.dp) {
    Canvas(modifier.size(tamanho)) {
        val traco = size.minDimension * 0.1f
        val r = size.minDimension / 2 - traco / 2
        drawCircle(Color(0xFF1C1C21), r, style = Stroke(traco))
        drawCircle(Color(0xFF09090B), r - traco / 2)
        val f = fracao.coerceIn(0f, 1f)
        val ang = 360f * f
        if (f > 0f) {
            drawArc(
                cor.copy(alpha = 0.75f),
                -90f,
                ang,
                false,
                Offset(traco / 2, traco / 2),
                Size(size.width - traco, size.height - traco),
                style = Stroke(traco, cap = StrokeCap.Butt),
            )
            val a = Math.toRadians((-90f + ang).toDouble())
            val c = Offset(size.width / 2, size.height / 2)
            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color.White, c + dir * (r - traco * 0.6f), c + dir * (r + traco * 0.6f), traco * 0.55f, StrokeCap.Round)
        }
        desenharIcone(icone, cor, Offset(size.width / 2, size.height / 2), size.minDimension * 0.34f)
    }
}

@Composable
fun IconeGta(icone: Icone, cor: Color, modifier: Modifier = Modifier, tamanho: Dp = 14.dp) {
    Canvas(modifier.size(tamanho)) {
        desenharIcone(icone, cor, Offset(size.width / 2, size.height / 2), size.minDimension)
    }
}

/** Barra cheia arredondada (a do "Workout window"). */
@Composable
fun Barra(fracao: Float, cor: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(50))
            .background(Gta.CinzaEscuro),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fracao.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(cor),
        )
    }
}

/** Botao do celular: pilula escura com borda clara. */
@Composable
fun BotaoGta(
    texto: String,
    modifier: Modifier = Modifier,
    destaque: Color? = null,
    altura: Dp = 38.dp,
    onClick: () -> Unit,
) {
    val forma = RoundedCornerShape(50)
    val fundo = destaque ?: Gta.CinzaEscuro
    Box(
        modifier
            .fillMaxWidth()
            .height(altura)
            .clip(forma)
            .background(fundo)
            .border(1.dp, if (destaque != null) Color.Transparent else Gta.Divisor, forma)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Ui(texto, 14.sp, if (destaque != null) Color(0xFF101012) else Gta.Branco, peso = FontWeight.Bold, alinhar = TextAlign.Center, linhas = 1)
    }
}

@Composable
fun FundoPreto(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Gta.Preto), content = content)
}

/** Fundo roxo/rosado do menu de pausa (tela JASON & LUCIA). */
@Composable
fun FundoMenu(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Gta.MenuTopo, 0.5f to Gta.MenuMeio, 1f to Gta.MenuBase)),
        content = content,
    )
}

/** Papel de parede da home do celular: curvas grandes cinza-azuladas, verde-agua e lilas. */
fun DrawScope.desenharWallpaper() {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(Color(0xFF6E7A86), Color(0xFF8C8AA6), Color(0xFFB9C0C6)), Offset(0f, 0f), Offset(w, h)))
    val curva1 = Path().apply {
        moveTo(0f, h * 0.35f)
        cubicTo(w * 0.35f, h * 0.2f, w * 0.75f, h * 0.55f, w * 0.55f, h)
        lineTo(0f, h)
        close()
    }
    drawPath(curva1, Brush.verticalGradient(listOf(Color(0xFF4F6B78), Color(0xFF2F7F86)), h * 0.3f, h))
    val curva2 = Path().apply {
        moveTo(w, h * 0.45f)
        cubicTo(w * 0.7f, h * 0.55f, w * 0.6f, h * 0.8f, w * 0.75f, h)
        lineTo(w, h)
        close()
    }
    drawPath(curva2, Color(0xFF5E5878).copy(alpha = 0.85f))
    drawPath(curva1, Color.White.copy(alpha = 0.35f), style = Stroke(w * 0.008f))
    drawRect(Color.Black.copy(alpha = 0.22f))
}

// ---------------------------------------------------------------- icones desenhados

fun lerpCor(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t,
    a.green + (b.green - a.green) * t,
    a.blue + (b.blue - a.blue) * t,
    1f,
)

fun DrawScope.desenharIcone(icone: Icone, cor: Color, c: Offset, s: Float) {
    val h = s / 2
    when (icone) {
        Icone.CORACAO -> {
            val p = Path().apply {
                moveTo(c.x, c.y + h * 0.75f)
                cubicTo(c.x - h * 1.3f, c.y - h * 0.1f, c.x - h * 0.75f, c.y - h * 1.05f, c.x, c.y - h * 0.4f)
                cubicTo(c.x + h * 0.75f, c.y - h * 1.05f, c.x + h * 1.3f, c.y - h * 0.1f, c.x, c.y + h * 0.75f)
                close()
            }
            drawPath(p, cor)
        }

        Icone.RAIO -> {
            val p = Path().apply {
                moveTo(c.x + h * 0.25f, c.y - h)
                lineTo(c.x - h * 0.65f, c.y + h * 0.15f)
                lineTo(c.x - h * 0.02f, c.y + h * 0.15f)
                lineTo(c.x - h * 0.3f, c.y + h)
                lineTo(c.x + h * 0.65f, c.y - h * 0.2f)
                lineTo(c.x + h * 0.02f, c.y - h * 0.2f)
                close()
            }
            drawPath(p, cor)
        }

        Icone.OLHO -> {
            val p = Path().apply {
                moveTo(c.x - h, c.y)
                quadraticTo(c.x, c.y - h * 1.1f, c.x + h, c.y)
                quadraticTo(c.x, c.y + h * 1.1f, c.x - h, c.y)
                close()
            }
            drawPath(p, cor)
            drawCircle(Color(0xFF09090B), h * 0.38f, c)
            drawCircle(cor, h * 0.16f, c)
        }

        Icone.AMPULHETA -> {
            val st = Stroke(s * 0.12f)
            drawLine(cor, Offset(c.x - h * 0.6f, c.y - h), Offset(c.x + h * 0.6f, c.y - h), s * 0.12f)
            drawLine(cor, Offset(c.x - h * 0.6f, c.y + h), Offset(c.x + h * 0.6f, c.y + h), s * 0.12f)
            val p = Path().apply {
                moveTo(c.x - h * 0.45f, c.y - h)
                lineTo(c.x + h * 0.45f, c.y - h)
                lineTo(c.x - h * 0.45f, c.y + h)
                lineTo(c.x + h * 0.45f, c.y + h)
                close()
            }
            drawPath(p, cor, style = st)
        }

        Icone.RELOGIO -> {
            drawCircle(cor, h * 0.9f, c, style = Stroke(s * 0.11f))
            drawLine(cor, c, Offset(c.x, c.y - h * 0.5f), s * 0.11f, StrokeCap.Round)
            drawLine(cor, c, Offset(c.x + h * 0.4f, c.y + h * 0.15f), s * 0.11f, StrokeCap.Round)
        }

        Icone.ESTRELA -> {
            val p = Path()
            for (i in 0 until 10) {
                val rr = if (i % 2 == 0) h else h * 0.45f
                val a = Math.toRadians((-90 + i * 36).toDouble())
                val x = c.x + (cos(a) * rr).toFloat()
                val y = c.y + (sin(a) * rr).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, cor, style = Fill)
        }

        Icone.CHECK -> {
            val p = Path().apply {
                moveTo(c.x - h * 0.7f, c.y)
                lineTo(c.x - h * 0.15f, c.y + h * 0.55f)
                lineTo(c.x + h * 0.75f, c.y - h * 0.55f)
            }
            drawPath(p, cor, style = Stroke(s * 0.16f, cap = StrokeCap.Round))
        }

        Icone.PESSOA -> {
            drawCircle(cor, h * 0.38f, Offset(c.x, c.y - h * 0.4f))
            drawArc(cor, 180f, 180f, true, Offset(c.x - h * 0.75f, c.y + h * 0.1f), Size(h * 1.5f, h * 1.6f))
        }

        Icone.HALTER -> {
            drawLine(cor, Offset(c.x - h * 0.6f, c.y), Offset(c.x + h * 0.6f, c.y), s * 0.12f)
            for (sx in listOf(-1f, 1f)) {
                drawRect(cor, Offset(c.x + sx * h * 0.7f - h * 0.14f, c.y - h * 0.5f), Size(h * 0.28f, h))
                drawRect(cor, Offset(c.x + sx * h * 0.95f - h * 0.09f, c.y - h * 0.3f), Size(h * 0.18f, h * 0.6f))
            }
        }

        Icone.MIRA -> {
            drawCircle(cor, h * 0.72f, c, style = Stroke(s * 0.11f))
            drawLine(cor, Offset(c.x - h, c.y), Offset(c.x - h * 0.35f, c.y), s * 0.11f, StrokeCap.Round)
            drawLine(cor, Offset(c.x + h * 0.35f, c.y), Offset(c.x + h, c.y), s * 0.11f, StrokeCap.Round)
            drawLine(cor, Offset(c.x, c.y - h), Offset(c.x, c.y - h * 0.35f), s * 0.11f, StrokeCap.Round)
            drawLine(cor, Offset(c.x, c.y + h * 0.35f), Offset(c.x, c.y + h), s * 0.11f, StrokeCap.Round)
            drawCircle(cor, h * 0.13f, c)
        }

        Icone.ENGRENAGEM -> {
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45).toDouble())
                val d = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(cor, c + d * (h * 0.55f), c + d * (h * 0.95f), s * 0.18f, StrokeCap.Butt)
            }
            drawCircle(cor, h * 0.62f, c)
            drawCircle(Color(0xFF3C4250), h * 0.26f, c)
        }

        Icone.MENSAGEM -> {
            drawCircle(cor, h * 0.8f, c, style = Stroke(s * 0.12f))
            for (i in -1..1) {
                drawCircle(cor, h * 0.11f, Offset(c.x + i * h * 0.35f, c.y))
            }
        }
    }
}
