@file:OptIn(ExperimentalTextApi::class)

package app.vicefit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Palette taken from screenshots of the phone's Fitness app and the GTA VI status menu (references/ in the project, kept out of git).
 */
object Gta {
    // phone app
    val Black = Color(0xFF000000)
    val Card = Color(0xFF111113)
    val InnerCard = Color(0xFF24232A)
    val Border = Color(0xFFD6DCE0)
    val White = Color(0xFFF1F1F3)
    val Gray = Color(0xFFA3A3AD)
    val DarkGray = Color(0xFF2A2A31)
    val Divider = Color(0xFF3A3A44)
    val Strength = Color(0xFFF2A8C7)
    val Cardio = Color(0xFF63E2C3)
    val Core = Color(0xFFB693FF)
    val Healthy = Color(0xFF6CCB6F)
    val Dot = Color(0xFFE5303C)

    // status / pause menu
    val MenuTop = Color(0xFF26202E)
    val MenuMid = Color(0xFF5B3557)
    val MenuBottom = Color(0xFF8B4C7C)
    val MenuPink = Color(0xFFF07BB2)
    val BarbellColor = Color(0xFFFFC46B)
    val Running = Color(0xFF6FC3FF)
    val Focus = Color(0xFFF5E05A)
    val Light = Color(0xFFC5E86B)
    val Mixed = Color(0xFFFF9A76)
    val Flexibility = Color(0xFFE89BE0)
    val Fail = Color(0xFFE5484D)
    val Grip = Color(0xFFFF8A5B)
    val Elastic = Color(0xFFFF6F91)
    val MenuLine = Color(0x55FFFFFF)

    val Manrope = FontFamily(
        Font(R.font.manrope, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.manrope, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.manrope, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
        Font(R.font.manrope, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
    )
    val Barlow = FontFamily(
        Font(R.font.barlow_cond_medium, FontWeight.Medium),
        Font(R.font.barlow_cond_semibold, FontWeight.SemiBold),
    )

    fun color(c: Category) = when (c) {
        Category.STRENGTH -> Strength
        Category.CARDIO -> Cardio
        Category.CORE -> Core
        Category.BARBELL -> BarbellColor
        Category.RUNNING -> Running
        Category.FOCUS -> Focus
        Category.LIGHT -> Light
        Category.MIXED -> Mixed
        Category.FLEXIBILITY -> Flexibility
        Category.GRIP -> Grip
        Category.BAND -> Elastic
    }
}

enum class Icon { HEART, BOLT, EYE, HOURGLASS, CLOCK, STAR, CHECK, PERSON, DUMBBELL, MESSAGE, CROSSHAIR, GEAR }

// ---------------------------------------------------------------- text

@Composable
fun UiText(
    text: String,
    size: TextUnit = 13.sp,
    color: Color = Gta.White,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.SemiBold,
    align: TextAlign = TextAlign.Start,
    lines: Int = 2,
) {
    BasicText(
        text,
        modifier,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        style = TextStyle(color = color, fontSize = size, fontFamily = Gta.Manrope, fontWeight = weight, textAlign = align, lineHeight = size * 1.25f),
    )
}

/** Pause menu text: condensed, upper case. */
@Composable
fun MenuText(
    text: String,
    size: TextUnit = 15.sp,
    color: Color = Gta.White,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
    weight: FontWeight = FontWeight.SemiBold,
) {
    BasicText(
        text.uppercase(),
        modifier,
        maxLines = 1,
        style = TextStyle(color = color, fontSize = size, fontFamily = Gta.Barlow, fontWeight = weight, textAlign = align, letterSpacing = 0.6.sp),
    )
}

// ---------------------------------------------------------------- Fitness app blocks

/** Graphite card of the Fitness app; [selected] draws the light border of the focused item. */
@Composable
fun GtaCard(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    var m = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Gta.Card)
    if (selected) {
        m = m.border(1.5.dp, Gta.Border, shape)
    }
    if (onClick != null) {
        m = m.clickable(onClick = onClick)
    }
    Column(m.padding(horizontal = 12.dp, vertical = 10.dp), content = content)
}

/** Tinted sub-card (the "Workout window" / "Workout complete"). */
@Composable
fun InnerCard(color: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(lerpColor(Gta.Card, color, 0.16f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        content = content,
    )
}

/** Level ring with an icon in the middle and the small white tick at the tip, like the game's. */
@Composable
fun Ring(fraction: Float, color: Color, icon: Icon, modifier: Modifier = Modifier, diameter: Dp = 44.dp) {
    Canvas(modifier.size(diameter)) {
        val stroke = size.minDimension * 0.1f
        val r = size.minDimension / 2 - stroke / 2
        drawCircle(Color(0xFF1C1C21), r, style = Stroke(stroke))
        drawCircle(Color(0xFF09090B), r - stroke / 2)
        val f = fraction.coerceIn(0f, 1f)
        val ang = 360f * f
        if (f > 0f) {
            drawArc(
                color.copy(alpha = 0.75f),
                -90f,
                ang,
                false,
                Offset(stroke / 2, stroke / 2),
                Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Butt),
            )
            val a = Math.toRadians((-90f + ang).toDouble())
            val c = Offset(size.width / 2, size.height / 2)
            val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
            drawLine(Color.White, c + dir * (r - stroke * 0.6f), c + dir * (r + stroke * 0.6f), stroke * 0.55f, StrokeCap.Round)
        }
        drawIcon(icon, color, Offset(size.width / 2, size.height / 2), size.minDimension * 0.34f)
    }
}

@Composable
fun GtaIcon(icon: Icon, color: Color, modifier: Modifier = Modifier, diameter: Dp = 14.dp) {
    Canvas(modifier.size(diameter)) {
        drawIcon(icon, color, Offset(size.width / 2, size.height / 2), size.minDimension)
    }
}

/** Rounded full bar (the "Workout window" one). */
@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(RoundedCornerShape(50))
            .background(Gta.DarkGray),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(5.dp)
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}

