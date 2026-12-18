package app.vicefit

import org.junit.Test
import java.io.File

/**
 * Repassa as series puxadas do relogio (sensores-reais/, fora do git) pelo contador atual. So gera app/build/replay-real.csv para comparar; quem trava regressao e o GoldTest.
 */
class ReplayRealTest {
    @Test
    fun replay() {
        val dir = File("../sensores-reais/sensores")
        if (!dir.isDirectory) {
            return
        }
        val out = StringBuilder("arquivo;contou_antes;contou_agora;tempos\n")
        dir.listFiles()!!.filter { it.name.endsWith(".csv") }.sortedBy { it.name }.forEach { f ->
            val g = Gravacao(f)
            val det = Catalogo.deteccoes[g.exercicio] ?: return@forEach
            val tempos = g.replay(det).joinToString(" ") { "%.1f".format(java.util.Locale.US, it) }
            out.append("${f.name};${g.contouNoRelogio};${tempos.split(" ").count { it.isNotEmpty() }};$tempos\n")
        }
        File("build/replay-real.csv").writeText(out.toString())
    }
}
