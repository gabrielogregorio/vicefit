package app.vicefit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController

class MainActivity : ComponentActivity() {
    private lateinit var sfx: Sfx

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sfx = Sfx(this)
        val prog = Progresso(this)
        val perfil = Perfil(this)
        // abre direto numa tela especifica (uso: teste no emulador)
        val pedida = intent.getStringExtra("tela")

        setContent {
            MaterialTheme {
                val nav = rememberSwipeDismissableNavController()
                var resultado by remember { mutableStateOf(Resultado(true, 1, 2, 1, 5)) }
                val perdeuSequencia = remember { prog.checarSequencia() }
                val inicial = pedida ?: if (perdeuSequencia) "wasted" else "home"

                SwipeDismissableNavHost(nav, startDestination = inicial) {
                    composable("wasted") {
                        TelaWasted(prog.nivel, sfx) {
                            nav.navigate("home") { popUpTo("wasted") { inclusive = true } }
                        }
                    }
                    composable("home") {
                        TelaHome(prog, sfx) { rota -> nav.navigate(rota) }
                    }
                    composable("fitness") {
                        TelaFitness(
                            prog,
                            sfx,
                            abrirCategoria = { c -> nav.navigate("cat/${c.name}") },
                            abrirObjetivos = { nav.navigate("objetivos") },
                            abrirAjustes = { nav.navigate("ajustes") },
                        )
                    }
                    composable("cat/{c}") { e ->
                        val c = Categoria.valueOf(e.arguments?.getString("c") ?: "FORCA")
                        TelaCategoria(prog, sfx, c) { id -> nav.navigate("ex/$id") }
                    }
                    composable("ex/{id}") { e ->
                        TelaExercicio(
                            prog,
                            sfx,
                            e.arguments?.getString("id") ?: "agachamento",
                            aoMissao = { r ->
                                resultado = r
                                nav.navigate("cumprida") { popUpTo("home") }
                            },
                            aoVoltar = { nav.popBackStack() },
                        )
                    }
                    composable("objetivos") { TelaObjetivos(prog, sfx) }
                    composable("status") { TelaStatus(prog, perfil) { nav.navigate("ajustes") } }
                    composable("ajustes") { TelaAjustes(prog, perfil, sfx) { rota -> nav.navigate(rota) } }
                    composable("ajustar/{campo}") { e ->
                        val campo = Campo.entries.firstOrNull { it.rota == e.arguments?.getString("campo") } ?: Campo.PESO
                        TelaAjustar(perfil, campo, sfx) { nav.popBackStack() }
                    }
                    composable("evolucao") { TelaEvolucao(perfil) }
                    composable("cumprida") {
                        TelaMissaoCumprida(resultado, sfx) {
                            nav.popBackStack("home", inclusive = false)
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        sfx.soltar()
        super.onDestroy()
    }
}
