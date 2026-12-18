package app.vicefit

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pose em caixa 100x100 (y pra baixo, chao em 90). Pontos: cabeca, pescoco, quadril, joelhoE, peE, joelhoD, peD, cotoveloE, maoE, cotoveloD, maoD.
 */
class Pose(vararg xy: Float) {
    val p: List<Offset> = xy.toList().chunked(2).map { Offset(it[0], it[1]) }

    fun lerp(o: Pose, t: Float): List<Offset> = p.zip(o.p) { a, b -> a + (b - a) * t }
}

enum class Anim(val a: Pose, val b: Pose, val ms: Int) {
    AGACHAMENTO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 60f, 32f, 72f, 32f, 60f, 32f, 72f, 32f),
        Pose(57f, 35f, 54f, 45f, 38f, 67f, 60f, 70f, 52f, 90f, 60f, 70f, 52f, 90f, 64f, 47f, 76f, 47f, 64f, 47f, 76f, 47f),
        1400,
    ),
    FLEXAO(
        Pose(20f, 56f, 30f, 62f, 60f, 73f, 74f, 80f, 88f, 88f, 74f, 80f, 88f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        Pose(20f, 74f, 30f, 79f, 60f, 82f, 74f, 85f, 88f, 88f, 74f, 85f, 88f, 88f, 42f, 80f, 30f, 88f, 42f, 80f, 30f, 88f),
        1300,
    ),
    REMADA(
        Pose(73f, 35f, 64f, 40f, 40f, 56f, 47f, 72f, 44f, 90f, 47f, 72f, 44f, 90f, 64f, 55f, 64f, 69f, 64f, 55f, 64f, 69f),
        Pose(73f, 35f, 64f, 40f, 40f, 56f, 47f, 72f, 44f, 90f, 47f, 72f, 44f, 90f, 50f, 44f, 59f, 56f, 50f, 44f, 59f, 56f),
        1300,
    ),
    DESENVOLVIMENTO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 60f, 36f, 57f, 24f, 60f, 36f, 57f, 24f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 55f, 16f, 54f, 4f, 55f, 16f, 54f, 4f),
        1400,
    ),
    ROSCA(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 59f, 31f, 51f, 42f, 59f, 31f),
        1200,
    ),
    AFUNDO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 54f, 72f, 52f, 90f, 48f, 72f, 46f, 90f, 50f, 42f, 50f, 56f, 50f, 42f, 50f, 56f),
        Pose(50f, 31f, 50f, 42f, 48f, 67f, 66f, 72f, 68f, 90f, 38f, 86f, 26f, 90f, 50f, 55f, 50f, 68f, 50f, 55f, 50f, 68f),
        1500,
    ),
    TERRA_ROMENO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 52f, 42f, 53f, 56f, 52f, 42f, 53f, 56f),
        Pose(75f, 41f, 66f, 45f, 42f, 55f, 49f, 72f, 47f, 90f, 49f, 72f, 47f, 90f, 64f, 58f, 60f, 72f, 64f, 58f, 60f, 72f),
        1600,
    ),
    PRANCHA(
        Pose(20f, 66f, 30f, 72f, 60f, 76f, 74f, 82f, 88f, 88f, 74f, 82f, 88f, 88f, 30f, 88f, 42f, 88f, 30f, 88f, 42f, 88f),
        Pose(20f, 65f, 30f, 71f, 60f, 74f, 74f, 81f, 88f, 88f, 74f, 81f, 88f, 88f, 30f, 88f, 42f, 88f, 30f, 88f, 42f, 88f),
        1800,
    ),
    POLICHINELO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 41f, 41f, 54f, 57f, 41f, 59f, 54f),
        Pose(50f, 14f, 50f, 25f, 50f, 52f, 40f, 70f, 31f, 88f, 60f, 70f, 69f, 88f, 37f, 19f, 43f, 6f, 63f, 19f, 57f, 6f),
        650,
    ),
    PONTE(
        Pose(14f, 83f, 24f, 86f, 52f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 36f, 88f, 48f, 88f, 36f, 88f, 48f, 88f),
        Pose(14f, 83f, 24f, 84f, 52f, 66f, 69f, 64f, 80f, 88f, 69f, 64f, 80f, 88f, 36f, 88f, 48f, 88f, 36f, 88f, 48f, 88f),
        1400,
    ),
    ELEVACAO_LATERAL(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 42f, 42f, 56f, 57f, 42f, 58f, 56f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 36f, 31f, 23f, 30f, 64f, 31f, 77f, 30f),
        1400,
    ),
    TRICEPS(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 12f, 42f, 24f, 54f, 12f, 42f, 24f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 12f, 55f, 0f, 54f, 12f, 55f, 0f),
        1300,
    ),
    SWING(
        Pose(70f, 37f, 62f, 41f, 41f, 58f, 51f, 72f, 49f, 90f, 51f, 72f, 49f, 90f, 57f, 54f, 49f, 67f, 57f, 54f, 49f, 67f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 32f, 75f, 32f, 62f, 32f, 75f, 32f),
        900,
    ),
    ABDOMINAL(
        Pose(16f, 82f, 25f, 85f, 52f, 86f, 66f, 69f, 78f, 88f, 66f, 69f, 78f, 88f, 22f, 76f, 16f, 74f, 22f, 76f, 16f, 74f),
        Pose(29f, 70f, 34f, 77f, 52f, 86f, 66f, 69f, 78f, 88f, 66f, 69f, 78f, 88f, 31f, 66f, 25f, 66f, 31f, 66f, 25f, 66f),
        1300,
    ),
    ESCALADOR(
        Pose(20f, 57f, 30f, 63f, 58f, 70f, 48f, 76f, 56f, 88f, 74f, 80f, 88f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        Pose(20f, 57f, 30f, 63f, 58f, 70f, 74f, 80f, 88f, 88f, 48f, 76f, 56f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        500,
    ),
    AGACHAMENTO_BARRA(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 44f, 36f, 47f, 27f, 44f, 36f, 47f, 27f),
        Pose(57f, 35f, 54f, 45f, 38f, 67f, 60f, 70f, 52f, 90f, 60f, 70f, 52f, 90f, 48f, 53f, 52f, 44f, 48f, 53f, 52f, 44f),
        1500,
    ),
    SUPINO_CHAO(
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 34f, 88f, 34f, 74f, 34f, 88f, 34f, 74f),
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 32f, 72f, 32f, 58f, 32f, 72f, 32f, 58f),
        1300,
    ),
    PULO(
        Pose(50f, 22f, 50f, 33f, 50f, 58f, 55f, 73f, 50f, 90f, 55f, 73f, 50f, 90f, 45f, 45f, 41f, 56f, 45f, 45f, 41f, 56f),
        Pose(50f, 9f, 50f, 20f, 50f, 47f, 51f, 64f, 50f, 80f, 51f, 64f, 50f, 80f, 55f, 13f, 58f, 3f, 55f, 13f, 58f, 3f),
        450,
    ),
    CORRIDA(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 62f, 58f, 60f, 75f, 52f, 72f, 50f, 90f, 42f, 39f, 47f, 49f, 58f, 39f, 62f, 29f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 62f, 58f, 60f, 75f, 58f, 39f, 62f, 29f, 42f, 39f, 47f, 49f),
        330,
    ),
    MIRA(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 30f, 74f, 30f, 62f, 30f, 74f, 30f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 31f, 74f, 31.5f, 62f, 31f, 74f, 31.5f),
        900,
    ),
    EQUILIBRIO(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 51f, 72f, 50f, 90f, 62f, 62f, 60f, 78f, 40f, 34f, 29f, 38f, 60f, 34f, 71f, 38f),
        Pose(51f, 17f, 51f, 28f, 50f, 55f, 51f, 72f, 50f, 90f, 62f, 63f, 60f, 79f, 40f, 32f, 29f, 35f, 60f, 36f, 71f, 41f),
        1600,
    ),
    REFLEXO(
        Pose(50f, 18f, 50f, 29f, 50f, 55f, 54f, 72f, 56f, 90f, 46f, 72f, 44f, 90f, 58f, 40f, 60f, 30f, 56f, 42f, 60f, 32f),
        Pose(51f, 18f, 51f, 29f, 50f, 55f, 54f, 72f, 56f, 90f, 46f, 72f, 44f, 90f, 64f, 30f, 78f, 29f, 56f, 42f, 60f, 32f),
        600,
    ),
    RESPIRA(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 15.5f, 50f, 26.5f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 40f, 58f, 52f, 54f, 40f, 58f, 52f),
        4000,
    ),
}

