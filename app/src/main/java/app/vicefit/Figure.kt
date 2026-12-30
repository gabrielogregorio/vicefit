package app.vicefit

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pose in a 100x100 box (y down, floor at 90). Points: head, neck, hip, kneeL, footL, kneeR, footR, elbowL, handL, elbowR, handR.
 */
class Pose(vararg xy: Float) {
    val p: List<Offset> = xy.toList().chunked(2).map { Offset(it[0], it[1]) }

    fun lerp(o: Pose, t: Float): List<Offset> = p.zip(o.p) { a, b -> a + (b - a) * t }
}

/** Where the elastic runs on the figure: from the hands to the feet, between the hands, around the back, or around the knees. */
enum class Band { FEET, HANDS, BACK, KNEES }

enum class Anim(val a: Pose, val b: Pose, val ms: Int) {
    SQUAT(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 60f, 32f, 72f, 32f, 60f, 32f, 72f, 32f),
        Pose(57f, 35f, 54f, 45f, 38f, 67f, 60f, 70f, 52f, 90f, 60f, 70f, 52f, 90f, 64f, 47f, 76f, 47f, 64f, 47f, 76f, 47f),
        1400,
    ),
    PUSHUP(
        Pose(20f, 56f, 30f, 62f, 60f, 73f, 74f, 80f, 88f, 88f, 74f, 80f, 88f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        Pose(20f, 74f, 30f, 79f, 60f, 82f, 74f, 85f, 88f, 88f, 74f, 85f, 88f, 88f, 42f, 80f, 30f, 88f, 42f, 80f, 30f, 88f),
        1300,
    ),
    ROW(
        Pose(73f, 35f, 64f, 40f, 40f, 56f, 47f, 72f, 44f, 90f, 47f, 72f, 44f, 90f, 64f, 55f, 64f, 69f, 64f, 55f, 64f, 69f),
        Pose(73f, 35f, 64f, 40f, 40f, 56f, 47f, 72f, 44f, 90f, 47f, 72f, 44f, 90f, 50f, 44f, 59f, 56f, 50f, 44f, 59f, 56f),
        1300,
    ),
    PRESS(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 60f, 36f, 57f, 24f, 60f, 36f, 57f, 24f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 55f, 16f, 54f, 4f, 55f, 16f, 54f, 4f),
        1400,
    ),
    CURL(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 59f, 31f, 51f, 42f, 59f, 31f),
        1200,
    ),
    LUNGE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 54f, 72f, 52f, 90f, 48f, 72f, 46f, 90f, 50f, 42f, 50f, 56f, 50f, 42f, 50f, 56f),
        Pose(50f, 31f, 50f, 42f, 48f, 67f, 66f, 72f, 68f, 90f, 38f, 86f, 26f, 90f, 50f, 55f, 50f, 68f, 50f, 55f, 50f, 68f),
        1500,
    ),
    ROMANIAN_DEADLIFT(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 52f, 42f, 53f, 56f, 52f, 42f, 53f, 56f),
        Pose(75f, 41f, 66f, 45f, 42f, 55f, 49f, 72f, 47f, 90f, 49f, 72f, 47f, 90f, 64f, 58f, 60f, 72f, 64f, 58f, 60f, 72f),
        1600,
    ),
    PLANK(
        Pose(20f, 66f, 30f, 72f, 60f, 76f, 74f, 82f, 88f, 88f, 74f, 82f, 88f, 88f, 30f, 88f, 42f, 88f, 30f, 88f, 42f, 88f),
        Pose(20f, 65f, 30f, 71f, 60f, 74f, 74f, 81f, 88f, 88f, 74f, 81f, 88f, 88f, 30f, 88f, 42f, 88f, 30f, 88f, 42f, 88f),
        1800,
    ),
    JUMPING_JACK(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 41f, 41f, 54f, 57f, 41f, 59f, 54f),
        Pose(50f, 14f, 50f, 25f, 50f, 52f, 40f, 70f, 31f, 88f, 60f, 70f, 69f, 88f, 37f, 19f, 43f, 6f, 63f, 19f, 57f, 6f),
        650,
    ),
    BRIDGE(
        Pose(14f, 83f, 24f, 86f, 52f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 36f, 88f, 48f, 88f, 36f, 88f, 48f, 88f),
        Pose(14f, 83f, 24f, 84f, 52f, 66f, 69f, 64f, 80f, 88f, 69f, 64f, 80f, 88f, 36f, 88f, 48f, 88f, 36f, 88f, 48f, 88f),
        1400,
    ),
    LATERAL_RAISE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 42f, 42f, 56f, 57f, 42f, 58f, 56f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 36f, 31f, 23f, 30f, 64f, 31f, 77f, 30f),
        1400,
    ),
    SIDE_BEND(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 42f, 42f, 56f, 57f, 42f, 58f, 56f),
        Pose(66f, 22f, 60f, 31f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 52f, 44f, 48f, 57f, 66f, 46f, 65f, 61f),
        1600,
    ),
    TRICEPS(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 12f, 42f, 24f, 54f, 12f, 42f, 24f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 12f, 55f, 0f, 54f, 12f, 55f, 0f),
        1300,
    ),
    SWING(
        Pose(70f, 37f, 62f, 41f, 41f, 58f, 51f, 72f, 49f, 90f, 51f, 72f, 49f, 90f, 57f, 54f, 49f, 67f, 57f, 54f, 49f, 67f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 32f, 75f, 32f, 62f, 32f, 75f, 32f),
        900,
    ),
    CRUNCH(
        Pose(16f, 82f, 25f, 85f, 52f, 86f, 66f, 69f, 78f, 88f, 66f, 69f, 78f, 88f, 22f, 76f, 16f, 74f, 22f, 76f, 16f, 74f),
        Pose(29f, 70f, 34f, 77f, 52f, 86f, 66f, 69f, 78f, 88f, 66f, 69f, 78f, 88f, 31f, 66f, 25f, 66f, 31f, 66f, 25f, 66f),
        1300,
    ),
    CLIMBER(
        Pose(20f, 57f, 30f, 63f, 58f, 70f, 48f, 76f, 56f, 88f, 74f, 80f, 88f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        Pose(20f, 57f, 30f, 63f, 58f, 70f, 74f, 80f, 88f, 88f, 48f, 76f, 56f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        500,
    ),
    BARBELL_SQUAT(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 44f, 36f, 47f, 27f, 44f, 36f, 47f, 27f),
        Pose(57f, 35f, 54f, 45f, 38f, 67f, 60f, 70f, 52f, 90f, 60f, 70f, 52f, 90f, 48f, 53f, 52f, 44f, 48f, 53f, 52f, 44f),
        1500,
    ),
    FLOOR_PRESS(
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 34f, 88f, 34f, 74f, 34f, 88f, 34f, 74f),
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 32f, 72f, 32f, 58f, 32f, 72f, 32f, 58f),
        1300,
    ),
    JUMP(
        Pose(50f, 22f, 50f, 33f, 50f, 58f, 55f, 73f, 50f, 90f, 55f, 73f, 50f, 90f, 45f, 45f, 41f, 56f, 45f, 45f, 41f, 56f),
        Pose(50f, 9f, 50f, 20f, 50f, 47f, 51f, 64f, 50f, 80f, 51f, 64f, 50f, 80f, 55f, 13f, 58f, 3f, 55f, 13f, 58f, 3f),
        450,
    ),
    RUN(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 62f, 58f, 60f, 75f, 52f, 72f, 50f, 90f, 42f, 39f, 47f, 49f, 58f, 39f, 62f, 29f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 62f, 58f, 60f, 75f, 58f, 39f, 62f, 29f, 42f, 39f, 47f, 49f),
        330,
    ),
    AIM(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 30f, 74f, 30f, 62f, 30f, 74f, 30f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 31f, 74f, 31.5f, 62f, 31f, 74f, 31.5f),
        900,
    ),
    BALANCE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 51f, 72f, 50f, 90f, 62f, 62f, 60f, 78f, 40f, 34f, 29f, 38f, 60f, 34f, 71f, 38f),
        Pose(51f, 17f, 51f, 28f, 50f, 55f, 51f, 72f, 50f, 90f, 62f, 63f, 60f, 79f, 40f, 32f, 29f, 35f, 60f, 36f, 71f, 41f),
        1600,
    ),
    REFLEX(
        Pose(50f, 18f, 50f, 29f, 50f, 55f, 54f, 72f, 56f, 90f, 46f, 72f, 44f, 90f, 58f, 40f, 60f, 30f, 56f, 42f, 60f, 32f),
        Pose(51f, 18f, 51f, 29f, 50f, 55f, 54f, 72f, 56f, 90f, 46f, 72f, 44f, 90f, 64f, 30f, 78f, 29f, 56f, 42f, 60f, 32f),
        600,
    ),
    BREATHE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 15.5f, 50f, 26.5f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 54f, 40f, 58f, 52f, 54f, 40f, 58f, 52f),
        4000,
    ),
    KICKBACK(
        Pose(22f, 58f, 30f, 62f, 60f, 62f, 60f, 88f, 80f, 88f, 60f, 88f, 80f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        Pose(22f, 58f, 30f, 62f, 60f, 62f, 76f, 60f, 92f, 52f, 60f, 88f, 80f, 88f, 30f, 75f, 30f, 88f, 30f, 75f, 30f, 88f),
        1500,
    ),
    SIDE_LEG_RAISE(
        Pose(14f, 78f, 24f, 81f, 52f, 84f, 69f, 84f, 87f, 85f, 69f, 87f, 87f, 88f, 38f, 78f, 48f, 82f, 24f, 88f, 13f, 88f),
        Pose(14f, 78f, 24f, 81f, 52f, 84f, 67f, 71f, 82f, 59f, 69f, 87f, 87f, 88f, 38f, 78f, 48f, 82f, 24f, 88f, 13f, 88f),
        1500,
    ),
    KNEE_RAISE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 64f, 57f, 62f, 74f, 52f, 72f, 50f, 90f, 54f, 41f, 60f, 50f, 48f, 42f, 46f, 55f),
        1300,
    ),
    WALL_SIT(
        Pose(40f, 36f, 40f, 47f, 40f, 68f, 60f, 68f, 60f, 90f, 60f, 68f, 60f, 90f, 47f, 58f, 56f, 64f, 47f, 58f, 56f, 64f),
        Pose(40f, 36.5f, 40f, 47.5f, 40f, 68.5f, 60f, 68.5f, 60f, 90f, 60f, 68.5f, 60f, 90f, 47f, 58.5f, 56f, 64.5f, 47f, 58.5f, 56f, 64.5f),
        1800,
    ),
    CALF_RAISE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 51f, 42f, 53f, 56f, 51f, 42f, 53f, 56f),
        Pose(50f, 12f, 50f, 23f, 50f, 50f, 52f, 68f, 51f, 86f, 52f, 68f, 51f, 86f, 51f, 37f, 53f, 51f, 51f, 37f, 53f, 51f),
        1100,
    ),
    FORWARD_FOLD(
        Pose(40f, 52f, 40f, 62f, 40f, 86f, 60f, 86f, 82f, 86f, 60f, 86f, 82f, 86f, 50f, 70f, 58f, 78f, 50f, 70f, 58f, 78f),
        Pose(62f, 68f, 54f, 71f, 40f, 86f, 60f, 86f, 82f, 86f, 60f, 86f, 82f, 86f, 66f, 78f, 78f, 82f, 66f, 78f, 78f, 82f),
        3000,
    ),
    CHILD_POSE(
        Pose(26f, 82f, 34f, 79f, 62f, 74f, 58f, 88f, 80f, 88f, 58f, 88f, 80f, 88f, 22f, 86f, 10f, 88f, 22f, 86f, 10f, 88f),
        Pose(26f, 83f, 34f, 80f, 62f, 75f, 58f, 88f, 80f, 88f, 58f, 88f, 80f, 88f, 22f, 86.5f, 10f, 88f, 22f, 86.5f, 10f, 88f),
        3500,
    ),
    COBRA(
        Pose(16f, 80f, 25f, 83f, 55f, 86f, 72f, 87f, 90f, 88f, 72f, 87f, 90f, 88f, 26f, 88f, 36f, 88f, 26f, 88f, 36f, 88f),
        Pose(24f, 58f, 29f, 68f, 55f, 86f, 72f, 87f, 90f, 88f, 72f, 87f, 90f, 88f, 33f, 78f, 36f, 88f, 33f, 78f, 36f, 88f),
        3000,
    ),
    LUNGE_STRETCH(
        Pose(50f, 31f, 50f, 42f, 48f, 67f, 66f, 72f, 68f, 90f, 38f, 86f, 26f, 90f, 53f, 28f, 54f, 14f, 53f, 28f, 54f, 14f),
        Pose(51f, 33f, 51f, 44f, 50f, 69f, 67f, 72f, 68f, 90f, 39f, 87f, 26f, 90f, 54f, 30f, 56f, 16f, 54f, 30f, 56f, 16f),
        2800,
    ),
    TWIST(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 35f, 35f, 43f, 37f, 55f, 37f, 46f, 37f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 45f, 37f, 54f, 37f, 65f, 35f, 57f, 37f),
        900,
    ),
    STANDING_OBLIQUE(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 38f, 22f, 46f, 16f, 62f, 22f, 54f, 16f),
        Pose(44f, 19f, 46f, 29f, 50f, 55f, 35f, 52f, 33f, 68f, 54f, 72f, 55f, 90f, 34f, 27f, 40f, 19f, 57f, 23f, 49f, 17f),
        1300,
    ),
    SUMO_SQUAT(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 42f, 72f, 36f, 90f, 58f, 72f, 64f, 90f, 45f, 42f, 49f, 54f, 55f, 42f, 51f, 54f),
        Pose(50f, 30f, 50f, 41f, 50f, 66f, 33f, 70f, 36f, 90f, 67f, 70f, 64f, 90f, 45f, 54f, 49f, 66f, 55f, 54f, 51f, 66f),
        1500,
    ),
    STANDING_KICKBACK(
        Pose(52f, 17f, 51f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 58f, 40f, 66f, 44f, 58f, 40f, 66f, 44f),
        Pose(56f, 19f, 54f, 29f, 50f, 55f, 39f, 68f, 26f, 77f, 52f, 72f, 50f, 90f, 60f, 41f, 67f, 45f, 60f, 41f, 67f, 45f),
        1400,
    ),
    STANDING_ABDUCTION(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 40f, 43f, 47f, 53f, 60f, 43f, 53f, 53f),
        Pose(52f, 17f, 51f, 28f, 50f, 55f, 37f, 68f, 26f, 81f, 54f, 72f, 55f, 90f, 41f, 43f, 47f, 53f, 61f, 43f, 53f, 53f),
        1300,
    ),
    FLOOR_FLY(
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 32f, 84f, 37f, 79f, 32f, 84f, 37f, 79f),
        Pose(16f, 82f, 26f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 28f, 71f, 30f, 57f, 28f, 71f, 30f, 57f),
        1500,
    ),
    PULLOVER(
        Pose(18f, 82f, 28f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 15f, 73f, 5f, 78f, 15f, 73f, 5f, 78f),
        Pose(18f, 82f, 28f, 85f, 54f, 86f, 68f, 69f, 80f, 88f, 68f, 69f, 80f, 88f, 28f, 71f, 29f, 57f, 28f, 71f, 29f, 57f),
        1600,
    ),
    BAND_SQUAT(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 57f, 40f, 56f, 29f, 57f, 40f, 56f, 29f),
        Pose(57f, 35f, 54f, 45f, 38f, 67f, 60f, 70f, 52f, 90f, 60f, 70f, 52f, 90f, 62f, 56f, 61f, 45f, 62f, 56f, 61f, 45f),
        1500,
    ),
    SHRUG(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 44f, 72f, 40f, 90f, 56f, 72f, 60f, 90f, 42f, 42f, 40f, 56f, 58f, 42f, 60f, 56f),
        Pose(50f, 15.5f, 50f, 24f, 50f, 55f, 44f, 72f, 40f, 90f, 56f, 72f, 60f, 90f, 41f, 38f, 40f, 52f, 59f, 38f, 60f, 52f),
        1100,
    ),
    UPRIGHT_ROW(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 44f, 42f, 47f, 55f, 56f, 42f, 53f, 55f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 35f, 25f, 46f, 31f, 65f, 25f, 54f, 31f),
        1300,
    ),
    PULL_APART(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 43f, 34f, 46f, 31f, 57f, 34f, 54f, 31f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 46f, 72f, 45f, 90f, 54f, 72f, 55f, 90f, 37f, 29f, 24f, 30f, 63f, 29f, 76f, 30f),
        1300,
    ),
    BAND_PRESS(
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 45f, 40f, 56f, 36f, 45f, 40f, 56f, 36f),
        Pose(50f, 17f, 50f, 28f, 50f, 55f, 52f, 72f, 50f, 90f, 52f, 72f, 50f, 90f, 62f, 32f, 75f, 33f, 62f, 32f, 75f, 33f),
        1300,
    ),
    SEATED_ROW(
        Pose(41f, 52f, 40f, 62f, 40f, 86f, 60f, 86f, 82f, 86f, 60f, 86f, 82f, 86f, 53f, 68f, 66f, 73f, 53f, 68f, 66f, 73f),
        Pose(39f, 52f, 40f, 62f, 40f, 86f, 60f, 86f, 82f, 86f, 60f, 86f, 82f, 86f, 32f, 73f, 45f, 72f, 32f, 73f, 45f, 72f),
        1400,
    ),
    KNEE_OPENING(
        Pose(50f, 30f, 50f, 41f, 50f, 66f, 45f, 70f, 45f, 90f, 55f, 70f, 55f, 90f, 43f, 54f, 46f, 66f, 57f, 54f, 54f, 66f),
        Pose(50f, 30f, 50f, 41f, 50f, 66f, 34f, 70f, 40f, 90f, 66f, 70f, 60f, 90f, 41f, 54f, 40f, 67f, 59f, 54f, 60f, 67f),
        1300,
    ),
}

