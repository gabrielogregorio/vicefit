package app.vicefit

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class Tipo { REPS, TEMPO }

/** As tres trilhas do app Fitness do celular: Forca (rosa), Cardio (menta), Core (lilas). */
enum class Categoria(val nome: String, val curto: String) {
    FORCA("Treino de força", "Força"),
    CARDIO("Treino de cardio", "Cardio"),
    CORE("Core", "Core"),
    BARRA("Barra 20 kg", "Barra"),
    CORRIDA("Corrida parada", "Corrida"),
    FOCO("Treino de foco", "Foco"),
}

/** Uma faixa do exercicio: a partir de [nivel], vira esta variacao. */
data class Faixa(
    val nivel: Int,
    val nome: String,
    val base: Int,
    val porNivel: Double,
    val teto: Int,
    val nota: String,
)

data class Exercicio(
    val id: String,
    val cat: Categoria,
    val tipo: Tipo,
    val anim: Anim,
    val halter: Boolean,
    val porLado: Boolean,
    val faixas: List<Faixa>,
    val barra: Boolean = false,
    val unidade: String = "reps",
    val foco: Foco? = null,
) {
    fun faixa(nivel: Int): Faixa = faixas.last { nivel >= it.nivel }

    /** Como o sensor conta este exercicio; null = por tempo. */
    val deteccao: Deteccao? get() = Catalogo.deteccoes[id]

    fun nome(nivel: Int) = faixa(nivel).nome

    /** Alvo da serie (reps ou segundos) no nivel. Cresce desde o inicio da faixa atual. */
    fun alvo(nivel: Int): Int {
        val f = faixa(nivel)
        val passos = nivel - f.nivel
        val v = f.base + floor(passos * f.porNivel).toInt()

        return min(v, f.teto)
    }

    fun alvoTexto(nivel: Int): String {
        val a = alvo(nivel)
        if (tipo == Tipo.TEMPO) {
            return "$a s"
        }

        return if (porLado) "$a por lado" else "$a $unidade"
    }
}

object Progressao {
    fun series(nivel: Int): Int = when {
        nivel <= 4 -> 2
        nivel <= 14 -> 3
        nivel <= 29 -> 4
        else -> 5
    }

    /** Descanso entre series cai devagar: 75 s no nivel 1, piso de 30 s. */
    fun descanso(nivel: Int): Int = max(30, 75 - (nivel - 1) * 2)

    fun ritmo(nivel: Int): String = when {
        nivel <= 5 -> "LEVE"
        nivel <= 12 -> "MODERADO"
        nivel <= 22 -> "PUXADO"
        nivel <= 35 -> "PESADO"
        else -> "LENDÁRIO"
    }

    fun patente(nivel: Int): String = when {
        nivel <= 3 -> "Novato da orla"
        nivel <= 7 -> "Corredor de praia"
        nivel <= 12 -> "Rato de academia"
        nivel <= 18 -> "Braço direito"
        nivel <= 25 -> "Chefe do bairro"
        nivel <= 35 -> "Dono de Vice"
        else -> "Lenda de Leonida"
    }
}