/** Boneco neon em loop entre as poses A e B. */
@Composable
fun Boneco(
    anim: Anim,
    halter: Boolean,
    modifier: Modifier = Modifier,
    rodando: Boolean = true,
    cor: Color = Gta.Forca,
    barra: Boolean = false,
) {
    val trans = rememberInfiniteTransition(label = "boneco")
    val t by trans.animateFloat(
        initialValue = 0f,
        targetValue = if (rodando) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(anim.ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )
    val brilho by trans.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "brilho",
    )

    Canvas(modifier) {
        val pts = anim.a.lerp(anim.b, t)
        val lado = size.minDimension
        val ox = (size.width - lado) / 2
        val oy = (size.height - lado) / 2
        fun P(i: Int) = Offset(ox + pts[i].x / 100f * lado, oy + pts[i].y / 100f * lado)

        // chao com degrade
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, Gta.Divisor, Gta.Divisor, Color.Transparent), ox, ox + lado),
            Offset(ox, oy + lado * 0.905f),
            Offset(ox + lado, oy + lado * 0.905f),
            strokeWidth = lado * 0.012f,
        )

        val ossos = listOf(1 to 2, 2 to 3, 3 to 4, 2 to 5, 5 to 6, 1 to 7, 7 to 8, 1 to 9, 9 to 10)
        val grosso = lado * 0.055f
        // membros de tras (lado D) mais escuros, pra dar profundidade
        val tras = setOf(2 to 5, 5 to 6, 1 to 9, 9 to 10)
        for (camada in 0..1) {
            for (o in ossos) {
                val atras = o in tras
                val c = if (atras) cor.copy(alpha = 0.45f) else cor
                if (camada == 0) {
                    drawLine(c.copy(alpha = 0.12f * brilho), P(o.first), P(o.second), grosso * 2f, StrokeCap.Round)
                } else {
                    drawLine(c, P(o.first), P(o.second), grosso, StrokeCap.Round)
                    if (!atras) {
                        drawLine(Color.White.copy(alpha = 0.35f), P(o.first), P(o.second), grosso * 0.25f, StrokeCap.Round)
                    }
                }
            }
        }
        val cab = P(0)
        drawCircle(cor.copy(alpha = 0.12f * brilho), lado * 0.08f, cab)
        drawCircle(cor, lado * 0.058f, cab)

        if (halter) {
            desenharHalter(P(10), P(9), lado, Gta.Cinza)
            desenharHalter(P(8), P(7), lado, Gta.Branco)
        }
        if (barra) {
            desenharBarra(P(8), lado)
        }
    }
}

private fun DrawScope.desenharHalter(mao: Offset, cotovelo: Offset, lado: Float, cor: Color) {
    // barra perpendicular ao antebraco
    val ang = atan2(mao.y - cotovelo.y, mao.x - cotovelo.x) + (Math.PI / 2).toFloat()
    val d = Offset(cos(ang), sin(ang)) * (lado * 0.06f)
    drawLine(Gta.Cinza, mao - d, mao + d, lado * 0.018f, StrokeCap.Round)
    drawCircle(cor, lado * 0.03f, mao - d)
    drawCircle(cor, lado * 0.03f, mao + d)
}

/** Barra vista de lado: so a anilha na ponta, centrada na mao. */
private fun DrawScope.desenharBarra(mao: Offset, lado: Float) {
    drawCircle(Gta.Cinza.copy(alpha = 0.35f), lado * 0.085f, mao)
    drawCircle(Gta.Branco, lado * 0.085f, mao, style = androidx.compose.ui.graphics.drawscope.Stroke(lado * 0.016f))
    drawCircle(Gta.Branco, lado * 0.022f, mao)
}
