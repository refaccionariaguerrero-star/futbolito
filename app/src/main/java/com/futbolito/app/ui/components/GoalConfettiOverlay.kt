package com.futbolito.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiDot(
    val xFrac: Float,
    val startY: Float,
    val speed: Float,
    val w: Float,
    val h: Float,
    val colorIdx: Int,
    val phase: Float,
    val rotSpeed: Float
)

/**
 * Confeti de celebración usando los colores oficiales del equipo elegido por el usuario.
 */
@Composable
fun GoalConfettiOverlay(
    teamPrimary: Color,
    teamSecondary: Color,
    modifier: Modifier = Modifier
) {
    val colors = remember(teamPrimary, teamSecondary) {
        listOf(teamPrimary, teamSecondary, Color(0xFFFACC15), Color.White)
    }
    val pieces = remember {
        val rng = Random(99)
        List(44) {
            ConfettiDot(
                xFrac = rng.nextFloat(),
                startY = -rng.nextFloat() * 0.6f,
                speed = 0.7f + rng.nextFloat() * 0.7f,
                w = 10f + rng.nextFloat() * 9f,
                h = 6f + rng.nextFloat() * 6f,
                colorIdx = it % 4,
                phase = rng.nextFloat() * 6.28f,
                rotSpeed = 140f + rng.nextFloat() * 220f
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "goal_confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "goal_confetti_progress"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        pieces.forEach { p ->
            val yFrac = (p.startY + progress * p.speed * 1.6f) % 1.25f
            val x = size.width * p.xFrac + sin(progress * 6.28f + p.phase) * 22f
            val y = size.height * yFrac
            rotate(degrees = progress * p.rotSpeed, pivot = Offset(x, y)) {
                drawRect(
                    color = colors[p.colorIdx],
                    topLeft = Offset(x - p.w / 2f, y - p.h / 2f),
                    size = Size(p.w, p.h)
                )
            }
        }
    }
}