object Catalogo {
    val todos: List<Exercicio> = listOf(
        Exercicio(
            "agachamento", Categoria.FORCA, Tipo.REPS, Anim.AGACHAMENTO, false, false,
            listOf(
                Faixa(1, "Agachamento livre", 8, 1.0, 20, "Pés na largura do ombro, desce como se fosse sentar. Braços esticados à frente."),
                Faixa(10, "Agachamento goblet 8 kg", 8, 0.7, 18, "Um halter de pé no peito, cotovelos pra dentro."),
                Faixa(22, "Agachamento 2×8 kg", 10, 0.5, 20, "Um halter em cada mão, braços estendidos."),
            ),
        ),
        Exercicio(
            "flexao", Categoria.FORCA, Tipo.REPS, Anim.FLEXAO, false, false,
            listOf(
                Faixa(1, "Flexão inclinada", 6, 0.7, 15, "Mãos num sofá ou mesa firme. Corpo reto."),
                Faixa(9, "Flexão de joelhos", 6, 0.6, 15, "Joelhos no chão, quadril alinhado."),
                Faixa(18, "Flexão completa", 5, 0.5, 20, "Peito quase no chão, sem afundar o quadril."),
            ),
        ),
        Exercicio(
            "remada", Categoria.FORCA, Tipo.REPS, Anim.REMADA, true, false,
            listOf(Faixa(1, "Remada curvada 2×8 kg", 8, 0.6, 20, "Tronco inclinado, puxa os cotovelos pra trás.")),
        ),
        Exercicio(
            "desenvolvimento", Categoria.FORCA, Tipo.REPS, Anim.DESENVOLVIMENTO, true, false,
            listOf(Faixa(1, "Desenvolvimento 2×8 kg", 6, 0.5, 15, "Dos ombros até em cima, sem arquear a lombar.")),
        ),
        Exercicio(
            "rosca", Categoria.FORCA, Tipo.REPS, Anim.ROSCA, true, false,
            listOf(Faixa(1, "Rosca bíceps 2×8 kg", 8, 0.5, 18, "Cotovelo colado no corpo, desce devagar.")),
        ),
        Exercicio(
            "afundo", Categoria.FORCA, Tipo.REPS, Anim.AFUNDO, false, true,
            listOf(
                Faixa(1, "Afundo alternado", 5, 0.4, 12, "Passo à frente, joelho de trás quase no chão."),
                Faixa(12, "Afundo 2×8 kg", 6, 0.4, 14, "Mesmo movimento, um halter em cada mão."),
            ),
        ),
        Exercicio(
            "terra", Categoria.FORCA, Tipo.REPS, Anim.TERRA_ROMENO, true, false,
            listOf(Faixa(1, "Terra romeno 2×8 kg", 8, 0.6, 20, "Quadril pra trás, costas retas, halteres rentes à perna.")),
        ),
        Exercicio(
            "prancha", Categoria.CORE, Tipo.TEMPO, Anim.PRANCHA, false, false,
            listOf(Faixa(1, "Prancha", 15, 3.0, 120, "Antebraços no chão, abdome travado.")),
        ),
        Exercicio(
            "polichinelo", Categoria.CARDIO, Tipo.TEMPO, Anim.POLICHINELO, false, false,
            listOf(Faixa(1, "Polichinelo", 20, 3.0, 90, "Ritmo constante, respira.")),
        ),
        Exercicio(
            "ponte", Categoria.CORE, Tipo.REPS, Anim.PONTE, false, false,
            listOf(
                Faixa(1, "Ponte de glúteo", 10, 0.8, 22, "Deitado, sobe o quadril e aperta o glúteo em cima."),
                Faixa(12, "Ponte com halter 8 kg", 10, 0.6, 20, "Halter apoiado no quadril, segurando com as duas mãos."),
            ),
        ),
        Exercicio(
            "lateral", Categoria.FORCA, Tipo.REPS, Anim.ELEVACAO_LATERAL, true, false,
            listOf(Faixa(1, "Elevação lateral 2×8 kg", 6, 0.4, 15, "Sobe até a linha do ombro, cotovelo levemente dobrado.")),
        ),
        Exercicio(
            "triceps", Categoria.FORCA, Tipo.REPS, Anim.TRICEPS, true, false,
            listOf(Faixa(1, "Tríceps francês 8 kg", 8, 0.5, 18, "Um halter com as duas mãos atrás da cabeça.")),
        ),
        Exercicio(
            "swing", Categoria.CARDIO, Tipo.REPS, Anim.SWING, true, false,
            listOf(Faixa(1, "Swing com halter 8 kg", 10, 0.8, 25, "Força vem do quadril, não do braço.")),
        ),
        Exercicio(
            "abdominal", Categoria.CORE, Tipo.REPS, Anim.ABDOMINAL, false, false,
            listOf(
                Faixa(1, "Abdominal curto", 8, 0.8, 25, "Lombar no chão, sobe só os ombros. Braços cruzados no peito, pro sensor contar."),
                Faixa(14, "Abdominal com halter 8 kg", 8, 0.6, 20, "Halter no peito, mesmo movimento."),
            ),
        ),
        Exercicio(
            "escalador", Categoria.CARDIO, Tipo.TEMPO, Anim.ESCALADOR, false, false,
            listOf(Faixa(1, "Escalador", 15, 2.5, 60, "Prancha alta, joelhos alternando rápido no peito.")),
        ),
        Exercicio(
            "barra_agachamento", Categoria.BARRA, Tipo.REPS, Anim.AGACHAMENTO_BARRA, false, false,
            listOf(
                Faixa(1, "Agachamento com barra", 6, 0.5, 15, "Barra apoiada no trapézio, pés na largura do ombro. Desce até a coxa paralela."),
                Faixa(16, "Agachamento com barra pausado", 6, 0.4, 12, "Mesmo movimento, segura 1 s embaixo antes de subir."),
            ),
            barra = true,
        ),
        Exercicio(
            "barra_terra", Categoria.BARRA, Tipo.REPS, Anim.TERRA_ROMENO, false, false,
            listOf(
                Faixa(1, "Terra romeno com barra", 6, 0.5, 15, "Barra rente às coxas, quadril pra trás, costas retas."),
                Faixa(12, "Levantamento terra", 5, 0.4, 12, "Barra sai do chão, empurra o chão com os pés, sobe com a coluna neutra."),
            ),
            barra = true,
        ),
        Exercicio(
            "barra_remada", Categoria.BARRA, Tipo.REPS, Anim.REMADA, false, false,
            listOf(Faixa(1, "Remada curvada com barra", 6, 0.5, 15, "Tronco inclinado, puxa a barra até o umbigo e desce controlado.")),
            barra = true,
        ),
        Exercicio(
            "barra_desenvolvimento", Categoria.BARRA, Tipo.REPS, Anim.DESENVOLVIMENTO, false, false,
            listOf(Faixa(1, "Desenvolvimento com barra", 5, 0.4, 12, "Em pé, barra na altura do queixo até em cima. Abdome travado.")),
            barra = true,
        ),
        Exercicio(
            "barra_rosca", Categoria.BARRA, Tipo.REPS, Anim.ROSCA, false, false,
            listOf(Faixa(1, "Rosca direta com barra", 6, 0.5, 15, "Cotovelos colados no corpo, sem balançar o tronco.")),
            barra = true,
        ),
        Exercicio(
            "barra_supino", Categoria.BARRA, Tipo.REPS, Anim.SUPINO_CHAO, false, false,
            listOf(Faixa(1, "Supino no chão com barra", 6, 0.5, 15, "Deitado, cotovelos encostam no chão e a barra sobe reta sobre o peito.")),
            barra = true,
        ),
        Exercicio(
            "corrida_tempo", Categoria.CORRIDA, Tipo.TEMPO, Anim.CORRIDA, false, false,
            listOf(
                Faixa(1, "Corrida parada", 30, 5.0, 240, "Corre no lugar, braços acompanhando."),
                Faixa(15, "Corrida parada joelho alto", 30, 4.0, 180, "Joelho na altura do quadril a cada passada."),
            ),
        ),
        Exercicio(
            "pulos", Categoria.CORRIDA, Tipo.REPS, Anim.PULO, false, false,
            listOf(
                Faixa(1, "Pulos no lugar", 15, 1.5, 60, "Pés juntos, pulo curto, aterrissa na ponta do pé."),
                Faixa(18, "Pulos altos", 12, 1.0, 40, "Pulo explosivo, braços sobem junto."),
            ),
            unidade = "pulos",
        ),
        Exercicio(
            "pulos_tempo", Categoria.CORRIDA, Tipo.TEMPO, Anim.PULO, false, false,
            listOf(Faixa(1, "Pulos por tempo", 20, 3.0, 90, "Pulos curtos sem parar até o tempo acabar.")),
        ),
        Exercicio(
            "mira", Categoria.FOCO, Tipo.TEMPO, Anim.MIRA, false, false,
            listOf(
                Faixa(1, "Mira firme", 15, 1.5, 60, "Braço do relógio esticado à frente, na altura do ombro, como se mirasse. Só conta o tempo com o ponto dentro do círculo."),
                Faixa(15, "Mira firme com halter 8 kg", 15, 1.0, 45, "Mesma mira, segurando um halter. O círculo continua apertando."),
            ),
            foco = Foco.Mira,
        ),
        Exercicio(
            "equilibrio", Categoria.FOCO, Tipo.TEMPO, Anim.EQUILIBRIO, false, false,
            listOf(
                Faixa(1, "Equilíbrio num pé", 20, 2.0, 90, "Num pé só, braço do relógio colado no corpo. Troca a perna a cada série. Balançou, o tempo para."),
                Faixa(12, "Equilíbrio de olhos fechados", 15, 1.5, 60, "Mesmo apoio, de olhos fechados. Bipe e vibração avisam quando sai do eixo."),
            ),
            foco = Foco.Equilibrio,
        ),
        Exercicio(
            "reflexo", Categoria.FOCO, Tipo.REPS, Anim.REFLEXO, false, false,
            listOf(
                Faixa(1, "Reflexo", 8, 0.5, 20, "Toca a tela assim que o alvo amarelo aparecer. Tocar antes é queimar a largada."),
                Faixa(8, "Reflexo com isca", 10, 0.5, 25, "Alvo vermelho é isca: não toca. A janela pra reagir encurta a cada nível."),
            ),
            unidade = "alvos",
            foco = Foco.Reflexo,
        ),
        Exercicio(
            "respiracao", Categoria.FOCO, Tipo.REPS, Anim.RESPIRA, false, false,
            listOf(
                Faixa(1, "Respiração caixa 4 s", 4, 0.3, 8, "Inspira, segura, solta e segura, 4 s cada. Segue o anel e a vibração."),
                Faixa(10, "Respiração caixa 5 s", 5, 0.3, 10, "Mesmo ciclo, 5 s por fase."),
                Faixa(20, "Respiração caixa 6 s", 5, 0.25, 10, "Mesmo ciclo, 6 s por fase."),
            ),
            unidade = "ciclos",
            foco = Foco.Respiracao,
        ),
        Exercicio(
            "folego", Categoria.FOCO, Tipo.TEMPO, Anim.RESPIRA, false, false,
            listOf(Faixa(1, "Fôlego", 20, 2.0, 90, "Sentado. Três respirações guiadas, prende o ar e toca quando soltar. Nunca na água; tonteou, solta.")),
            foco = Foco.Folego,
        ),
    )