/** Phone button: dark pill with a light border. */
@Composable
fun GtaButton(
    text: String,
    modifier: Modifier = Modifier,
    highlight: Color? = null,
    height: Dp = 38.dp,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    val background = highlight ?: Gta.DarkGray
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(background)
            .border(1.dp, if (highlight != null) Color.Transparent else Gta.Divider, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        UiText(text, 14.sp, if (highlight != null) Color(0xFF101012) else Gta.White, weight = FontWeight.Bold, align = TextAlign.Center, lines = 1)
    }
}

@Composable
fun BlackBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Gta.Black), content = content)
}

/** Purple/pink background of the pause menu (the JASON & LUCIA screen). */
@Composable
fun MenuBackground(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0f to Gta.MenuTop, 0.5f to Gta.MenuMid, 1f to Gta.MenuBottom)),
        content = content,
    )
}

/** Phone home wallpaper: big bluish-gray, teal and lilac curves. */
fun DrawScope.drawWallpaper() {
    val w = size.width
    val h = size.height
    drawRect(Brush.linearGradient(listOf(Color(0xFF6E7A86), Color(0xFF8C8AA6), Color(0xFFB9C0C6)), Offset(0f, 0f), Offset(w, h)))
    val curve1 = Path().apply {
        moveTo(0f, h * 0.35f)
        cubicTo(w * 0.35f, h * 0.2f, w * 0.75f, h * 0.55f, w * 0.55f, h)
        lineTo(0f, h)
        close()
    }
    drawPath(curve1, Brush.verticalGradient(listOf(Color(0xFF4F6B78), Color(0xFF2F7F86)), h * 0.3f, h))
    val curve2 = Path().apply {
        moveTo(w, h * 0.45f)
        cubicTo(w * 0.7f, h * 0.55f, w * 0.6f, h * 0.8f, w * 0.75f, h)
        lineTo(w, h)
        close()
    }
    drawPath(curve2, Color(0xFF5E5878).copy(alpha = 0.85f))
    drawPath(curve1, Color.White.copy(alpha = 0.35f), style = Stroke(w * 0.008f))
    drawRect(Color.Black.copy(alpha = 0.22f))
}

// ---------------------------------------------------------------- drawn icons

fun lerpColor(a: Color, b: Color, t: Float) = Color(
    a.red + (b.red - a.red) * t,
    a.green + (b.green - a.green) * t,
    a.blue + (b.blue - a.blue) * t,
    1f,
)

