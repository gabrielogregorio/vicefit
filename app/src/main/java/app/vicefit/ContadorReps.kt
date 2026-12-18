package app.vicefit

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.max
import kotlin.math.sqrt

/** Como o sensor reconhece uma repeticao do exercicio. */
sealed interface Deteccao {
    /**
     * Pulso sobe e desce (agachamento, remada, desenvolvimento...). Cada rep tem um lobo positivo de aceleracao vertical no ponto mais baixo (frear a descida + empurrar a subida). [minimo] em m/s2 e o limiar mais baixo aceito.
     */
    data class Vertical(
        val minimo: Float,
        /** Fracao do pico medio que um lobo precisa pra contar. */
        val relativo: Float = 0.45f,
        /** Menor intervalo aceito entre reps, em s. */
        val intervalo: Float = 0.95f,
    ) : Deteccao

    /** Antebraco gira (rosca, elevacao lateral...). Angulo da gravidade contra a posicao inicial. */
    data class Angulo(val alto: Float, val baixo: Float) : Deteccao

    /** Passada: cada pouso e um pico de aceleracao. [minimo] em m/s2. */
    data class Impacto(val minimo: Float) : Deteccao

    /**
     * Pulo: conta o voo, nao o pico. Impulso e pouso sao dois picos parecidos (contava dobrado); no ar o relogio cai livre e a aceleracao vertical fica perto de -g. Um voo de pelo menos [vooMin] s = um pulo. Medido nas series reais: voo de 0,38 a 0,47 s, agachadinha antes do pulo no maximo 0,16 s.
     */
    data class Salto(val vooMin: Float) : Deteccao
}

/**
 * Contador de repeticoes por acelerometro + vetor de gravidade (este ja vem fundido com o giroscopio pelo Android). Sem dependencia de Android: recebe amostras e devolve o total.
 *
 * Uma rep por vez: cada contagem exige o ciclo inteiro do movimento, braco parado desarma o gatilho (pausa no meio nao vira rep extra) e, depois das primeiras reps, a trava entre uma e outra acompanha o ritmo da pessoa.
 */
