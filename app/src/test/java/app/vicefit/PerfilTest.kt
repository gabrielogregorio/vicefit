package app.vicefit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PerfilTest {
    @Test
    fun imcEFaixa() {
        assertEquals(24.69f, Saude.imc(80f, 180)!!, 0.01f)
        assertNull(Saude.imc(0f, 180))
        assertNull(Saude.imc(80f, 0))
        assertEquals("Abaixo do peso", Saude.faixa(18.4f))
        assertEquals("Peso normal", Saude.faixa(18.5f))
        assertEquals("Sobrepeso", Saude.faixa(25f))
        assertEquals("Obesidade grau 1", Saude.faixa(30f))
        assertEquals("Obesidade grau 3", Saude.faixa(40f))
    }

    @Test
    fun gorduraDeurenberg() {
        // homem, IMC 25, 30 anos: 1,2*25 + 0,23*30 - 10,8 - 5,4 = 20,7
        assertEquals(20.7f, Saude.gordura(25f, 30, Sexo.MASCULINO)!!, 0.01f)
        // mulher, mesmo IMC e idade: +10,8
        assertEquals(31.5f, Saude.gordura(25f, 30, Sexo.FEMININO)!!, 0.01f)
        assertNull(Saude.gordura(25f, 30, null))
        assertNull(Saude.gordura(25f, 16, Sexo.MASCULINO))
    }

    @Test
    fun historicoIdaEVolta() {
        val regs = listOf(
            Registro(1000L, "peso", "71.0"),
            Registro(2000L, "nome", "Jogador; com ponto e virgula"),
            Registro(3000L, "peso", "70.4"),
        )
        val texto = regs.joinToString("\n") { Historico.linha(it) } + "\nlixo\n"
        val lidos = Historico.ler(texto)

        assertEquals(3, lidos.size)
        assertEquals("Jogador, com ponto e virgula", lidos[1].valor)
        assertEquals(listOf(1000L to 71.0f, 3000L to 70.4f), Historico.serie(lidos, "peso"))
    }

    @Test
    fun descricaoComDiferencaDePeso() {
        assertEquals("Peso 70,4 kg (−0,6)", descrever(Registro(0L, "peso", "70.4"), 71.0f))
        assertEquals("Peso 71,0 kg", descrever(Registro(0L, "peso", "71.0"), null))
        assertEquals("Sexo Masculino", descrever(Registro(0L, "sexo", "MASCULINO"), null))
        assertEquals("Altura 178 cm", descrever(Registro(0L, "altura", "178"), null))
    }
}
