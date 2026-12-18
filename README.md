# vicefit

App de treino pro Galaxy Watch 7 (Wear OS 5, standalone) copiando a UI do celular do GTA VI: home com papel de parede, card de Lembretes e ícones redondos; app Fitness com os cards grafite (Força rosa, Cardio menta, Core lilás), anel com ícone e "Janela de treino"; Status e MISSÃO CUMPRIDA no estilo do menu de pausa. Prints de referência em `referencias/` (fora do git).

## Instalar no relógio

```bash
# no relógio: Configurações > Opções do desenvolvedor > Depuração ADB + Depuração sem fio
adb pair    <IP>:<PORTA_PAREAMENTO>   # código que o relógio mostra
adb connect <IP>:<PORTA_CONEXAO>
adb install -r dist/vicefit.apk
```

As portas mudam a cada vez que a depuração sem fio liga. Pra achar as anunciadas na rede: `avahi-browse -rtp _adb-tls-connect._tcp` (conexão) e `_adb-tls-pairing._tcp` (pareamento). O Wi-Fi do relógio dorme com a tela apagada: deixe a tela acesa enquanto usa o adb. Instalar com `-r` mantém nível, objetivos, perfil e histórico.

## Build

Requisitos: Android SDK (compileSdk 36) com `local.properties` apontando `sdk.dir`, e um JDK 17 instalado. O daemon do Gradle procura o JDK sozinho (`gradle/gradle-daemon-jvm.properties`); se não achar, `./gradlew --stop` e exporte `JAVA_HOME` pro JDK 17. `dist/` fica fora do git: o APK sai do build.

```bash
./gradlew :app:assembleRelease && cp app/build/outputs/apk/release/app-release.apk dist/vicefit.apk
python3 tools/gerar_sons.py     # regera os sons (sintetizados, nada de terceiros)
ANDROID_SERIAL=emulator-5554 tools/prints.sh /tmp/prints   # instala e tira print das telas
```

Emulador: AVD `Wear_OS_Large_Round` **com `-gpu host`**. Com `swiftshader_indirect` o emulador 36.5 dá segfault quando a tela de treino abre (bug do emulador, não do app).

Abrir direto numa tela (teste): `adb shell am start -n app.vicefit/.MainActivity --es tela treino` (`home`, `fitness`, `objetivos`, `status`, `ajustes`, `evolucao`, `cumprida`, `wasted`; rotas com argumento, tipo `ex/remada` ou `ajustar/peso`, só abrem certo navegando pelo app).

## Regras de progressão

- Você escolhe o exercício (Fitness > categoria > exercício) e faz as séries; feito fica com ✓ no dia.
- Missão do dia = todos os objetivos (★) feitos. Cumpriu num dia novo: +1 nível (máximo 1 por dia).
- Treinou ontem: sequência +1. Pulou dia: tela WASTED, sequência zera, **nível fica**.
- Séries: 2 (nív. 1-4), 3 (5-14), 4 (15-29), 5 (30+). Descanso: 75 s caindo 2 s por nível, piso 30 s.
- Reps/tempo sobem por nível até um teto; alguns exercícios trocam de variação (flexão inclinada → joelhos no 9 → completa no 18; agachamento livre → goblet 8 kg no 10 → 2×8 kg no 22).

## Contagem pelo sensor

Exercícios de reps contam sozinhos pelo acelerômetro + gravidade do relógio (`ContadorReps.kt`): sobe-e-desce do pulso (agachamento, remada, afundo...) ou giro do antebraço (rosca, lateral, abdominal). A contagem de 8 s calibra a posição nos 3 últimos. Flexão, ponte e tríceps francês contam na mão (meta + Feito): o relógio não enxerga o movimento. Prancha, polichinelo e escalador seguem por tempo. Pulos contam pelo voo (queda livre no ar). Uma rep por vez: cada contagem exige o ciclo inteiro, braço parado desarma o gatilho e a trava entre reps acompanha o ritmo da pessoa (remada com pausa não conta dobrado). Cada série grava o sinal bruto em CSV pra ajustar limiares:

