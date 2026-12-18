package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Sinais sinteticos a 50 Hz: relogio no pulso, gravidade em +y quando o braco esta parado. */
class ContadorRepsTest {
    private val g = 9.81f
    private val hz = 50f

    /** Agachamento: pulso desce [amp] m e volta, [reps] vezes com periodo [periodo]. */
    private fun vertical(reps: Int, periodo: Float, amp: Float, ruido: Float, seed: Long = 1): Int {
        val c = ContadorReps(Deteccao.Vertical(0.3f))
        val rnd = Random(seed)
        val w = 2 * PI.toFloat() / periodo
        val total = 1.5f + reps * periodo + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 1.5f
            // posicao y = -amp/2 * (1 - cos(w t)) => aceleracao = -amp/2 * w^2 * cos(w t)
            val a = if (tm in 0f..reps * periodo) -amp / 2 * w * w * cos(w * tm) else 0f
            val n = { (rnd.nextGaussian() * ruido).toFloat() }
            c.amostra(t, n(), g + a + n(), n(), 0f, g, 0f)
            i++
        }

        return c.reps
    }

    /** Rosca: antebraco gira [graus] e volta; gravidade gira no plano yz. */
    private fun angulo(reps: Int, periodo: Float, graus: Float, ruido: Float): Int {
        val c = ContadorReps(Deteccao.Angulo(55f, 25f))
        val rnd = Random(2)
        val w = 2 * PI.toFloat() / periodo
        val total = 1.5f + reps * periodo + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 1.5f
            val th = if (tm in 0f..reps * periodo) graus / 2 * (1 - cos(w * tm)) else 0f
            val r = Math.toRadians(th.toDouble())
            val gy = (g * cos(r)).toFloat()
            val gz = (g * sin(r)).toFloat()
            val n = { (rnd.nextGaussian() * ruido).toFloat() }
            c.amostra(t, n(), gy + n(), gz + n(), 0f, gy, gz)
            i++
        }

        return c.reps
    }

    @Test fun agachamentoNormal() = assertEquals(8, vertical(8, 2.5f, 0.4f, 0.15f))
    @Test fun agachamentoLento() = assertEquals(6, vertical(6, 3.5f, 0.45f, 0.15f))
    @Test fun agachamentoRapido() = assertEquals(10, vertical(10, 1.6f, 0.35f, 0.2f))
    @Test fun paradoNaoConta() = assertEquals(0, vertical(0, 2.5f, 0f, 0.25f, seed = 9))
    @Test fun roscaNormal() = assertEquals(8, angulo(8, 2.2f, 120f, 0.15f))
    @Test fun roscaParcialNaoConta() = assertEquals(0, angulo(5, 2.2f, 40f, 0.15f))

    /**
     * Remada com pausas: sobe [amp] m, segura em cima, desce, segura embaixo. Cada trecho e meio cosseno (y = d/2 (1 - cos(pi t/T)) => a = d/2 (pi/T)^2 cos(pi t/T)).
     */
    private fun remadaComPausa(reps: Int, amp: Float, pausaCima: Float, pausaBaixo: Float, ruido: Float): Int {
        val c = ContadorReps(Deteccao.Vertical(0.35f), calibracao = 2.6f)
        val rnd = Random(5)
        // (duracao, deslocamento)
        val trechos = mutableListOf(3f to 0f)
        repeat(reps) {
            trechos += 0.8f to amp
            trechos += pausaCima to 0f
            trechos += 0.9f to -amp
            trechos += pausaBaixo to 0f
        }
        trechos += 1.5f to 0f
        var t = 0f
        for ((dur, d) in trechos) {
            var k = 0f
            while (k < dur) {
                val a = if (d == 0f) 0f else d / 2 * (PI.toFloat() / dur).let { it * it } * cos(PI.toFloat() * k / dur)
                val n = { (rnd.nextGaussian() * ruido).toFloat() }
                c.amostra(t, n(), g + a + n(), n(), 0f, g, 0f)
                t += 1 / hz
                k += 1 / hz
            }
        }

        return c.reps
    }

    /** Pulos: pico curto de [forca] m/s2 a cada [periodo] s. */
    private fun impactos(n: Int, periodo: Float, forca: Float, ruido: Float): Int {
        val c = ContadorReps(Deteccao.Impacto(6f), calibracao = 2.6f)
        val rnd = Random(7)
        val total = 3f + n * periodo + 1.5f
        var i = 0
        while (i < total * hz) {
            val t = i / hz
            val tm = t - 3f
            val fase = tm - floor(tm / periodo) * periodo
            val a = if (tm >= 0f && tm < n * periodo && fase < 0.08f) forca * sin(PI.toFloat() * fase / 0.08f) else 0f
            val r = { (rnd.nextGaussian() * ruido).toFloat() }
            c.amostra(t, r(), g + a + r(), r(), 0f, g, 0f)
            i++
        }

        return c.reps
    }

    @Test fun remadaPausaEmbaixo() = assertEquals(8, remadaComPausa(8, 0.3f, 0.2f, 1.5f, 0.15f))
    @Test fun remadaPausaEmCima() = assertEquals(8, remadaComPausa(8, 0.3f, 1.2f, 0.3f, 0.15f))
    @Test fun remadaPausaLonga() = assertEquals(6, remadaComPausa(6, 0.3f, 1.0f, 3f, 0.2f))
    /** Pulo como medido no relogio: agachadinha, impulso +28, voo -10 por [voo] s, pouso +25, pausa. */
    private fun saltos(n: Int, voo: Float, ruido: Float): Int {
        val c = ContadorReps(Deteccao.Salto(0.22f), calibracao = 2.6f)
        val rnd = Random(11)
        val trechos = mutableListOf(3f to 0f)
        repeat(n) {
            trechos += 0.15f to -9f   // agachadinha antes do pulo
            trechos += 0.2f to 28f    // impulso
            trechos += voo to -9.8f   // no ar
            trechos += 0.2f to 25f    // pouso
            trechos += 0.4f to 0f
        }
        trechos += 1.5f to 0f
        var t = 0f
        for ((dur, a) in trechos) {
            var k = 0f
            while (k < dur) {
                val r = { (rnd.nextGaussian() * ruido).toFloat() }
                c.amostra(t, r(), g + a + r(), r(), 0f, g, 0f)
                t += 1 / hz
                k += 1 / hz
            }
        }

        return c.reps
    }

    @Test fun pulos() = assertEquals(12, saltos(12, 0.4f, 0.8f))
    @Test fun agachadinhaNaoEPulo() = assertEquals(0, saltos(0, 0.4f, 0.8f))
    @Test fun corridaParada() = assertEquals(40, impactos(40, 0.33f, 12f, 0.5f))
    @Test fun impactoParadoNaoConta() = assertEquals(0, impactos(0, 0.5f, 0f, 0.6f))
}