class ContadorReps(
    private val modo: Deteccao,
    private val calibracao: Float = 0.8f,
    private val intervaloMin: Float = when (modo) {
        is Deteccao.Impacto -> 0.22f
        is Deteccao.Salto -> 0.3f
        else -> 0.7f
    },
) {
    var reps = 0
        private set

    /** Ultimo valor do sinal usado (m/s2 no vertical/impacto, graus no angulo). Pra desenhar o grafico. */
    var sinal = 0f
        private set

    /** 0..1: quanto do caminho ate o proximo gatilho. Pra feedback visual. */
    var carga = 0f
        private set

    val calibrado get() = refPronto

    private var t0 = -1f
    private var tAnterior = -1f
    private var ultimaRep = -10f

    // ritmo: ultimos intervalos entre reps (so no vertical, onde mora o rep dobrado)
    private val intervalos = ArrayDeque<Float>()

    // filtros do vertical
    private var lento = 0f
    private var rapido = 0f
    private var inicioFiltro = true
    private var paradoDesde = -1f

    // referencia de repouso (angulo)
    private val ref = FloatArray(3)
    private var nRef = 0
    private var refPronto = false
    private val gFilt = FloatArray(3)
    private var gIni = true

    // maquina de estados
    private var armado = false
    private var dentro = false
    private var pico = 0f
    private var picoMedio = 0f
    private var vale = 0f
    private var valeMedio = 0f

    fun amostra(t: Float, ax: Float, ay: Float, az: Float, gx: Float, gy: Float, gz: Float): Boolean {
        if (t0 < 0f) {
            t0 = t
            tAnterior = t
        }
        val dt = (t - tAnterior).coerceIn(0.001f, 0.1f)
        tAnterior = t
        val decorrido = t - t0

        // gravidade suavizada (4 Hz)
        val aG = alfa(dt, 4f)
        if (gIni) {
            gFilt[0] = gx; gFilt[1] = gy; gFilt[2] = gz
            gIni = false
        } else {
            gFilt[0] += aG * (gx - gFilt[0])
            gFilt[1] += aG * (gy - gFilt[1])
            gFilt[2] += aG * (gz - gFilt[2])
        }
        val gn = norma(gFilt[0], gFilt[1], gFilt[2]).coerceAtLeast(0.1f)
        val ux = gFilt[0] / gn
        val uy = gFilt[1] / gn
        val uz = gFilt[2] / gn

        if (decorrido < calibracao) {
            ref[0] += ux; ref[1] += uy; ref[2] += uz
            nRef++

            return false
        }
        if (!refPronto) {
            val n = norma(ref[0], ref[1], ref[2]).coerceAtLeast(1e-6f)
            ref[0] /= n; ref[1] /= n; ref[2] /= n
            refPronto = true
        }

        return when (modo) {
            is Deteccao.Vertical -> passoVertical(t, dt, ax - gx, ay - gy, az - gz, ux, uy, uz, modo)
            is Deteccao.Angulo -> passoAngulo(t, ux, uy, uz, modo)
            is Deteccao.Impacto -> passoImpacto(t, dt, ax - gx, ay - gy, az - gz, modo)
            is Deteccao.Salto -> passoSalto(t, dt, ax - gx, ay - gy, az - gz, ux, uy, uz, modo)
        }
    }

    private fun passoVertical(
        t: Float, dt: Float,
        lx: Float, ly: Float, lz: Float,
        ux: Float, uy: Float, uz: Float,
        m: Deteccao.Vertical,
    ): Boolean {
        // aceleracao linear projetada no eixo da gravidade: positivo = pra cima
        val v = lx * ux + ly * uy + lz * uz
        if (inicioFiltro) {
            lento = v
            rapido = v
            inicioFiltro = false
        }
        rapido += alfa(dt, 2.5f) * (v - rapido) // passa-baixa: tira tremor
        val alto = max(m.minimo, picoMedio * m.relativo)

        // braco parado: a linha de base encosta no sinal (sem rebote do filtro) e o gatilho desarma
        if (abs(rapido - lento) < m.minimo * 0.35f) {
            if (paradoDesde < 0f) {
                paradoDesde = t
            }
        } else {
            paradoDesde = -1f
        }
        val parado = paradoDesde >= 0f && t - paradoDesde > 0.4f
        if (parado) {
            lento += alfa(dt, 3f) * (v - lento)
            if (!dentro) {
                armado = false
                vale = 0f
            }
        } else {
            lento += alfa(dt, 0.15f) * (v - lento) // linha de base: tira deriva
        }
        val s = rapido - lento
        sinal = s
        carga = (s / alto).coerceIn(0f, 1f)

        // precisa de uma fase de descida de verdade (aceleracao pra baixo) antes de cada lobo positivo; o rebote logo depois de uma rep e pequeno perto do pico dela: nao arma
        val arme = max(max(alto * 0.5f, valeMedio * 0.45f), picoMedio * 0.35f)
        if (!dentro && s < 0f) {
            vale = max(vale, -s)
            if (-s > arme) {
                armado = true
            }
        }
        if (armado && !dentro && s > alto) {
            dentro = true
            pico = s
        }
        if (dentro) {
            pico = max(pico, s)
            if (s < alto * 0.5f) {
                dentro = false
                armado = false
                val valeDaRep = vale
                vale = 0f
                val contou = registrar(t, pico)
                if (contou) {
                    valeMedio = if (valeMedio == 0f) valeDaRep else valeMedio * 0.7f + valeDaRep * 0.3f
                }

                return contou
            }
        }

        return false
    }

    private var angMin = Float.MAX_VALUE

    /**
     * Angulo relativo: sobe [Deteccao.Angulo.alto] graus a partir do ponto mais baixo recente e desce (alto - baixo) a partir do pico = 1 rep. Nao exige voltar a posicao da calibracao: no abdominal real o repouso escorregou de 4 para 50 graus no meio da serie e travava tudo.
     */
    private fun passoAngulo(t: Float, ux: Float, uy: Float, uz: Float, m: Deteccao.Angulo): Boolean {
        val cos = (ux * ref[0] + uy * ref[1] + uz * ref[2]).coerceIn(-1f, 1f)
        val graus = (acos(cos) * 180.0 / PI).toFloat()
        sinal = graus
        val volta = m.alto - m.baixo
        if (!dentro) {
            angMin = minOf(angMin, graus)
            carga = ((graus - angMin) / m.alto).coerceIn(0f, 1f)
            if (graus - angMin > m.alto) {
                dentro = true
                pico = graus
            }

            return false
        }
        pico = max(pico, graus)
        carga = 1f - ((pico - graus) / volta).coerceIn(0f, 1f)
        if (pico - graus > volta) {
            dentro = false
            angMin = graus
            val subida = pico

            return registrar(t, subida)
        }

        return false
    }

    private fun passoImpacto(t: Float, dt: Float, lx: Float, ly: Float, lz: Float, m: Deteccao.Impacto): Boolean {
        // modulo da aceleracao linear, alisado a 8 Hz: cada pouso vira um pico
        val mag = norma(lx, ly, lz)
        if (inicioFiltro) {
            rapido = mag
            inicioFiltro = false
        }
        rapido += alfa(dt, 8f) * (mag - rapido)
        val s = rapido
        sinal = s
        val alto = max(m.minimo, picoMedio * 0.5f)
        carga = (s / alto).coerceIn(0f, 1f)
        if (!armado && s < alto * 0.45f) {
            armado = true
        }
        if (armado && !dentro && s > alto) {
            dentro = true
            pico = s
        }
        if (dentro) {
            pico = max(pico, s)
            if (s < alto * 0.6f) {
                dentro = false
                armado = s < alto * 0.45f

                return registrar(t, pico)
            }
        }

        return false
    }

    private var inicioVoo = -1f

    private fun passoSalto(
        t: Float, dt: Float,
        lx: Float, ly: Float, lz: Float,
        ux: Float, uy: Float, uz: Float,
        m: Deteccao.Salto,
    ): Boolean {
        val v = lx * ux + ly * uy + lz * uz
        if (inicioFiltro) {
            rapido = v
            inicioFiltro = false
        }
        rapido += alfa(dt, 8f) * (v - rapido)
        val s = rapido
        sinal = s
        // no ar: aceleracao vertical abaixo de -0,6 g; sai do ar quando volta acima de -0,35 g
        if (inicioVoo < 0f && s < -5.9f) {
            inicioVoo = t
        }
        carga = if (inicioVoo < 0f) 0f else ((t - inicioVoo) / m.vooMin).coerceIn(0f, 1f)
        if (inicioVoo >= 0f && s > -3.4f) {
            val voo = t - inicioVoo
            inicioVoo = -1f
            if (voo >= m.vooMin) {
                return registrar(t, voo)
            }
        }

        return false
    }

    /** Trava entre reps: base do exercicio (0,95 s padrao) e, com ritmo conhecido, no minimo 40% da mediana dos ultimos intervalos (so no vertical). */
    private fun trava(): Float {
        if (modo !is Deteccao.Vertical) {
            return intervaloMin
        }
        val base = max(intervaloMin, modo.intervalo)
        // sem ritmo conhecido ainda: nas series reais gravadas, rep legitima nunca veio em menos de 1 s e o rep dobrado (entrar na posicao, rebote no terra) veio sempre entre 0,7 e 0,9 s
        if (intervalos.size < 3) {
            return base
        }
        val ord = intervalos.sorted()

        // nunca abaixo da base: rep falsa encurta a mediana e nao pode abrir a porta pra mais rep falsa
        return max(base, ord[ord.size / 2] * 0.4f)
    }

    private fun registrar(t: Float, valorPico: Float): Boolean {
        val desde = t - ultimaRep
        if (desde < trava()) {
            return false
        }
        if (reps > 0) {
            intervalos.addLast(desde)
            if (intervalos.size > 5) {
                intervalos.removeFirst()
            }
        }
        ultimaRep = t
        reps++
        picoMedio = if (picoMedio == 0f) valorPico else picoMedio * 0.7f + valorPico * 0.3f

        return true
    }

    fun corrigir(delta: Int) {
        reps = (reps + delta).coerceAtLeast(0)
    }

    private fun alfa(dt: Float, fc: Float): Float {
        val rc = 1f / (2f * PI.toFloat() * fc)

        return dt / (rc + dt)
    }

    private fun norma(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)
}