    fun daCategoria(c: Categoria) = todos.filter { it.cat == c }

    /**
     * Quem fica fora conta na mao (meta + botao Feito): flexao (mao parada no chao), ponte (relogio no braco nao acompanha o quadril) e triceps frances (0 a 3 nas series reais).
     */
    val deteccoes: Map<String, Deteccao> = mapOf(
        "agachamento" to Deteccao.Vertical(0.35f),
        // afundo: troca de pe da solavancos de +1,4 a +3,3 m/s2; o afundo de verdade passa de +3 a cada ~2,5 s
        "afundo" to Deteccao.Vertical(0.3f, relativo = 0.55f, intervalo = 1.5f),
        "terra" to Deteccao.Vertical(0.3f),
        "remada" to Deteccao.Vertical(0.35f),
        "desenvolvimento" to Deteccao.Vertical(0.35f),
        "rosca" to Deteccao.Angulo(55f, 25f),
        "lateral" to Deteccao.Angulo(45f, 20f),
        "swing" to Deteccao.Angulo(50f, 20f),
        "abdominal" to Deteccao.Angulo(30f, 12f),
        "barra_agachamento" to Deteccao.Vertical(0.35f),
        "barra_terra" to Deteccao.Vertical(0.3f),
        "barra_remada" to Deteccao.Vertical(0.35f),
        "barra_desenvolvimento" to Deteccao.Vertical(0.35f),
        "barra_rosca" to Deteccao.Angulo(55f, 25f),
        "barra_supino" to Deteccao.Vertical(0.3f),
        "pulos" to Deteccao.Salto(0.22f),
    )

    val padrao = setOf("agachamento", "flexao", "remada", "prancha", "polichinelo")

    fun porId(id: String) = todos.first { it.id == id }
}