/** Figure of an exercise: the hand with the working fingers for the grippers, the body for everything else. */
@Composable
fun ExerciseFigure(
    ex: Exercise,
    modifier: Modifier = Modifier,
    color: Color = Gta.Strength,
    running: Boolean = true,
    fingers: Set<Int> = FINGERS.indices.toSet(),
    left: Boolean = false,
) {
    if (ex.id in Catalog.alternatingHands) {
        HandFigure(fingers, left, ex.kind == Kind.TIME, modifier, color, running)

        return
    }
    Figure(ex.anim, ex.dumbbell, modifier, running, color, ex.barbell, ex.band)
}

/**
 * Hand seen from the back, in a 100x100 box: the [fingers] to press (0 = index … 3 = pinky) are lit and close on the gripper, the others stay dim and open. [hold] keeps them closed (squeeze and hold). [left] mirrors it: the thumb always points to the body.
 */
@Composable
fun HandFigure(fingers: Set<Int>, left: Boolean, hold: Boolean, modifier: Modifier = Modifier, color: Color = Gta.Grip, running: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "hand")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (running) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(650, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )

    Canvas(modifier) {
        val side = size.minDimension
        val ox = (size.width - side) / 2
        val oy = (size.height - side) / 2
        fun P(x: Float, y: Float) = Offset(ox + (if (left) 100f - x else x) / 100f * side, oy + y / 100f * side)
        val thick = side * 0.105f
        val dim = Gta.Gray.copy(alpha = 0.45f)

        // palm and wrist
        drawLine(dim, P(51f, 62f), P(51f, 84f), side * 0.42f, StrokeCap.Round)
        drawLine(dim, P(51f, 86f), P(51f, 97f), side * 0.26f, StrokeCap.Butt)
        // thumb: the base the gripper rests on
        drawLine(dim, P(31f, 76f), P(15f, 58f), thick, StrokeCap.Round)

        val bases = listOf(34f, 45.5f, 57f, 68.5f)
        val lengths = listOf(31f, 37f, 33f, 25f)
        bases.forEachIndexed { i, x ->
            val on = i in fingers
            // a working finger closes to 55% of its length; on a hold it stays closed and only breathes a little
            val closed = if (!on) 0f else if (hold) 0.85f + 0.15f * t else t
            val tip = 50f - lengths[i] * (1f - 0.45f * closed)
            if (on) {
                drawLine(color.copy(alpha = 0.18f), P(x, 50f), P(x, tip), thick * 1.9f, StrokeCap.Round)
            }
            drawLine(if (on) color else dim, P(x, 50f), P(x, tip), thick, StrokeCap.Round)
            if (on) {
                drawCircle(Color.White.copy(alpha = 0.85f), thick * 0.28f, P(x, tip))
            }
        }
    }
}

