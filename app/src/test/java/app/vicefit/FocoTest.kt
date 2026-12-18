package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class FocoTest {
    /** Alimenta [s] segundos a 50 Hz com o braco inclinado [graus(t)] em torno do eixo x e tremor [ruido]. */
    private fun rodar(e: Estabilidade, s: Float, ruido: Float = 0.02f, graus: (Float) -> Float): List<Boolean> {
        val rnd = Random(7)
        val estados = mutableListOf<Boolean>()
        var t = 0f
        while (t < s) {
            val a = graus(t) * PI.toFloat() / 180f
            val gy = 9.81f * cos(a)
            val gz = 9.81f * sin(a)
            val nx = (rnd.nextFloat() - 0.5f) * 2f * ruido
            e.amostra(t, nx, gy + nx, gz - nx, 0f, gy, gz)
            if (e.calibrado) {
                estados += e.estavel
            }
            t += 0.02f
        }

        return estados
    }

    @Test
    fun miraParadaFicaDentro() {
        val e = Estabilidade(FocoRegras.tolMira(1), FocoRegras.ACEL_MIRA)
        val estados = rodar(e, 10f) { 0f }

        assertTrue(estados.drop(20).all { it })
    }

    @Test
    fun bracoCaindoSaiDaMira() {
        val e = Estabilidade(FocoRegras.tolMira(1), FocoRegras.ACEL_MIRA)
        // depois de 3 s o braco cai 2 graus por segundo
        rodar(e, 10f) { t -> if (t < 3f) 0f else (t - 3f) * 2f }

        assertFalse(e.estavel)
        assertTrue(e.desvio > 10f)
    }

    @Test
    fun tremidaForteSaiDaMira() {
        val e = Estabilidade(FocoRegras.tolMira(1), FocoRegras.ACEL_MIRA)
        val estados = rodar(e, 6f, ruido = 4f) { 0f }

        assertTrue(estados.takeLast(50).none { it })
    }

    @Test
    fun equilibrioAceitaBalancoPequeno() {
        val e = Estabilidade(FocoRegras.tolEquilibrio(1), FocoRegras.ACEL_EQUILIBRIO)
        val estados = rodar(e, 12f, ruido = 0.3f) { t -> 4f * sin(t * 2f) }

        assertTrue(estados.drop(20).all { it })
    }

    @Test
    fun toleranciaApertaComNivel() {
        assertEquals(7f, FocoRegras.tolMira(1), 0.001f)
        assertTrue(FocoRegras.tolMira(20) < FocoRegras.tolMira(10))
        assertEquals(2.5f, FocoRegras.tolMira(99), 0.001f)
        assertEquals(5f, FocoRegras.tolEquilibrio(99), 0.001f)
        assertEquals(600L, FocoRegras.janelaReflexo(99))
    }

    @Test
    fun respiracaoCaixa() {
        val seg = FocoRegras.segundosFase(1)
        assertEquals(4, seg)
        assertEquals(0 to 0.5f, FocoRegras.fase(2f, seg))
        assertEquals(2, FocoRegras.fase(9f, seg).first)
        assertEquals(3, FocoRegras.fase(15.9f, seg).first)
        assertEquals(0, FocoRegras.fase(16.1f, seg).first)
        assertEquals(1, FocoRegras.ciclosCompletos(16.1f, seg))
        assertEquals(1f, FocoRegras.raioRespiracao(1, 0.3f), 0.001f)
        assertEquals(5, FocoRegras.segundosFase(10))
        assertEquals(6, FocoRegras.segundosFase(20))
    }

    @Test
    fun iscaSoDepoisDoNivel8() {
        val rnd = Random(1)
        assertTrue((1..200).none { FocoRegras.ehIsca(7, rnd) })
        val iscas = (1..2000).count { FocoRegras.ehIsca(8, rnd) }
        assertTrue(iscas in 400..600)
    }

    @Test
    fun categoriaFocoCompleta() {
        val foco = Catalogo.daCategoria(Categoria.FOCO)
        assertEquals(setOf("mira", "equilibrio", "reflexo", "respiracao", "folego"), foco.map { it.id }.toSet())
        assertTrue(foco.all { it.foco != null && it.deteccao == null })
        assertEquals(Catalogo.todos.size, Catalogo.todos.map { it.id }.toSet().size)
    }
}
