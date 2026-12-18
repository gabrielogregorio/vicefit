package app.vicefit

import java.io.File
import java.util.zip.GZIPInputStream

/** Serie gravada no relogio: CSV t,ax,ay,az,gx,gy,gz,sinal,reps (opcionalmente .gz). */
class Gravacao(val arquivo: File) {
    private val nome = arquivo.name.removeSuffix(".gz").removeSuffix(".csv")

    /** Id do exercicio: 3o campo do nome (data-hora-id-sN-rN). */
    val exercicio: String = nome.split("-")[2]

    /** Nivel na hora da gravacao (-nN), so nas series de foco: a tolerancia depende dele. */
    val nivel: Int? = Regex("-n(\\d+)-r").find(nome)?.groupValues?.get(1)?.toInt()

    /** Quantas reps (ou segundos estaveis, no foco) o relogio contou ao vivo (sufixo -rN). */
    val contouNoRelogio: Int = nome.substringAfterLast("-r").toInt()

    fun linhas(): List<List<Float>> {
        val texto = if (arquivo.name.endsWith(".gz")) {
            GZIPInputStream(arquivo.inputStream()).bufferedReader().readText()
        } else {
            arquivo.readText()
        }

        return texto.lines().drop(1).filter { it.isNotBlank() }.map(::linha)
    }

    /** Passa a serie pelo contador atual; devolve os instantes (s desde o inicio) de cada rep. */
    fun replay(det: Deteccao): List<Float> {
        val c = ContadorReps(det, calibracao = 2.6f)
        val tempos = mutableListOf<Float>()
        var t0 = -1f
        linhas().forEach { v ->
            if (t0 < 0f) {
                t0 = v[0]
            }
            if (c.amostra(v[0], v[1], v[2], v[3], v[4], v[5], v[6])) {
                tempos += v[0] - t0
            }
        }

        return tempos
    }

    /**
     * Passa a serie de mira/equilibrio pela Estabilidade atual. Devolve os segundos estaveis depois do GO (o sensor liga 1,5 s antes dele) e a fracao de amostras que bate com o estado gravado.
     */
    fun replayFoco(foco: Foco, nivel: Int): Pair<Float, Float> {
        val mira = foco == Foco.Mira
        val e = Estabilidade(
            if (mira) FocoRegras.tolMira(nivel) else FocoRegras.tolEquilibrio(nivel),
            if (mira) FocoRegras.ACEL_MIRA else FocoRegras.ACEL_EQUILIBRIO,
        )
        var estavel = 0f
        var iguais = 0
        var tAnt = -1f
        val ls = linhas()
        ls.forEach { v ->
            e.amostra(v[0], v[1], v[2], v[3], v[4], v[5], v[6])
            if (e.estavel == (v[8] == 1f)) {
                iguais += 1
            }
            if (tAnt >= 0f && e.estavel && v[0] >= 1.5f) {
                estavel += v[0] - tAnt
            }
            tAnt = v[0]
        }

        return estavel to iguais / ls.size.toFloat()
    }

    companion object {
        /** Gravacoes antigas sairam com virgula decimal (locale pt-BR): 8 numeros em pares + reps. */
        fun linha(l: String): List<Float> {
            val p = l.split(",")
            if (p.size == 9) {
                return p.map { it.toFloat() }
            }

            return (0 until 8).map { i -> "${p[2 * i]}.${p[2 * i + 1]}".toFloat() } + p[16].toFloat()
        }
    }
}
