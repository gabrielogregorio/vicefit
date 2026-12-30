package app.vicefit

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class Kind { REPS, TIME }

/** The tracks of the phone's Fitness app: Strength (pink), Cardio (mint), Core (lilac), plus the extra ones. */
enum class Category(private val nameText: Localized, private val shortText: Localized) {
    STRENGTH(t("Treino de força", "Strength training", "Entrenamiento de fuerza"), t("Força", "Strength", "Fuerza")),
    CARDIO(t("Treino de cardio", "Cardio training", "Entrenamiento de cardio"), t("Cardio", "Cardio", "Cardio")),
    CORE(t("Core", "Core", "Core"), t("Core", "Core", "Core")),
    BARBELL(t("Barra 20 kg", "20 kg barbell", "Barra 20 kg"), t("Barra", "Barbell", "Barra")),
    RUNNING(t("Corrida parada", "Running in place", "Correr en el sitio"), t("Corrida", "Running", "Carrera")),
    FOCUS(t("Treino de foco", "Focus training", "Entrenamiento de enfoque"), t("Foco", "Focus", "Enfoque")),
    LIGHT(t("Queima leve", "Light burn", "Quema ligera"), t("Leve", "Light", "Ligero")),
    MIXED(t("Diversos", "Mixed", "Varios"), t("Diversos", "Mixed", "Varios")),
    FLEXIBILITY(t("Flexibilidade", "Flexibility", "Flexibilidad"), t("Flex", "Flex", "Flex")),
    GRIP(t("Handgrip", "Handgrip", "Handgrip"), t("Pegada", "Grip", "Agarre")),
    BAND(t("Elástico", "Resistance bands", "Bandas elásticas"), t("Elástico", "Bands", "Bandas")),
    ;

    /** Light burn, Mixed and Flexibility: low effort, always a short rest. */
    val light: Boolean get() = this == LIGHT || this == MIXED || this == FLEXIBILITY

    val title: String get() = nameText.text
    val short: String get() = shortText.text

    /** Every text of the category (for the translation test). */
    val texts: List<Localized> get() = listOf(nameText, shortText)
}

/** A stage of the exercise: from [level] on, it becomes this variation. */
data class Stage(
    val level: Int,
    val name: Localized,
    val base: Int,
    val perLevel: Double,
    val cap: Int,
    val tip: Localized,
)

val UNIT_REPS = t("reps", "reps", "reps")

/** Fingers of the finger gripper, in the order they are worked: index to pinky. */
val FINGERS = listOf(
    t("Indicador", "Index finger", "Índice"),
    t("Médio", "Middle finger", "Medio"),
    t("Anelar", "Ring finger", "Anular"),
    t("Mínimo", "Pinky", "Meñique"),
)

/** Loads of the adjustable gripper used by the hold exercise, one stage each (the gripper goes from 5 to 60 kg). */
val GRIP_LOADS = listOf(20, 25, 30, 35, 40, 45, 50)

data class Exercise(
    val id: String,
    val category: Category,
    val kind: Kind,
    val anim: Anim,
    val dumbbell: Boolean,
    val perSide: Boolean,
    val stages: List<Stage>,
    val barbell: Boolean = false,
    val unit: Localized = UNIT_REPS,
    val focus: Focus? = null,
    /** Sets of the exercise; never more than [Progression.SETS]. */
    val sets: Int = Progression.SETS,
    /** Where the elastic is held, for the exercises done with the tube or the flat band. */
    val band: Band? = null,
) {
    fun stage(level: Int): Stage = stages.last { level >= it.level }

    /** How the sensor counts this exercise; null = by time or by hand. */
    val detection: Detection? get() = Catalog.detections[id]

    fun name(level: Int): String = stage(level).name.text

    /** Set target (reps or seconds) at the level. Grows from the start of the current stage. */
    fun target(level: Int): Int {
        val s = stage(level)
        val steps = level - s.level
        val v = s.base + floor(steps * s.perLevel).toInt()

        return min(v, s.cap)
    }

    fun targetText(level: Int): String {
        val a = target(level)
        if (kind == Kind.TIME) {
            // long fixed timers read better in minutes
            return if (a >= 120 && a % 60 == 0) "${a / 60} min" else "$a s"
        }

        return if (perSide) tr("$a por lado", "$a per side", "$a por lado") else "$a $unit"
    }
}

object Progression {
    /** Every exercise has two sets at every level: the level makes the set harder (reps, seconds, variation), never longer in sets. */
    const val SETS = 2

    /** Rest between sets drops slowly: 75 s at level 1, floor of 30 s. */
    fun rest(level: Int): Int = max(30, 75 - (level - 1) * 2)

    fun pace(level: Int): String = when {
        level <= 5 -> tr("LEVE", "LIGHT", "LIGERO")
        level <= 12 -> tr("MODERADO", "MODERATE", "MODERADO")
        level <= 22 -> tr("PUXADO", "HARD", "DURO")
        level <= 35 -> tr("PESADO", "HEAVY", "PESADO")
        else -> tr("LENDÁRIO", "LEGENDARY", "LEGENDARIO")
    }

    fun rank(level: Int): String = when {
        level <= 3 -> tr("Novato da orla", "Beachfront rookie", "Novato del malecón")
        level <= 7 -> tr("Corredor de praia", "Beach runner", "Corredor de playa")
        level <= 12 -> tr("Rato de academia", "Gym rat", "Rata de gimnasio")
        level <= 18 -> tr("Braço direito", "Right-hand man", "Mano derecha")
        level <= 25 -> tr("Chefe do bairro", "Neighborhood boss", "Jefe del barrio")
        level <= 35 -> tr("Dono de Vice", "Vice kingpin", "Capo de Vice")
        else -> tr("Lenda de Leonida", "Leonida legend", "Leyenda de Leonida")
    }

    fun shape(level: Int): String = when {
        level <= 5 -> tr("Começando", "Starting out", "Empezando")
        level <= 12 -> tr("Em forma", "In shape", "En forma")
        level <= 22 -> tr("Definido", "Toned", "Definido")
        else -> tr("Sarado", "Ripped", "Marcado")
    }
}

