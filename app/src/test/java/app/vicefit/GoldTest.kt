package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Versao gold (2026-12-18): series reais gravadas no relogio com o app aprovado. O contador atual tem que repetir, serie por serie, a contagem que o relogio deu ao vivo. Mexeu em ContadorReps ou nos parametros de Catalogo.deteccoes e quebrou aqui? E regressao.
 */
class GoldTest {
    private val gravacoes = File(javaClass.getResource("/gold")!!.toURI())
        .listFiles()!!
        .filter { it.name.endsWith(".csv.gz") }
        .sortedBy { it.name }
        .map(::Gravacao)

    @Test
    fun contagemIgualAoRelogio() {
        val erros = gravacoes.mapNotNull { g ->
            val det = Catalogo.deteccoes[g.exercicio] ?: return@mapNotNull "${g.arquivo.name}: exercicio sem deteccao"
            val agora = g.replay(det).size
            if (agora == g.contouNoRelogio) {
                return@mapNotNull null
            }

            "${g.arquivo.name}: relogio ${g.contouNoRelogio}, agora $agora"
        }

        assertEquals("Series fora do gold:\n" + erros.joinToString("\n"), 0, erros.size)
    }

    @Test
    fun todoExercicioContadoTemGold() {
        val cobertos = gravacoes.map { it.exercicio }.toSet()
        val faltando = Catalogo.deteccoes.keys - cobertos

        assertTrue("Exercicios com sensor sem serie gold: $faltando", faltando.isEmpty())
    }

    @Test
    fun deteccaoSoParaExercicioDoCatalogo() {
        val ids = Catalogo.todos.map { it.id }.toSet()
        val orfas = Catalogo.deteccoes.keys - ids

        assertTrue("Deteccao para id inexistente: $orfas", orfas.isEmpty())
    }
}