/** Neon figure looping between poses A and B. */
@Composable
fun Figure(
    anim: Anim,
    dumbbell: Boolean,
    modifier: Modifier = Modifier,
    running: Boolean = true,
    color: Color = Gta.Strength,
    barbell: Boolean = false,
    band: Band? = null,
) {
    val transition = rememberInfiniteTransition(label = "figure")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (running) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(anim.ms, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "t",
    )
    val glow by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "glow",
    )

    Canvas(modifier) {
        val pts = anim.a.lerp(anim.b, t)
        val side = size.minDimension
        val ox = (size.width - side) / 2
        val oy = (size.height - side) / 2
        fun P(i: Int) = Offset(ox + pts[i].x / 100f * side, oy + pts[i].y / 100f * side)

        // floor with gradient
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, Gta.Divider, Gta.Divider, Color.Transparent), ox, ox + side),
            Offset(ox, oy + side * 0.905f),
            Offset(ox + side, oy + side * 0.905f),
            strokeWidth = side * 0.012f,
        )

        val bones = listOf(1 to 2, 2 to 3, 3 to 4, 2 to 5, 5 to 6, 1 to 7, 7 to 8, 1 to 9, 9 to 10)
        val thick = side * 0.055f
        // back limbs (right side) darker, for depth
        val back = setOf(2 to 5, 5 to 6, 1 to 9, 9 to 10)
        for (layer in 0..1) {
            for (o in bones) {
                val behind = o in back
                val c = if (behind) color.copy(alpha = 0.45f) else color
                if (layer == 0) {
                    drawLine(c.copy(alpha = 0.12f * glow), P(o.first), P(o.second), thick * 2f, StrokeCap.Round)
                } else {
                    drawLine(c, P(o.first), P(o.second), thick, StrokeCap.Round)
                    if (!behind) {
                        drawLine(Color.White.copy(alpha = 0.35f), P(o.first), P(o.second), thick * 0.25f, StrokeCap.Round)
                    }
                }
            }
        }
        val head = P(0)
        drawCircle(color.copy(alpha = 0.12f * glow), side * 0.08f, head)
        drawCircle(color, side * 0.058f, head)

        if (band != null) {
            // drawn over the body: seen from the side the elastic runs right along the limbs and would vanish behind them
            val shoulderBlades = P(1) + (P(2) - P(1)) * 0.22f - Offset(side * 0.03f, 0f)
            val runs = when (band) {
                Band.FEET -> listOf(P(8) to P(4), P(10) to P(6))
                Band.HANDS -> listOf(P(8) to P(10))
                Band.BACK -> listOf(P(8) to shoulderBlades)
                Band.KNEES -> listOf(P(3) to P(5))
            }
            runs.forEach { (from, to) ->
                drawLine(Gta.White.copy(alpha = 0.16f), from, to, side * 0.05f, StrokeCap.Round)
                drawLine(Gta.White.copy(alpha = 0.9f), from, to, side * 0.018f, StrokeCap.Round)
            }
        }
        if (dumbbell) {
            drawDumbbell(P(10), P(9), side, Gta.Gray)
            drawDumbbell(P(8), P(7), side, Gta.White)
        }
        if (barbell) {
            drawBarbell(P(8), side)
        }
    }
}

private fun DrawScope.drawDumbbell(hand: Offset, elbow: Offset, side: Float, color: Color) {
    // handle perpendicular to the forearm
    val angle = atan2(hand.y - elbow.y, hand.x - elbow.x) + (Math.PI / 2).toFloat()
    val d = Offset(cos(angle), sin(angle)) * (side * 0.06f)
    drawLine(Gta.Gray, hand - d, hand + d, side * 0.018f, StrokeCap.Round)
    drawCircle(color, side * 0.03f, hand - d)
    drawCircle(color, side * 0.03f, hand + d)
}

/** Barbell seen from the side: just the plate at the end, centered on the hand. */
private fun DrawScope.drawBarbell(hand: Offset, side: Float) {
    drawCircle(Gta.Gray.copy(alpha = 0.35f), side * 0.085f, hand)
    drawCircle(Gta.White, side * 0.085f, hand, style = androidx.compose.ui.graphics.drawscope.Stroke(side * 0.016f))
    drawCircle(Gta.White, side * 0.022f, hand)
}