object Catalog {
    val all: List<Exercise> = listOf(
        Exercise(
            "squat", Category.STRENGTH, Kind.REPS, Anim.SQUAT, false, false,
            listOf(
                Stage(
                    1, t("Agachamento livre", "Bodyweight squat", "Sentadilla libre"), 8, 1.0, 20,
                    t(
                        "Pés na largura do ombro, desce como se fosse sentar. Braços esticados à frente.",
                        "Feet shoulder-width apart, lower as if sitting down. Arms straight out in front.",
                        "Pies al ancho de hombros, baja como si fueras a sentarte. Brazos estirados al frente.",
                    ),
                ),
                Stage(
                    10, t("Agachamento goblet 8 kg", "Goblet squat 8 kg", "Sentadilla goblet 8 kg"), 8, 0.7, 18,
                    t("Um halter de pé no peito, cotovelos pra dentro.", "One dumbbell upright at your chest, elbows in.", "Una mancuerna vertical en el pecho, codos hacia dentro."),
                ),
                Stage(
                    22, t("Agachamento 2×8 kg", "Squat 2×8 kg", "Sentadilla 2×8 kg"), 10, 0.5, 20,
                    t("Um halter em cada mão, braços estendidos.", "A dumbbell in each hand, arms extended.", "Una mancuerna en cada mano, brazos extendidos."),
                ),
            ),
        ),
        Exercise(
            "pushup", Category.STRENGTH, Kind.REPS, Anim.PUSHUP, false, false,
            listOf(
                Stage(
                    1, t("Flexão inclinada", "Incline push-up", "Flexión inclinada"), 6, 0.7, 15,
                    t("Mãos num sofá ou mesa firme. Corpo reto.", "Hands on a couch or sturdy table. Body straight.", "Manos en un sofá o mesa firme. Cuerpo recto."),
                ),
                Stage(
                    9, t("Flexão de joelhos", "Knee push-up", "Flexión de rodillas"), 6, 0.6, 15,
                    t("Joelhos no chão, quadril alinhado.", "Knees on the floor, hips in line.", "Rodillas en el suelo, cadera alineada."),
                ),
                Stage(
                    18, t("Flexão completa", "Full push-up", "Flexión completa"), 5, 0.5, 20,
                    t("Peito quase no chão, sem afundar o quadril.", "Chest almost to the floor, hips don't sag.", "Pecho casi en el suelo, sin hundir la cadera."),
                ),
            ),
        ),
        Exercise(
            "row", Category.STRENGTH, Kind.REPS, Anim.ROW, true, false,
            listOf(
                Stage(
                    1, t("Remada curvada 2×8 kg", "Bent-over row 2×8 kg", "Remo inclinado 2×8 kg"), 8, 0.6, 20,
                    t("Tronco inclinado, puxa os cotovelos pra trás.", "Torso leaning forward, pull your elbows back.", "Tronco inclinado, lleva los codos hacia atrás."),
                ),
            ),
        ),
        Exercise(
            "press", Category.STRENGTH, Kind.REPS, Anim.PRESS, true, false,
            listOf(
                Stage(
                    1, t("Desenvolvimento 2×8 kg", "Shoulder press 2×8 kg", "Press de hombros 2×8 kg"), 6, 0.5, 15,
                    t("Dos ombros até em cima, sem arquear a lombar.", "From the shoulders all the way up, without arching your lower back.", "De los hombros hasta arriba, sin arquear la zona lumbar."),
                ),
            ),
        ),
        Exercise(
            "curl", Category.STRENGTH, Kind.REPS, Anim.CURL, true, false,
            listOf(
                Stage(
                    1, t("Rosca bíceps 2×8 kg", "Biceps curl 2×8 kg", "Curl de bíceps 2×8 kg"), 8, 0.5, 18,
                    t("Cotovelo colado no corpo, desce devagar.", "Elbows tucked to your body, lower slowly.", "Codo pegado al cuerpo, baja despacio."),
                ),
            ),
        ),
        Exercise(
            "lunge", Category.STRENGTH, Kind.REPS, Anim.LUNGE, false, true,
            listOf(
                Stage(
                    1, t("Afundo alternado", "Alternating lunge", "Zancada alterna"), 5, 0.4, 12,
                    t("Passo à frente, joelho de trás quase no chão.", "Step forward, back knee almost to the floor.", "Paso al frente, rodilla de atrás casi en el suelo."),
                ),
                Stage(
                    12, t("Afundo 2×8 kg", "Lunge 2×8 kg", "Zancada 2×8 kg"), 6, 0.4, 14,
                    t("Mesmo movimento, um halter em cada mão.", "Same movement, a dumbbell in each hand.", "Mismo movimiento, una mancuerna en cada mano."),
                ),
            ),
        ),
        Exercise(
            "romanian_deadlift", Category.STRENGTH, Kind.REPS, Anim.ROMANIAN_DEADLIFT, true, false,
            listOf(
                Stage(
                    1, t("Terra romeno 2×8 kg", "Romanian deadlift 2×8 kg", "Peso muerto rumano 2×8 kg"), 8, 0.6, 20,
                    t("Quadril pra trás, costas retas, halteres rentes à perna.", "Hips back, back flat, dumbbells close to your legs.", "Cadera atrás, espalda recta, mancuernas pegadas a las piernas."),
                ),
            ),
        ),
        Exercise(
            "plank", Category.CORE, Kind.TIME, Anim.PLANK, false, false,
            listOf(
                Stage(
                    1, t("Prancha", "Plank", "Plancha"), 15, 3.0, 120,
                    t("Antebraços no chão, abdome travado.", "Forearms on the floor, core braced.", "Antebrazos en el suelo, abdomen firme."),
                ),
            ),
        ),
        Exercise(
            "jumping_jack", Category.CARDIO, Kind.TIME, Anim.JUMPING_JACK, false, false,
            listOf(
                Stage(
                    1, t("Polichinelo", "Jumping jacks", "Saltos de tijera"), 20, 3.0, 90,
                    t("Ritmo constante, respira.", "Steady pace, keep breathing.", "Ritmo constante, respira."),
                ),
            ),
        ),
        Exercise(
            "bridge", Category.CORE, Kind.REPS, Anim.BRIDGE, false, false,
            listOf(
                Stage(
                    1, t("Ponte de glúteo", "Glute bridge", "Puente de glúteo"), 10, 0.8, 22,
                    t("Deitado, sobe o quadril e aperta o glúteo em cima.", "Lying down, lift your hips and squeeze your glutes at the top.", "Tumbado, sube la cadera y aprieta el glúteo arriba."),
                ),
                Stage(
                    12, t("Ponte com halter 8 kg", "Dumbbell glute bridge 8 kg", "Puente con mancuerna 8 kg"), 10, 0.6, 20,
                    t("Halter apoiado no quadril, segurando com as duas mãos.", "Dumbbell resting on your hips, held with both hands.", "Mancuerna apoyada en la cadera, sujeta con las dos manos."),
                ),
            ),
        ),
        Exercise(
            "side_bend", Category.CORE, Kind.REPS, Anim.SIDE_BEND, false, true,
            listOf(
                Stage(
                    1, t("Flexão lateral do tronco", "Standing side bend", "Flexión lateral del tronco"), 8, 0.5, 20,
                    t(
                        "Em pé, uma mão desce pela lateral da coxa e o tronco inclina pro lado, sem girar nem ir pra frente. Volta e troca.",
                        "Standing, slide one hand down the side of your thigh and lean your torso sideways, no twisting or leaning forward. Come back and switch.",
                        "De pie, una mano baja por el lateral del muslo y el tronco se inclina hacia el lado, sin girar ni ir hacia delante. Vuelve y cambia.",
                    ),
                ),
            ),
        ),
        Exercise(
            "standing_twist", Category.CORE, Kind.REPS, Anim.TWIST, false, true,
            listOf(
                Stage(
                    1, t("Giro de tronco em pé", "Standing torso twist", "Giro de tronco de pie"), 10, 0.6, 25,
                    t(
                        "Em pé, mãos juntas na frente do tronco, quadril parado. Gira o tronco pra um lado e pro outro, devagar e sem embalo.",
                        "Standing, hands together in front of your torso, hips still. Turn your torso to one side and the other, slowly and without momentum.",
                        "De pie, manos juntas delante del tronco, cadera quieta. Gira el tronco a un lado y al otro, despacio y sin impulso.",
                    ),
                ),
            ),
        ),
        Exercise(
            "standing_oblique_crunch", Category.CORE, Kind.REPS, Anim.STANDING_OBLIQUE, false, true,
            listOf(
                Stage(
                    1, t("Abdominal oblíquo em pé", "Standing oblique crunch", "Abdominal oblicuo de pie"), 8, 0.5, 20,
                    t(
                        "Em pé, mãos atrás da cabeça. Sobe o joelho pelo lado e desce o cotovelo do mesmo lado até quase encostar. Volta e troca.",
                        "Standing, hands behind your head. Lift one knee out to the side and bring the elbow of the same side down until they almost touch. Come back and switch.",
                        "De pie, manos detrás de la cabeza. Sube la rodilla por el lado y baja el codo del mismo lado hasta casi tocarla. Vuelve y cambia.",
                    ),
                ),
            ),
        ),
        Exercise(
            "stomach_vacuum", Category.CORE, Kind.TIME, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Vácuo abdominal", "Stomach vacuum", "Vacío abdominal"), 10, 1.0, 40,
                    t(
                        "Em pé, solta todo o ar e puxa o umbigo pra dentro, na direção das costas. Segura respirando curto pelo nariz.",
                        "Standing, breathe all the way out and pull your belly button in toward your back. Hold it, taking short breaths through your nose.",
                        "De pie, suelta todo el aire y lleva el ombligo hacia dentro, hacia la espalda. Aguanta respirando corto por la nariz.",
                    ),
                ),
            ),
        ),
        Exercise(
            "lateral_raise", Category.STRENGTH, Kind.REPS, Anim.LATERAL_RAISE, true, false,
            listOf(
                Stage(
                    1, t("Elevação lateral 2×8 kg", "Lateral raise 2×8 kg", "Elevación lateral 2×8 kg"), 6, 0.4, 15,
                    t("Sobe até a linha do ombro, cotovelo levemente dobrado.", "Raise to shoulder height, elbows slightly bent.", "Sube hasta la línea del hombro, codo ligeramente flexionado."),
                ),
            ),
        ),
        Exercise(
            "triceps", Category.STRENGTH, Kind.REPS, Anim.TRICEPS, true, false,
            listOf(
                Stage(
                    1, t("Tríceps francês 8 kg", "Overhead triceps extension 8 kg", "Press francés 8 kg"), 8, 0.5, 18,
                    t("Um halter com as duas mãos atrás da cabeça.", "One dumbbell in both hands behind your head.", "Una mancuerna con las dos manos detrás de la cabeza."),
                ),
            ),
        ),
        Exercise(
            "sumo_squat", Category.STRENGTH, Kind.REPS, Anim.SUMO_SQUAT, false, false,
            listOf(
                Stage(
                    1, t("Agachamento sumô", "Sumo squat", "Sentadilla sumo"), 8, 0.8, 20,
                    t(
                        "Pés bem afastados, pontas viradas pra fora. Desce reto com os joelhos acompanhando os pés e sobe empurrando o chão.",
                        "Feet wide apart, toes turned out. Lower straight down with your knees following your feet and push the floor to stand up.",
                        "Pies bien separados, puntas hacia fuera. Baja recto con las rodillas siguiendo los pies y sube empujando el suelo.",
                    ),
                ),
                Stage(
                    10, t("Agachamento sumô 8 kg", "Sumo squat 8 kg", "Sentadilla sumo 8 kg"), 8, 0.6, 18,
                    t(
                        "Mesmo movimento, um halter seguro com as duas mãos entre as pernas.",
                        "Same movement, one dumbbell held with both hands between your legs.",
                        "Mismo movimiento, una mancuerna sujeta con las dos manos entre las piernas.",
                    ),
                ),
            ),
        ),
        Exercise(
            "floor_fly", Category.STRENGTH, Kind.REPS, Anim.FLOOR_FLY, true, false,
            listOf(
                Stage(
                    1, t("Crucifixo no chão 2×8 kg", "Floor fly 2×8 kg", "Aperturas en el suelo 2×8 kg"), 6, 0.5, 15,
                    t(
                        "Deitado, halteres acima do tronco, cotovelos levemente dobrados. Abre os braços até os cotovelos tocarem o chão e fecha de novo em cima.",
                        "Lying down, dumbbells above your torso, elbows slightly bent. Open your arms until your elbows touch the floor and close them again at the top.",
                        "Tumbado, mancuernas sobre el tronco, codos ligeramente doblados. Abre los brazos hasta que los codos toquen el suelo y cierra de nuevo arriba.",
                    ),
                ),
            ),
        ),
        Exercise(
            "pullover", Category.STRENGTH, Kind.REPS, Anim.PULLOVER, true, false,
            listOf(
                Stage(
                    1, t("Pullover com halter 8 kg", "Dumbbell pullover 8 kg", "Pullover con mancuerna 8 kg"), 8, 0.5, 18,
                    t(
                        "Deitado, um halter com as duas mãos acima do tronco. Leva pra trás da cabeça com os braços quase esticados e volta devagar.",
                        "Lying down, one dumbbell in both hands above your torso. Take it back behind your head with your arms almost straight and return slowly.",
                        "Tumbado, una mancuerna con las dos manos sobre el tronco. Llévala detrás de la cabeza con los brazos casi estirados y vuelve despacio.",
                    ),
                ),
            ),
        ),
        Exercise(
            "swing", Category.CARDIO, Kind.REPS, Anim.SWING, true, false,
            listOf(
                Stage(
                    1, t("Swing com halter 8 kg", "Dumbbell swing 8 kg", "Swing con mancuerna 8 kg"), 10, 0.8, 25,
                    t("Força vem do quadril, não do braço.", "Power comes from the hips, not the arms.", "La fuerza viene de la cadera, no del brazo."),
                ),
            ),
        ),
        Exercise(
            "crunch", Category.CORE, Kind.REPS, Anim.CRUNCH, false, false,
            listOf(
                Stage(
                    1, t("Abdominal curto", "Crunch", "Abdominal corto"), 8, 0.8, 25,
                    t(
                        "Lombar no chão, sobe só os ombros. Braços cruzados no peito, pro sensor contar.",
                        "Lower back on the floor, lift only your shoulders. Arms crossed on your chest so the sensor can count.",
                        "Zona lumbar en el suelo, sube solo los hombros. Brazos cruzados en el pecho para que el sensor cuente.",
                    ),
                ),
                Stage(
                    14, t("Abdominal com halter 8 kg", "Weighted crunch 8 kg", "Abdominal con mancuerna 8 kg"), 8, 0.6, 20,
                    t("Halter no peito, mesmo movimento.", "Dumbbell on your chest, same movement.", "Mancuerna en el pecho, mismo movimiento."),
                ),
            ),
        ),
        Exercise(
            "climber", Category.CARDIO, Kind.TIME, Anim.CLIMBER, false, false,
            listOf(
                Stage(
                    1, t("Escalador", "Mountain climbers", "Escaladores"), 15, 2.5, 60,
                    t("Prancha alta, joelhos alternando rápido no peito.", "High plank, drive your knees to your chest fast, alternating.", "Plancha alta, rodillas al pecho rápido, alternando."),
                ),
            ),
        ),
        Exercise(
            "barbell_squat", Category.BARBELL, Kind.REPS, Anim.BARBELL_SQUAT, false, false,
            listOf(
                Stage(
                    1, t("Agachamento com barra", "Barbell squat", "Sentadilla con barra"), 6, 0.5, 15,
                    t(
                        "Barra apoiada no trapézio, pés na largura do ombro. Desce até a coxa paralela.",
                        "Bar resting on your traps, feet shoulder-width apart. Lower until thighs are parallel.",
                        "Barra apoyada en el trapecio, pies al ancho de hombros. Baja hasta el muslo paralelo.",
                    ),
                ),
                Stage(
                    16, t("Agachamento com barra pausado", "Paused barbell squat", "Sentadilla con barra con pausa"), 6, 0.4, 12,
                    t("Mesmo movimento, segura 1 s embaixo antes de subir.", "Same movement, hold 1 s at the bottom before standing up.", "Mismo movimiento, aguanta 1 s abajo antes de subir."),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "barbell_deadlift", Category.BARBELL, Kind.REPS, Anim.ROMANIAN_DEADLIFT, false, false,
            listOf(
                Stage(
                    1, t("Terra romeno com barra", "Barbell Romanian deadlift", "Peso muerto rumano con barra"), 6, 0.5, 15,
                    t("Barra rente às coxas, quadril pra trás, costas retas.", "Bar close to your thighs, hips back, back flat.", "Barra pegada a los muslos, cadera atrás, espalda recta."),
                ),
                Stage(
                    12, t("Levantamento terra", "Deadlift", "Peso muerto"), 5, 0.4, 12,
                    t(
                        "Barra sai do chão, empurra o chão com os pés, sobe com a coluna neutra.",
                        "Bar starts on the floor, push the floor away with your feet, stand up with a neutral spine.",
                        "La barra sale del suelo, empuja el suelo con los pies, sube con la columna neutra.",
                    ),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "barbell_row", Category.BARBELL, Kind.REPS, Anim.ROW, false, false,
            listOf(
                Stage(
                    1, t("Remada curvada com barra", "Barbell bent-over row", "Remo inclinado con barra"), 6, 0.5, 15,
                    t(
                        "Tronco inclinado, puxa a barra até o umbigo e desce controlado.",
                        "Torso leaning forward, pull the bar to your belly button and lower under control.",
                        "Tronco inclinado, lleva la barra al ombligo y baja controlado.",
                    ),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "barbell_press", Category.BARBELL, Kind.REPS, Anim.PRESS, false, false,
            listOf(
                Stage(
                    1, t("Desenvolvimento com barra", "Barbell overhead press", "Press militar con barra"), 5, 0.4, 12,
                    t("Em pé, barra na altura do queixo até em cima. Abdome travado.", "Standing, bar from chin height all the way up. Core braced.", "De pie, barra desde la altura del mentón hasta arriba. Abdomen firme."),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "barbell_curl", Category.BARBELL, Kind.REPS, Anim.CURL, false, false,
            listOf(
                Stage(
                    1, t("Rosca direta com barra", "Barbell curl", "Curl con barra"), 6, 0.5, 15,
                    t("Cotovelos colados no corpo, sem balançar o tronco.", "Elbows tucked to your body, no swinging.", "Codos pegados al cuerpo, sin balancear el tronco."),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "barbell_floor_press", Category.BARBELL, Kind.REPS, Anim.FLOOR_PRESS, false, false,
            listOf(
                Stage(
                    1, t("Supino no chão com barra", "Barbell floor press", "Press de suelo con barra"), 6, 0.5, 15,
                    t(
                        "Deitado, cotovelos encostam no chão e a barra sobe reta sobre o peito.",
                        "Lying down, elbows touch the floor and the bar goes straight up over your chest.",
                        "Tumbado, los codos tocan el suelo y la barra sube recta sobre el pecho.",
                    ),
                ),
            ),
            barbell = true,
        ),
        Exercise(
            "run_in_place", Category.RUNNING, Kind.TIME, Anim.RUN, false, false,
            listOf(
                Stage(
                    1, t("Corrida parada", "Running in place", "Correr en el sitio"), 30, 5.0, 240,
                    t("Corre no lugar, braços acompanhando.", "Run in place, arms swinging along.", "Corre en el sitio, los brazos acompañan."),
                ),
                Stage(
                    15, t("Corrida parada joelho alto", "High knees in place", "Skipping en el sitio"), 30, 4.0, 180,
                    t("Joelho na altura do quadril a cada passada.", "Knee to hip height on every step.", "Rodilla a la altura de la cadera en cada zancada."),
                ),
            ),
        ),
        Exercise(
            "jumps", Category.RUNNING, Kind.REPS, Anim.JUMP, false, false,
            listOf(
                Stage(
                    1, t("Pulos no lugar", "Jumps in place", "Saltos en el sitio"), 15, 1.5, 60,
                    t("Pés juntos, pulo curto, aterrissa na ponta do pé.", "Feet together, short jump, land on the balls of your feet.", "Pies juntos, salto corto, aterriza en la punta del pie."),
                ),
                Stage(
                    18, t("Pulos altos", "High jumps", "Saltos altos"), 12, 1.0, 40,
                    t("Pulo explosivo, braços sobem junto.", "Explosive jump, arms swing up with you.", "Salto explosivo, los brazos suben contigo."),
                ),
            ),
            unit = t("pulos", "jumps", "saltos"),
        ),
        Exercise(
            "timed_jumps", Category.RUNNING, Kind.TIME, Anim.JUMP, false, false,
            listOf(
                Stage(
                    1, t("Pulos por tempo", "Timed jumps", "Saltos por tiempo"), 20, 3.0, 90,
                    t("Pulos curtos sem parar até o tempo acabar.", "Short jumps nonstop until time runs out.", "Saltos cortos sin parar hasta que se acabe el tiempo."),
                ),
            ),
        ),
        Exercise(
            "aim", Category.FOCUS, Kind.TIME, Anim.AIM, false, false,
            listOf(
                Stage(
                    1, t("Mira firme", "Steady aim", "Puntería firme"), 15, 1.5, 60,
                    t(
                        "Braço do relógio esticado à frente, na altura do ombro, como se mirasse. Só conta o tempo com o ponto dentro do círculo.",
                        "Watch arm straight out in front at shoulder height, as if aiming. Time only counts while the dot is inside the circle.",
                        "Brazo del reloj estirado al frente, a la altura del hombro, como si apuntaras. Solo cuenta el tiempo con el punto dentro del círculo.",
                    ),
                ),
                Stage(
                    15, t("Mira firme com halter 8 kg", "Steady aim with 8 kg dumbbell", "Puntería firme con mancuerna 8 kg"), 15, 1.0, 45,
                    t("Mesma mira, segurando um halter. O círculo continua apertando.", "Same aim, holding a dumbbell. The circle keeps shrinking.", "Misma puntería, sujetando una mancuerna. El círculo sigue cerrándose."),
                ),
            ),
            focus = Focus.Aim,
        ),
        Exercise(
            "balance", Category.FOCUS, Kind.TIME, Anim.BALANCE, false, false,
            listOf(
                Stage(
                    1, t("Equilíbrio num pé", "One-leg balance", "Equilibrio en un pie"), 20, 2.0, 90,
                    t(
                        "Num pé só, braço do relógio colado no corpo. Troca a perna a cada série. Balançou, o tempo para.",
                        "On one foot, watch arm against your body. Switch legs every set. If you wobble, the clock stops.",
                        "En un solo pie, brazo del reloj pegado al cuerpo. Cambia de pierna en cada serie. Si te tambaleas, el tiempo se detiene.",
                    ),
                ),
                Stage(
                    12, t("Equilíbrio de olhos fechados", "Eyes-closed balance", "Equilibrio con ojos cerrados"), 15, 1.5, 60,
                    t(
                        "Mesmo apoio, de olhos fechados. Bipe e vibração avisam quando sai do eixo.",
                        "Same stance, eyes closed. A beep and vibration warn you when you drift off balance.",
                        "Mismo apoyo, con los ojos cerrados. Pitido y vibración avisan cuando pierdes el eje.",
                    ),
                ),
            ),
            focus = Focus.Balance,
        ),
        Exercise(
            "reflex", Category.FOCUS, Kind.REPS, Anim.REFLEX, false, false,
            listOf(
                Stage(
                    1, t("Reflexo", "Reflex", "Reflejo"), 8, 0.5, 20,
                    t(
                        "Toca a tela assim que o alvo amarelo aparecer. Tocar antes é queimar a largada.",
                        "Tap the screen as soon as the yellow target shows up. Tapping early is a false start.",
                        "Toca la pantalla en cuanto aparezca el objetivo amarillo. Tocar antes es salida en falso.",
                    ),
                ),
                Stage(
                    8, t("Reflexo com isca", "Reflex with decoys", "Reflejo con señuelo"), 10, 0.5, 25,
                    t(
                        "Alvo vermelho é isca: não toca. A janela pra reagir encurta a cada nível.",
                        "A red target is a decoy: don't tap. The reaction window gets shorter every level.",
                        "El objetivo rojo es un señuelo: no lo toques. La ventana para reaccionar se acorta en cada nivel.",
                    ),
                ),
            ),
            unit = t("alvos", "targets", "objetivos"),
            focus = Focus.Reflex,
        ),
        Exercise(
            "box_breathing", Category.FOCUS, Kind.REPS, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Respiração caixa 4 s", "Box breathing 4 s", "Respiración cuadrada 4 s"), 4, 0.3, 8,
                    t(
                        "Inspira, segura, solta e segura, 4 s cada. Segue o anel e a vibração.",
                        "Breathe in, hold, breathe out, hold, 4 s each. Follow the ring and the vibration.",
                        "Inhala, sostén, exhala y sostén, 4 s cada una. Sigue el anillo y la vibración.",
                    ),
                ),
                Stage(
                    10, t("Respiração caixa 5 s", "Box breathing 5 s", "Respiración cuadrada 5 s"), 5, 0.3, 10,
                    t("Mesmo ciclo, 5 s por fase.", "Same cycle, 5 s per phase.", "Mismo ciclo, 5 s por fase."),
                ),
                Stage(
                    20, t("Respiração caixa 6 s", "Box breathing 6 s", "Respiración cuadrada 6 s"), 5, 0.25, 10,
                    t("Mesmo ciclo, 6 s por fase.", "Same cycle, 6 s per phase.", "Mismo ciclo, 6 s por fase."),
                ),
            ),
            unit = t("ciclos", "cycles", "ciclos"),
            focus = Focus.Breathing,
        ),
        Exercise(
            "breath_hold", Category.FOCUS, Kind.TIME, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Fôlego", "Breath hold", "Apnea"), 20, 2.0, 90,
                    t(
                        "Sentado. Três respirações guiadas, prende o ar e toca quando soltar. Nunca na água; tonteou, solta.",
                        "Seated. Three guided breaths, hold your breath and tap when you let go. Never in water; if you feel dizzy, breathe.",
                        "Sentado. Tres respiraciones guiadas, aguanta el aire y toca cuando lo sueltes. Nunca en el agua; si te mareas, respira.",
                    ),
                ),
            ),
            focus = Focus.BreathHold,
        ),
        Exercise(
            "knee_raise", Category.LIGHT, Kind.REPS, Anim.KNEE_RAISE, false, true,
            listOf(
                Stage(
                    1, t("Elevação de joelho em pé", "Standing knee raise", "Elevación de rodilla de pie"), 8, 0.5, 20,
                    t(
                        "Em pé, sobe um joelho até a altura do quadril e desce devagar. Sem pular.",
                        "Standing, lift one knee to hip height and lower slowly. No jumping.",
                        "De pie, sube una rodilla hasta la cadera y baja despacio. Sin saltar.",
                    ),
                ),
            ),
        ),
        Exercise(
            "wall_sit", Category.LIGHT, Kind.TIME, Anim.WALL_SIT, false, false,
            listOf(
                Stage(
                    1, t("Cadeirinha na parede", "Wall sit", "Sentadilla en pared"), 15, 2.0, 75,
                    t(
                        "Costas na parede, joelhos em 90 graus. Respira normal.",
                        "Back against the wall, knees at 90 degrees. Breathe normally.",
                        "Espalda en la pared, rodillas a 90 grados. Respira normal.",
                    ),
                ),
            ),
        ),
        Exercise(
            "calf_raise", Category.LIGHT, Kind.REPS, Anim.CALF_RAISE, false, false,
            listOf(
                Stage(
                    1, t("Panturrilha em pé", "Standing calf raise", "Elevación de talones"), 10, 0.6, 25,
                    t(
                        "Sobe na ponta dos pés, segura 1 s em cima e desce devagar.",
                        "Rise onto your toes, hold 1 s at the top and lower slowly.",
                        "Sube a la punta de los pies, aguanta 1 s arriba y baja despacio.",
                    ),
                ),
            ),
        ),
        Exercise(
            "arm_circles", Category.LIGHT, Kind.TIME, Anim.LATERAL_RAISE, false, false,
            listOf(
                Stage(
                    1, t("Círculos com os braços", "Arm circles", "Círculos con los brazos"), 20, 2.0, 60,
                    t(
                        "Braços abertos na altura do ombro, círculos pequenos. Troca o sentido na metade.",
                        "Arms out at shoulder height, small circles. Switch direction halfway.",
                        "Brazos abiertos a la altura del hombro, círculos pequeños. Cambia de sentido a la mitad.",
                    ),
                ),
            ),
        ),
        Exercise(
            "donkey_kick", Category.MIXED, Kind.REPS, Anim.KICKBACK, false, true,
            listOf(
                Stage(
                    1, t("Coice de quatro apoios", "Donkey kick", "Patada de glúteo"), 8, 0.5, 20,
                    t(
                        "De quatro apoios, empurra o calcanhar pro teto com o joelho dobrado. Aperta o glúteo em cima.",
                        "On all fours, push your heel to the ceiling with the knee bent. Squeeze your glute at the top.",
                        "En cuatro apoyos, empuja el talón al techo con la rodilla doblada. Aprieta el glúteo arriba.",
                    ),
                ),
            ),
        ),
        Exercise(
            "side_leg_raise", Category.MIXED, Kind.REPS, Anim.SIDE_LEG_RAISE, false, true,
            listOf(
                Stage(
                    1, t("Elevação de perna deitado de lado", "Side-lying leg raise", "Elevación de pierna de lado"), 8, 0.5, 20,
                    t(
                        "Deitado de lado, sobe a perna de cima reta e desce sem encostar.",
                        "Lying on your side, lift the top leg straight and lower without touching.",
                        "Tumbado de lado, sube la pierna de arriba recta y baja sin tocar.",
                    ),
                ),
            ),
        ),
        Exercise(
            "standing_kickback", Category.MIXED, Kind.REPS, Anim.STANDING_KICKBACK, false, true,
            listOf(
                Stage(
                    1, t("Coice em pé", "Standing kickback", "Patada atrás de pie"), 8, 0.5, 20,
                    t(
                        "Em pé, mãos apoiadas numa cadeira ou parede, tronco levemente inclinado. Leva uma perna reta pra trás sem arquear a lombar e volta devagar.",
                        "Standing, hands on a chair or wall, torso leaning slightly forward. Take one leg straight back without arching your lower back and return slowly.",
                        "De pie, manos apoyadas en una silla o pared, tronco ligeramente inclinado. Lleva una pierna recta hacia atrás sin arquear la zona lumbar y vuelve despacio.",
                    ),
                ),
            ),
        ),
        Exercise(
            "standing_leg_raise", Category.MIXED, Kind.REPS, Anim.STANDING_ABDUCTION, false, true,
            listOf(
                Stage(
                    1, t("Elevação lateral de perna em pé", "Standing side leg raise", "Elevación lateral de pierna de pie"), 8, 0.5, 20,
                    t(
                        "Em pé, mãos na cintura ou apoiadas numa cadeira. Sobe uma perna reta pro lado sem inclinar o tronco e desce sem encostar o pé.",
                        "Standing, hands on your waist or on a chair. Lift one leg straight out to the side without leaning your torso and lower without touching the floor.",
                        "De pie, manos en la cintura o apoyadas en una silla. Sube una pierna recta hacia el lado sin inclinar el tronco y baja sin apoyar el pie.",
                    ),
                ),
            ),
        ),
        Exercise(
            "sunbath", Category.MIXED, Kind.TIME, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Tomar sol", "Get some sun", "Tomar el sol"), 600, 0.0, 600,
                    t(
                        "10 minutos no sol, braços e pernas de fora. Prefere antes das 10 h ou depois das 16 h.",
                        "10 minutes in the sun, arms and legs uncovered. Prefer before 10 am or after 4 pm.",
                        "10 minutos al sol, brazos y piernas al descubierto. Mejor antes de las 10 h o después de las 16 h.",
                    ),
                ),
            ),
            sets = 1,
        ),
        Exercise(
            "forward_fold", Category.FLEXIBILITY, Kind.TIME, Anim.FORWARD_FOLD, false, false,
            listOf(
                Stage(
                    1, t("Alongamento sentado à frente", "Seated forward fold", "Flexión sentada hacia delante"), 20, 2.0, 60,
                    t(
                        "Sentado, pernas esticadas, leva as mãos na direção dos pés sem forçar.",
                        "Seated, legs straight, reach your hands toward your feet without forcing.",
                        "Sentado, piernas estiradas, lleva las manos hacia los pies sin forzar.",
                    ),
                ),
            ),
        ),
        Exercise(
            "child_pose", Category.FLEXIBILITY, Kind.TIME, Anim.CHILD_POSE, false, false,
            listOf(
                Stage(
                    1, t("Postura da criança", "Child's pose", "Postura del niño"), 20, 2.0, 75,
                    t(
                        "Senta nos calcanhares, testa no chão, braços esticados à frente.",
                        "Sit back on your heels, forehead on the floor, arms stretched forward.",
                        "Siéntate sobre los talones, frente en el suelo, brazos estirados al frente.",
                    ),
                ),
            ),
        ),
        Exercise(
            "cobra", Category.FLEXIBILITY, Kind.TIME, Anim.COBRA, false, false,
            listOf(
                Stage(
                    1, t("Cobra", "Cobra stretch", "Cobra"), 15, 1.5, 45,
                    t(
                        "De bruços, sobe o peito com as mãos no chão. Quadril fica no chão.",
                        "Lying face down, lift your chest with your hands on the floor. Hips stay down.",
                        "Boca abajo, sube el pecho con las manos en el suelo. La cadera queda en el suelo.",
                    ),
                ),
            ),
        ),
        Exercise(
            "hip_flexor_stretch", Category.FLEXIBILITY, Kind.TIME, Anim.LUNGE_STRETCH, false, false,
            listOf(
                Stage(
                    1, t("Alongamento do quadril", "Hip flexor stretch", "Estiramiento de cadera"), 20, 2.0, 60,
                    t(
                        "Joelho de trás no chão, quadril pra frente, braços pra cima. Troca o lado a cada série.",
                        "Back knee on the floor, hips forward, arms up. Switch sides every set.",
                        "Rodilla de atrás en el suelo, cadera adelante, brazos arriba. Cambia de lado en cada serie.",
                    ),
                ),
            ),
        ),
        Exercise(
            "finger_grip", Category.GRIP, Kind.REPS, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Handgrip de dedos: 4 juntos", "Finger gripper: all 4", "Handgrip de dedos: los 4"), 10, 1.0, 30,
                    t(
                        "Dedão de apoio, aperta os 4 dedos juntos até o fim e solta devagar. Série 1 mão direita, série 2 mão esquerda.",
                        "Thumb as the base, squeeze all 4 fingers to the end and release slowly. Set 1 right hand, set 2 left hand.",
                        "Pulgar de apoyo, aprieta los 4 dedos juntos hasta el final y suelta despacio. Serie 1 mano derecha, serie 2 mano izquierda.",
                    ),
                ),
            ),
        ),
        Exercise(
            "finger_grip_single", Category.GRIP, Kind.REPS, Anim.BREATHE, false, false,
            listOf(
                Stage(
                    1, t("Handgrip de dedos: um por vez", "Finger gripper: one at a time", "Handgrip de dedos: uno a uno"), 5, 0.4, 15,
                    t(
                        "Aperta só um dedo, do indicador ao mínimo, sem os outros descerem junto. Série 1 mão direita, série 2 mão esquerda.",
                        "Squeeze one finger alone, from index to pinky, without the others going down with it. Set 1 right hand, set 2 left hand.",
                        "Aprieta un solo dedo, del índice al meñique, sin que los demás bajen con él. Serie 1 mano derecha, serie 2 mano izquierda.",
                    ),
                ),
            ),
            unit = t("por dedo", "per finger", "por dedo"),
        ),
        Exercise(
            "grip_hold", Category.GRIP, Kind.TIME, Anim.BREATHE, false, false,
            // the hold grows 1 s per level up to 20 s; then the load goes up 5 kg and the hold restarts at 10 s
            GRIP_LOADS.mapIndexed { i, kg ->
                Stage(
                    if (i == 0) 1 else 5 + i * 11, t("Handgrip $kg kg: segura", "Gripper $kg kg: hold", "Handgrip $kg kg: aguanta"), if (i == 0) 6 else 10, 1.0, 20,
                    t(
                        "Regula em $kg kg, fecha até o fim e segura fechado. Série 1 mão direita, série 2 mão esquerda.",
                        "Set it to $kg kg, close it all the way and hold it closed. Set 1 right hand, set 2 left hand.",
                        "Ajústalo a $kg kg, ciérralo hasta el final y aguanta cerrado. Serie 1 mano derecha, serie 2 mano izquierda.",
                    ),
                )
            },
        ),
        Exercise(
            "band_lateral_raise", Category.BAND, Kind.REPS, Anim.LATERAL_RAISE, false, false,
            listOf(
                Stage(
                    1, t("Elevação lateral com corda elástica", "Resistance tube lateral raise", "Elevación lateral con cuerda elástica"), 8, 0.5, 18,
                    t(
                        "Pisa na corda com os dois pés, braços levemente dobrados ao lado do corpo. Sobe pelos lados até a linha do ombro e desce devagar.",
                        "Stand on the tube with both feet, arms slightly bent at your sides. Raise them out to shoulder height and lower slowly.",
                        "Pisa la cuerda con los dos pies, brazos ligeramente doblados a los lados. Sube por los lados hasta la línea del hombro y baja despacio.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_squat", Category.BAND, Kind.REPS, Anim.BAND_SQUAT, false, false,
            listOf(
                Stage(
                    1, t("Agachamento com corda elástica", "Resistance tube squat", "Sentadilla con cuerda elástica"), 8, 0.6, 20,
                    t(
                        "Pisa na corda com os pés na largura do ombro, pegadores na altura dos ombros. Desce como se fosse sentar e sobe.",
                        "Stand on the tube with feet shoulder-width apart, handles up by your shoulders. Lower as if sitting down and stand back up.",
                        "Pisa la cuerda con los pies al ancho de hombros, agarres a la altura de los hombros. Baja como si fueras a sentarte y sube.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_shrug", Category.BAND, Kind.REPS, Anim.SHRUG, false, false,
            listOf(
                Stage(
                    1, t("Encolhimento com corda elástica", "Resistance tube shrug", "Encogimiento con cuerda elástica"), 10, 0.6, 22,
                    t(
                        "Pisa no meio da corda com os pés afastados, braços retos ao lado do corpo. Sobe os ombros na direção das orelhas e desce devagar.",
                        "Stand on the middle of the tube with a wide stance, arms straight at your sides. Raise your shoulders toward your ears and lower slowly.",
                        "Pisa el centro de la cuerda con los pies separados, brazos rectos a los lados. Sube los hombros hacia las orejas y baja despacio.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_upright_row", Category.BAND, Kind.REPS, Anim.UPRIGHT_ROW, false, false,
            listOf(
                Stage(
                    1, t("Remada alta com corda elástica", "Resistance tube upright row", "Remo al mentón con cuerda elástica"), 8, 0.5, 18,
                    t(
                        "Pisa na corda com os pés na largura do ombro, costas retas. Puxa os pegadores rente ao corpo até a altura dos ombros, cotovelos pra cima.",
                        "Stand on the tube with feet shoulder-width apart, back straight. Pull the handles up close to your body to shoulder height, elbows high.",
                        "Pisa la cuerda con los pies al ancho de hombros, espalda recta. Sube los agarres pegados al cuerpo hasta los hombros, codos arriba.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_pull_apart", Category.BAND, Kind.REPS, Anim.PULL_APART, false, false,
            listOf(
                Stage(
                    1, t("Abertura com fita elástica", "Band pull-apart", "Apertura con cinta elástica"), 8, 0.6, 20,
                    t(
                        "Em pé, segura a fita à frente na altura do ombro, braços esticados. Abre os braços pros lados até a fita encostar no tronco e volta devagar.",
                        "Standing, hold the band in front at shoulder height, arms straight. Open your arms out until the band touches your torso and come back slowly.",
                        "De pie, sujeta la cinta al frente a la altura del hombro, brazos estirados. Abre los brazos hasta que la cinta toque el tronco y vuelve despacio.",
                    ),
                ),
            ),
            band = Band.HANDS,
        ),
        Exercise(
            "band_press", Category.BAND, Kind.REPS, Anim.BAND_PRESS, false, false,
            listOf(
                Stage(
                    1, t("Empurrada em pé com fita elástica", "Standing band press", "Empuje de pie con cinta elástica"), 8, 0.5, 18,
                    t(
                        "Em pé, fita passando pelas costas na altura das axilas, uma ponta em cada mão. Empurra as mãos pra frente até esticar os braços e volta devagar.",
                        "Standing, band around your back at armpit height, one end in each hand. Push your hands forward until your arms are straight and come back slowly.",
                        "De pie, cinta por detrás de la espalda a la altura de las axilas, un extremo en cada mano. Empuja las manos al frente hasta estirar los brazos y vuelve despacio.",
                    ),
                ),
            ),
            band = Band.BACK,
        ),
        Exercise(
            "band_seated_row", Category.BAND, Kind.REPS, Anim.SEATED_ROW, false, false,
            listOf(
                Stage(
                    1, t("Remada sentada com fita elástica", "Seated band row", "Remo sentado con cinta elástica"), 8, 0.6, 20,
                    t(
                        "Sentado com as pernas à frente, fita presa na sola dos pés. Costas retas, puxa os cotovelos pra trás e volta devagar.",
                        "Seated with your legs in front, band around the soles of your feet. Back straight, pull your elbows back and return slowly.",
                        "Sentado con las piernas al frente, cinta en la planta de los pies. Espalda recta, lleva los codos hacia atrás y vuelve despacio.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_curl", Category.BAND, Kind.REPS, Anim.CURL, false, false,
            listOf(
                Stage(
                    1, t("Rosca bíceps com fita elástica", "Band biceps curl", "Curl de bíceps con cinta elástica"), 8, 0.5, 18,
                    t(
                        "Pisa no meio da fita, uma ponta em cada mão. Cotovelos colados no corpo, sobe as mãos até os ombros e desce devagar.",
                        "Stand on the middle of the band, one end in each hand. Elbows tucked to your body, bring your hands up to your shoulders and lower slowly.",
                        "Pisa el centro de la cinta, un extremo en cada mano. Codos pegados al cuerpo, sube las manos hasta los hombros y baja despacio.",
                    ),
                ),
            ),
            band = Band.FEET,
        ),
        Exercise(
            "band_knee_opening", Category.BAND, Kind.REPS, Anim.KNEE_OPENING, false, false,
            listOf(
                Stage(
                    1, t("Abertura de joelhos sentado com fita", "Seated band knee opening", "Apertura de rodillas sentado con cinta"), 10, 0.6, 22,
                    t(
                        "Sentado numa cadeira, fita em volta das coxas logo acima dos joelhos (dá um nó se for tira). Pés no chão, abre os joelhos contra a fita e fecha devagar.",
                        "Seated on a chair, band around your thighs just above the knees (tie it if it is a strip). Feet on the floor, open your knees against the band and close slowly.",
                        "Sentado en una silla, cinta alrededor de los muslos justo encima de las rodillas (haz un nudo si es una tira). Pies en el suelo, abre las rodillas contra la cinta y cierra despacio.",
                    ),
                ),
            ),
            band = Band.KNEES,
        ),
    )

    /** The finger gripper exercise that goes one finger at a time: the set walks through [FINGERS]. */
    const val SINGLE_FINGER = "finger_grip_single"

    /** One hand per set: right on the first, left on the second. */
    val alternatingHands = setOf("finger_grip", "finger_grip_single", "grip_hold")

    /** Hand that works on set [n] (0-based) of an alternating exercise; with one arm injured the healthy hand takes both sets. */
    fun leftHandOnSet(n: Int, relief: Relief?): Boolean = if (relief is Relief.OneSide) relief.left else n % 2 == 1

    fun ofCategory(c: Category) = all.filter { it.category == c }

    /**
     * Exercises left out are counted by hand (target + Done button): push-up (hand still on the floor), bridge (the watch on the arm does not follow the hips), overhead triceps extension (0 to 3 in the real sets) and side bend (no real recording to tune a threshold yet). The elastic exercises are all counted by hand too: the elastic pulls the wrist differently from a weight and there is no real recording of them yet.
     */
    val detections: Map<String, Detection> = mapOf(
        "squat" to Detection.Vertical(0.35f),
        // lunge: switching feet gives bumps of +1.4 to +3.3 m/s2; a real lunge goes over +3 every ~2.5 s
        "lunge" to Detection.Vertical(0.3f, relative = 0.55f, interval = 1.5f),
        "romanian_deadlift" to Detection.Vertical(0.3f),
        "row" to Detection.Vertical(0.35f),
        "press" to Detection.Vertical(0.35f),
        "curl" to Detection.Angle(55f, 25f),
        "lateral_raise" to Detection.Angle(45f, 20f),
        "swing" to Detection.Angle(50f, 20f),
        "crunch" to Detection.Angle(30f, 12f),
        "barbell_squat" to Detection.Vertical(0.35f),
        "barbell_deadlift" to Detection.Vertical(0.3f),
        "barbell_row" to Detection.Vertical(0.35f),
        "barbell_press" to Detection.Vertical(0.35f),
        "barbell_curl" to Detection.Angle(55f, 25f),
        "barbell_floor_press" to Detection.Vertical(0.3f),
        "jumps" to Detection.Jump(0.22f),
    )

    val defaults = setOf("squat", "pushup", "row", "plank", "jumping_jack")

    fun byId(id: String) = all.first { it.id == id }
}
