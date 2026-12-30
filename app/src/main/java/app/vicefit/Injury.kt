package app.vicefit

/** A limb that can be marked as injured in the settings. */
enum class Limb(val arm: Boolean, val left: Boolean, val labelText: Localized) {
    LEFT_ARM(true, true, t("Braço esquerdo", "Left arm", "Brazo izquierdo")),
    RIGHT_ARM(true, false, t("Braço direito", "Right arm", "Brazo derecho")),
    LEFT_LEG(false, true, t("Perna esquerda", "Left leg", "Pierna izquierda")),
    RIGHT_LEG(false, false, t("Perna direita", "Right leg", "Pierna derecha")),
    ;

    val label: String get() = labelText.text
}

/** What an injury does to an exercise. Either way it counts as done for the day while the injury lasts. */
sealed interface Relief {
    /** Loads an injured limb and has no one-sided version: nothing to do. */
    data object Excused : Relief

    /** Can be done with the healthy side only; [left] tells which side that is. */
    data class OneSide(val left: Boolean) : Relief
}

/**
 * Injury mode. Each exercise is tagged with the limbs it loads (weight, support or impact). When a loaded limb is marked as injured the exercise counts as done until the injury is cleared; it can still be opened and done.
 */
object Injury {
    /** Exercises that load the arms: holding weight, pushing, or supporting the body on the hands. */
    val arms = setOf(
        "pushup", "row", "press", "curl", "plank", "lateral_raise", "triceps", "swing", "climber", "jumping_jack", "romanian_deadlift",
        "barbell_squat", "barbell_deadlift", "barbell_row", "barbell_press", "barbell_curl", "barbell_floor_press",
        "arm_circles", "cobra", "donkey_kick", "aim", "finger_grip", "finger_grip_single", "grip_hold",
        "band_lateral_raise", "band_squat", "band_shrug", "band_upright_row", "band_pull_apart", "band_press", "band_seated_row", "band_curl",
        "floor_fly", "pullover",
    )

    /** Exercises that load the legs: squatting, jumping, running, kneeling or stretching them. */
    val legs = setOf(
        "squat", "lunge", "romanian_deadlift", "jumping_jack", "bridge", "swing", "climber", "barbell_squat", "barbell_deadlift",
        "run_in_place", "jumps", "timed_jumps", "knee_raise", "wall_sit", "calf_raise", "donkey_kick", "side_leg_raise",
        "hip_flexor_stretch", "forward_fold", "child_pose", "balance", "band_squat", "band_knee_opening",
        "sumo_squat", "standing_kickback", "standing_leg_raise", "standing_oblique_crunch",
    )

    /** Exercises where each side works alone, so the healthy side can still train. */
    val oneSided = setOf("row", "press", "curl", "lateral_raise", "arm_circles", "side_leg_raise", "hip_flexor_stretch", "finger_grip", "finger_grip_single", "grip_hold", "band_lateral_raise", "band_curl", "floor_fly", "standing_kickback", "standing_leg_raise")

    fun relief(id: String, injured: Set<Limb>): Relief? {
        val hit = injured.filter { (it.arm && id in arms) || (!it.arm && id in legs) }
        if (hit.isEmpty()) {
            return null
        }
        val left = hit.first().left
        if (id in oneSided && hit.all { it.left == left }) {
            return Relief.OneSide(left = !left)
        }

        return Relief.Excused
    }

    /** Text shown on the exercise while it is covered by an injury. */
    fun note(relief: Relief): String = when (relief) {
        Relief.Excused -> tr(
            "Lesão marcada: já conta como feito. Só faz se não doer.",
            "Injury marked: it already counts as done. Only do it if it does not hurt.",
            "Lesión marcada: ya cuenta como hecho. Hazlo solo si no duele.",
        )

        is Relief.OneSide -> if (relief.left) {
            tr(
                "Lesão marcada: faz só o lado esquerdo. Já conta como feito.",
                "Injury marked: do the left side only. It already counts as done.",
                "Lesión marcada: haz solo el lado izquierdo. Ya cuenta como hecho.",
            )
        } else {
            tr(
                "Lesão marcada: faz só o lado direito. Já conta como feito.",
                "Injury marked: do the right side only. It already counts as done.",
                "Lesión marcada: haz solo el lado derecho. Ya cuenta como hecho.",
            )
        }
    }
}