fun DrawScope.drawIcon(icon: Icon, color: Color, c: Offset, s: Float) {
    val h = s / 2
    when (icon) {
        Icon.HEART -> {
            val p = Path().apply {
                moveTo(c.x, c.y + h * 0.75f)
                cubicTo(c.x - h * 1.3f, c.y - h * 0.1f, c.x - h * 0.75f, c.y - h * 1.05f, c.x, c.y - h * 0.4f)
                cubicTo(c.x + h * 0.75f, c.y - h * 1.05f, c.x + h * 1.3f, c.y - h * 0.1f, c.x, c.y + h * 0.75f)
                close()
            }
            drawPath(p, color)
        }

        Icon.BOLT -> {
            val p = Path().apply {
                moveTo(c.x + h * 0.25f, c.y - h)
                lineTo(c.x - h * 0.65f, c.y + h * 0.15f)
                lineTo(c.x - h * 0.02f, c.y + h * 0.15f)
                lineTo(c.x - h * 0.3f, c.y + h)
                lineTo(c.x + h * 0.65f, c.y - h * 0.2f)
                lineTo(c.x + h * 0.02f, c.y - h * 0.2f)
                close()
            }
            drawPath(p, color)
        }

        Icon.EYE -> {
            val p = Path().apply {
                moveTo(c.x - h, c.y)
                quadraticTo(c.x, c.y - h * 1.1f, c.x + h, c.y)
                quadraticTo(c.x, c.y + h * 1.1f, c.x - h, c.y)
                close()
            }
            drawPath(p, color)
            drawCircle(Color(0xFF09090B), h * 0.38f, c)
            drawCircle(color, h * 0.16f, c)
        }

        Icon.HOURGLASS -> {
            val st = Stroke(s * 0.12f)
            drawLine(color, Offset(c.x - h * 0.6f, c.y - h), Offset(c.x + h * 0.6f, c.y - h), s * 0.12f)
            drawLine(color, Offset(c.x - h * 0.6f, c.y + h), Offset(c.x + h * 0.6f, c.y + h), s * 0.12f)
            val p = Path().apply {
                moveTo(c.x - h * 0.45f, c.y - h)
                lineTo(c.x + h * 0.45f, c.y - h)
                lineTo(c.x - h * 0.45f, c.y + h)
                lineTo(c.x + h * 0.45f, c.y + h)
                close()
            }
            drawPath(p, color, style = st)
        }

        Icon.CLOCK -> {
            drawCircle(color, h * 0.9f, c, style = Stroke(s * 0.11f))
            drawLine(color, c, Offset(c.x, c.y - h * 0.5f), s * 0.11f, StrokeCap.Round)
            drawLine(color, c, Offset(c.x + h * 0.4f, c.y + h * 0.15f), s * 0.11f, StrokeCap.Round)
        }

        Icon.STAR -> {
            val p = Path()
            for (i in 0 until 10) {
                val rr = if (i % 2 == 0) h else h * 0.45f
                val a = Math.toRadians((-90 + i * 36).toDouble())
                val x = c.x + (cos(a) * rr).toFloat()
                val y = c.y + (sin(a) * rr).toFloat()
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
            }
            p.close()
            drawPath(p, color, style = Fill)
        }

        Icon.CHECK -> {
            val p = Path().apply {
                moveTo(c.x - h * 0.7f, c.y)
                lineTo(c.x - h * 0.15f, c.y + h * 0.55f)
                lineTo(c.x + h * 0.75f, c.y - h * 0.55f)
            }
            drawPath(p, color, style = Stroke(s * 0.16f, cap = StrokeCap.Round))
        }

        Icon.PERSON -> {
            drawCircle(color, h * 0.38f, Offset(c.x, c.y - h * 0.4f))
            drawArc(color, 180f, 180f, true, Offset(c.x - h * 0.75f, c.y + h * 0.1f), Size(h * 1.5f, h * 1.6f))
        }

        Icon.DUMBBELL -> {
            drawLine(color, Offset(c.x - h * 0.6f, c.y), Offset(c.x + h * 0.6f, c.y), s * 0.12f)
            for (sx in listOf(-1f, 1f)) {
                drawRect(color, Offset(c.x + sx * h * 0.7f - h * 0.14f, c.y - h * 0.5f), Size(h * 0.28f, h))
                drawRect(color, Offset(c.x + sx * h * 0.95f - h * 0.09f, c.y - h * 0.3f), Size(h * 0.18f, h * 0.6f))
            }
        }

        Icon.CROSSHAIR -> {
            drawCircle(color, h * 0.72f, c, style = Stroke(s * 0.11f))
            drawLine(color, Offset(c.x - h, c.y), Offset(c.x - h * 0.35f, c.y), s * 0.11f, StrokeCap.Round)
            drawLine(color, Offset(c.x + h * 0.35f, c.y), Offset(c.x + h, c.y), s * 0.11f, StrokeCap.Round)
            drawLine(color, Offset(c.x, c.y - h), Offset(c.x, c.y - h * 0.35f), s * 0.11f, StrokeCap.Round)
            drawLine(color, Offset(c.x, c.y + h * 0.35f), Offset(c.x, c.y + h), s * 0.11f, StrokeCap.Round)
            drawCircle(color, h * 0.13f, c)
        }

        Icon.GEAR -> {
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45).toDouble())
                val d = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(color, c + d * (h * 0.55f), c + d * (h * 0.95f), s * 0.18f, StrokeCap.Butt)
            }
            drawCircle(color, h * 0.62f, c)
            drawCircle(Color(0xFF3C4250), h * 0.26f, c)
        }

        Icon.MESSAGE -> {
            drawCircle(color, h * 0.8f, c, style = Stroke(s * 0.12f))
            for (i in -1..1) {
                drawCircle(color, h * 0.11f, Offset(c.x + i * h * 0.35f, c.y))
            }
        }
    }
}
