package app.vicefit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Locale

enum class Sexo(val nome: String) {
    MASCULINO("Masculino"),
    FEMININO("Feminino"),
}

/** Uma mudanca no perfil: quando (epoch ms), qual campo e o valor novo. */
data class Registro(val quando: Long, val campo: String, val valor: String)

/** Historico local em texto: uma linha "quando;campo;valor" por mudanca, so cresce. */
object Historico {
    fun linha(r: Registro): String = "${r.quando};${r.campo};${r.valor.replace(";", ",").replace("\n", " ")}"

    fun ler(texto: String): List<Registro> = texto.lines().mapNotNull { l ->
        val p = l.split(";", limit = 3)
        val quando = p.getOrNull(0)?.toLongOrNull()
        if (p.size < 3 || quando == null) {
            return@mapNotNull null
        }

        Registro(quando, p[1], p[2])
    }

    /** Serie de um campo numerico em ordem de tempo (pro grafico de evolucao). */
    fun serie(regs: List<Registro>, campo: String): List<Pair<Long, Float>> =
        regs.filter { it.campo == campo }.mapNotNull { r -> r.valor.toFloatOrNull()?.let { r.quando to it } }.sortedBy { it.first }
}

/** Contas de saude. Peso em kg, altura em cm. */
object Saude {
    private val br = Locale.forLanguageTag("pt-BR")

    fun imc(peso: Float, alturaCm: Int): Float? {
        if (peso <= 0f || alturaCm <= 0) {
            return null
        }
        val m = alturaCm / 100f

        return peso / (m * m)
    }

    /** Faixas da OMS para adultos. */
    fun faixa(imc: Float): String = when {
        imc < 18.5f -> "Abaixo do peso"
        imc < 25f -> "Peso normal"
        imc < 30f -> "Sobrepeso"
        imc < 35f -> "Obesidade grau 1"
        imc < 40f -> "Obesidade grau 2"
        else -> "Obesidade grau 3"
    }

    /**
     * Gordura corporal estimada pela formula de Deurenberg, Weststrate e Seidell (1991, Br J Nutr 65:105): %G = 1,20 x IMC + 0,23 x idade - 10,8 x sexo (1 = homem, 0 = mulher) - 5,4. So vale pra adulto.
     */
    fun gordura(imc: Float, idade: Int, sexo: Sexo?): Float? {
        if (sexo == null || idade < 18) {
            return null
        }
        val s = if (sexo == Sexo.MASCULINO) 1f else 0f

        return 1.2f * imc + 0.23f * idade - 10.8f * s - 5.4f
    }

    fun num(v: Float, casas: Int = 1): String = "%.${casas}f".format(br, v)
}

/**
 * Peso, altura, idade e sexo do jogador (SharedPreferences "perfil") e o historico de cada mudanca (arquivo perfil-historico.txt na pasta interna do app). 0 / null = ainda nao informado.
 */
class Perfil(ctx: Context) {
    private val sp = ctx.getSharedPreferences("perfil", Context.MODE_PRIVATE)
    private val arquivo = File(ctx.filesDir, "perfil-historico.txt")

    var peso by mutableFloatStateOf(sp.getFloat("peso", 0f))
        private set
    var altura by mutableIntStateOf(sp.getInt("altura", 0))
        private set
    var idade by mutableIntStateOf(sp.getInt("idade", 0))
        private set
    var sexo by mutableStateOf(sp.getString("sexo", null)?.let { s -> Sexo.entries.firstOrNull { it.name == s } })
        private set
    var historico by mutableStateOf(if (arquivo.exists()) Historico.ler(arquivo.readText()) else emptyList())
        private set

    val imc: Float? get() = Saude.imc(peso, altura)

    fun salvarPeso(v: Float) {
        peso = v
        sp.edit().putFloat("peso", v).apply()
        registrar("peso", Saude.num(v).replace(",", "."))
    }

    fun salvarAltura(v: Int) {
        altura = v
        sp.edit().putInt("altura", v).apply()
        registrar("altura", "$v")
    }

    fun salvarIdade(v: Int) {
        idade = v
        sp.edit().putInt("idade", v).apply()
        registrar("idade", "$v")
    }

    fun salvarSexo(v: Sexo) {
        sexo = v
        sp.edit().putString("sexo", v.name).apply()
        registrar("sexo", v.name)
    }

    /** Toda mudanca vai pro historico (o nome tambem, chamado pela tela de ajustes). */
    fun registrar(campo: String, valor: String) {
        val r = Registro(System.currentTimeMillis(), campo, valor)
        historico = historico + r
        runCatching { arquivo.appendText(Historico.linha(r) + "\n") }
    }
}
