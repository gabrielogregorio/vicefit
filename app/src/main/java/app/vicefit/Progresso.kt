package app.vicefit

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** Resultado de cumprir a missao do dia. */
data class Resultado(
    val subiuNivel: Boolean,
    val nivelAntes: Int,
    val nivelDepois: Int,
    val sequencia: Int,
    val exercicios: Int,
)

/**
 * Estado persistido. Regras:
 * - Voce escolhe o exercicio e faz. Cada um feito fica marcado no dia.
 * - Missao do dia = todos os objetivos (estrela) feitos. Cumpriu num dia novo: +1 nivel.
 * - Cumpriu ontem: sequencia +1. Pulou dia: sequencia zera (WASTED avisa), nivel fica.
 */
class Progresso(ctx: Context) {
    private val sp = ctx.getSharedPreferences("vicefit", Context.MODE_PRIVATE)

    var nivel by mutableIntStateOf(sp.getInt("nivel", 1))
        private set
    var sequencia by mutableIntStateOf(sp.getInt("sequencia", 0))
        private set
    var melhorSequencia by mutableIntStateOf(sp.getInt("melhor", 0))
        private set
    var totalExercicios by mutableIntStateOf(sp.getInt("totalEx", 0))
        private set
    var totalMissoes by mutableIntStateOf(sp.getInt("total", 0))
        private set
    // filtra ids de exercicios que sairam do catalogo (corrida parada contada, corda): senao a missao nunca fecha
    var objetivos by mutableStateOf(
        (sp.getStringSet("objetivos", null)?.toSet() ?: Catalogo.padrao).filter { id -> Catalogo.todos.any { it.id == id } }.toSet(),
    )
        private set
    var feitosHoje by mutableStateOf(carregarFeitos())
        private set

    private var ultimoDia: LocalDate? = sp.getString("ultimo", null)?.let(LocalDate::parse)

    private fun carregarFeitos(): Set<String> {
        val dia = sp.getString("feitosDia", null)
        if (dia != LocalDate.now().toString()) {
            return emptySet()
        }

        return sp.getStringSet("feitos", emptySet())!!.toSet()
    }

    /** Chamar ao voltar pro app: vira o dia sozinho. */
    fun atualizarDia() {
        feitosHoje = carregarFeitos()
    }

    fun missaoCumpridaHoje(hoje: LocalDate = LocalDate.now()) = ultimoDia == hoje

    fun objetivosFeitos() = objetivos.count { it in feitosHoje }

    fun feitosNaCategoria(c: Categoria) = Catalogo.daCategoria(c).count { it.id in feitosHoje }

    fun objetivosNaCategoria(c: Categoria) = Catalogo.daCategoria(c).count { it.id in objetivos }

    /** True se a sequencia acabou de ser perdida (abre a tela WASTED). */
    fun checarSequencia(hoje: LocalDate = LocalDate.now()): Boolean {
        val u = ultimoDia ?: return false
        if (sequencia > 0 && u.isBefore(hoje.minusDays(1))) {
            sequencia = 0
            salvar()

            return true
        }

        return false
    }

    fun alternarObjetivo(id: String) {
        val novo = if (id in objetivos) objetivos - id else objetivos + id
        if (novo.isEmpty()) {
            return
        }
        objetivos = novo
        salvar()
    }

    /** Marca o exercicio como feito hoje. Devolve o Resultado se isso fechou a missao do dia. */
    fun marcarFeito(id: String, hoje: LocalDate = LocalDate.now()): Resultado? {
        atualizarDia()
        feitosHoje = feitosHoje + id
        totalExercicios += 1
        val fechou = !missaoCumpridaHoje(hoje) && objetivos.all { it in feitosHoje }
        if (!fechou) {
            salvar()

            return null
        }
        val antes = nivel
        sequencia = if (ultimoDia == hoje.minusDays(1)) sequencia + 1 else 1
        melhorSequencia = maxOf(melhorSequencia, sequencia)
        nivel += 1
        totalMissoes += 1
        ultimoDia = hoje
        salvar()

        return Resultado(true, antes, nivel, sequencia, feitosHoje.size)
    }

    private fun salvar() {
        sp.edit()
            .putInt("nivel", nivel)
            .putInt("sequencia", sequencia)
            .putInt("melhor", melhorSequencia)
            .putInt("total", totalMissoes)
            .putInt("totalEx", totalExercicios)
            .putStringSet("objetivos", objetivos)
            .putStringSet("feitos", feitosHoje)
            .putString("feitosDia", LocalDate.now().toString())
            .putString("ultimo", ultimoDia?.toString())
            .apply()
    }
}