```bash
adb pull /sdcard/Android/data/app.vicefit/files/sensores ./sensores-reais/
./gradlew :app:testReleaseUnitTest   # testes sintéticos + gold + repasse das séries reais
# puxar pra sensores-reais/sensores (fora do git); o resultado sai em app/build/replay-real.csv
```

Testes (`app/src/test`, rodam na JVM, sem relógio): `ContadorRepsTest` (sinais sintéticos), `GoldTest` (séries reais), `FocoTest` (estabilidade, respiração, reflexo), `PerfilTest` (IMC, gordura, histórico) e `ReplayRealTest` (só gera o CSV de comparação).

### Gold (regressão com séries reais)

`app/src/test/resources/gold/` guarda 57 séries reais de reps (mais 5 de foco) (CSV em gzip) gravadas no relógio com a versão aprovada, cobrindo os 16 exercícios contados pelo sensor. O nome termina em `-rN`, que é quanto o relógio contou ao vivo. `GoldTest` repassa cada uma pelo contador atual e exige o mesmo N. Mudou limiar em `ContadorReps.kt` ou `Catalogo.deteccoes` e o gold quebrou: é regressão, ou (se a mudança for de propósito) grave séries novas e troque o gold. Todo exercício com sensor precisa ter pelo menos uma série gold.

## Treino de foco

- **Mira firme** e **Equilíbrio**: a referência é a pose do fim da contagem de 8 s. Só conta o tempo com o desvio (ângulo da gravidade) e o tremor dentro do limite; a mira aperta a cada nível. Gravam CSV como as séries de reps (sinal = desvio em graus, `-rN` = segundos dentro).
- **Reflexo**: alvo em hora aleatória, mede do quadro desenhado até o dedo encostar. Tocar antes queima a largada; a partir do nível 8 aparece isca vermelha. Guarda o recorde de média.
- **Respiração caixa**: 4 fases guiadas por anel e vibração, 4 s (5 s no nível 10, 6 s no 20).
- **Fôlego**: 3 respirações guiadas, prende e toca ao soltar; bateu a meta, o app manda soltar. Guarda o recorde.

Os 5 entram nos objetivos (★) uma vez, na primeira abertura depois da atualização; dá pra desmarcar em Objetivos. O gold também cobre mira e equilíbrio: o CSV leva o nível (`-nN`), porque a tolerância depende dele, e o `GoldTest` exige o mesmo estado amostra a amostra.

## Ajustes (perfil)

App de engrenagem na home (ou toque no nome no Fitness/Status):
- **Nome** pela entrada de texto do sistema (teclado, voz ou escrita à mão), padrão "Seu nome".
- **Peso, altura e idade**: tela própria com botões e coroa/bisel; o IMC muda ao vivo e só grava no Salvar.
- **Sexo**: toque alterna.
- **IMC** com a faixa da OMS e, com idade e sexo, gordura estimada pela fórmula de Deurenberg (1991).
- **Evolução**: gráfico do peso e histórico de toda mudança (inclusive nome), do mais novo pro mais velho. Fica só no relógio, em `files/perfil-historico.txt` (uma linha `quando;campo;valor` por mudança).

## Arquivos

- `Exercicios.kt` - 29 exercícios em 6 categorias (Força, Cardio, Core, Barra 20 kg, Corrida parada, Foco) e a curva de dificuldade
- `Perfil.kt` / `AjustesTelas.kt` - perfil, IMC, histórico e as telas de ajustes e evolução
- `Foco.kt` / `FocoTelas.kt` - treino de foco: mira firme, equilíbrio, reflexo, respiração caixa e fôlego
- `Progresso.kt` - nível, sequência, objetivos (SharedPreferences)
- `Boneco.kt` - boneco neon animado por pose-chave, um por exercício
- `Telas.kt` / `Tema.kt` - telas e visual
- `Sfx.kt` + `res/raw/*.wav` - sons e vibração
