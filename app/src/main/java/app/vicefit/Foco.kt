package app.vicefit

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.random.Random

/** Como cada exercicio da categoria Foco roda: cada um tem tela propria. */
sealed interface Foco {
    /** Braco esticado parado: so conta o tempo com o ponto dentro da mira. */
    data object Mira : Foco

    /** Num pe so: o tempo para quando o corpo sai do eixo. */
    data object Equilibrio : Foco

    /** Alvo em hora aleatoria; mede a reacao em ms. Isca (vermelha) nao pode ser tocada. */
    data object Reflexo : Foco

    /** Respiracao caixa guiada: inspira, segura, solta, segura. */
    data object Respiracao : Foco

    /** Prender o ar sentado, depois de 3 respiracoes guiadas. */
    data object Folego : Foco
}

/** Numeros do treino de foco por nivel. */
object FocoRegras {
    /** Raio da mira em graus: 7 no nivel 1, aperta 0,15 por nivel ate 2,5. */
    fun tolMira(nivel: Int): Float = max(2.5f, 7f - 0.15f * (nivel - 1))

    /** Quanto o tronco pode inclinar no equilibrio: 12 graus no nivel 1, ate 5. */
    fun tolEquilibrio(nivel: Int): Float = max(5f, 12f - 0.25f * (nivel - 1))

    /** Tremor maximo (aceleracao sem gravidade, media de 0,25 s) em m/s2. */
    const val ACEL_MIRA = 1.5f
    const val ACEL_EQUILIBRIO = 3f

    /** Segundos de cada fase da respiracao caixa (bate com o nome da faixa). */
    fun segundosFase(nivel: Int): Int = when {
        nivel >= 20 -> 6
        nivel >= 10 -> 5
        else -> 4
    }

    val FASES = listOf("Inspira", "Segura", "Solta", "Segura")

    /** Fase (0..3) e fracao dentro dela, [t] segundos depois do inicio. */
    fun fase(t: Float, seg: Int): Pair<Int, Float> {
        val noCiclo = t % (4f * seg)
        val i = floor(noCiclo / seg).toInt().coerceIn(0, 3)

        return i to (noCiclo - i * seg) / seg
    }

    fun ciclosCompletos(t: Float, seg: Int): Int = floor(t / (4f * seg)).toInt()

    /** Tamanho do circulo da respiracao (0,35 vazio .. 1 cheio). */
    fun raioRespiracao(fase: Int, f: Float): Float = when (fase) {
        0 -> 0.35f + 0.65f * f
        1 -> 1f
        2 -> 1f - 0.65f * f
        else -> 0.35f
    }

    /** Tempo pra reagir ao alvo: 1500 ms no nivel 1, cai 25 por nivel ate 600. */
    fun janelaReflexo(nivel: Int): Long = max(600, 1500 - (nivel - 1) * 25).toLong()

    /** Isca aparece a partir do nivel 8, 1 em cada 4 alvos. */
    fun ehIsca(nivel: Int, rnd: Random): Boolean = nivel >= 8 && rnd.nextFloat() < 0.25f

    /** Espera aleatoria antes do alvo, pra nao dar pra adivinhar. */
    fun espera(rnd: Random): Long = 1200L + rnd.nextLong(2600L)

    /** Respiracoes guiadas antes de prender o ar. */
    const val RESPIRACOES_FOLEGO = 3
    const val FASE_FOLEGO_S = 4
}

/**
 * Mede o quanto o braco/corpo saiu do lugar. Referencia = media da gravidade no primeiro [calibracao] s; depois, desvio = angulo entre a gravidade atual e a referencia. Estavel = desvio dentro de [tolGraus] e tremor (|aceleracao - gravidade| suavizado) abaixo de [tolAcel].
 */
class Estabilidade(val tolGraus: Float, val tolAcel: Float, val calibracao: Float = 1.2f) {
    private var t0 = -1f
    private var tAnt = 0f
    private val soma = FloatArray(3)
    private var ref: FloatArray? = null

    val calibrado get() = ref != null
    var desvio = 0f
        private set
    var tremor = 0f
        private set
    var estavel = false
        private set

    /** Deslocamento do ponto da mira em graus (eixos x/y do relogio), com o tremor por cima. */
    var dx = 0f
        private set
    var dy = 0f
        private set

    fun amostra(t: Float, ax: Float, ay: Float, az: Float, gx: Float, gy: Float, gz: Float) {
        if (t0 < 0f) {
            t0 = t
            tAnt = t
        }
        val dt = (t - tAnt).coerceIn(0f, 0.1f)
        tAnt = t
        val gn = sqrt(gx * gx + gy * gy + gz * gz)
        if (gn < 1f) {
            return
        }
        val ux = gx / gn
        val uy = gy / gn
        val uz = gz / gn
        val r = ref
        if (r == null) {
            soma[0] += ux; soma[1] += uy; soma[2] += uz
            if (t - t0 >= calibracao) {
                val n = sqrt(soma[0] * soma[0] + soma[1] * soma[1] + soma[2] * soma[2])
                ref = floatArrayOf(soma[0] / n, soma[1] / n, soma[2] / n)
            }

            return
        }
        val lx = ax - gx
        val ly = ay - gy
        val lz = az - gz
        val lin = sqrt(lx * lx + ly * ly + lz * lz)
        tremor += (lin - tremor) * (dt / (0.25f + dt))
        val cs = (ux * r[0] + uy * r[1] + uz * r[2]).coerceIn(-1f, 1f)
        desvio = (acos(cs) * 180.0 / PI).toFloat()
        dx = (ux - r[0]) * GRAUS + lx * 1.5f
        dy = (uy - r[1]) * GRAUS + ly * 1.5f
        estavel = desvio <= tolGraus && tremor <= tolAcel
    }

    private companion object {
        const val GRAUS = (180.0 / PI).toFloat()
    }
}
