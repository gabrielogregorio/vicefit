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
