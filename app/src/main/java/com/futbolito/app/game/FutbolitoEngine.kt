package com.futbolito.app.game

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modos de juego de Futbolito.
 */
enum class GameMode(val title: String, val subtitle: String) {
    TIME_ATTACK("Contrarreloj", "Máximo de goles en 60s"),
    TOURNAMENT("Niveles", "4 canchas progresivas"),
    BACK_AND_FORTH("Ida y Vuelta", "Alterna ambas porterías"),
    VERSUS("1 vs 1 Sala", "Duelo en vivo por código")
}

/**
 * Niveles / canchas disponibles.
 */
enum class PitchLevel(val number: Int, val label: String, val hasMovingKeeper: Boolean) {
    EASY(1, "Fácil", false),
    CLASSIC(2, "Clásico", false),
    HARD(3, "Difícil", true),
    EXPERT(4, "Experto", true);

    companion object {
        fun fromNumber(n: Int): PitchLevel = entries.firstOrNull { it.number == n } ?: CLASSIC
    }
}

enum class TargetGoal { TOP, BOTTOM }

data class Peg(val x: Float, val y: Float, val r: Float = 7f)
data class Wall(val x: Float, val y: Float, val w: Float, val h: Float)
data class TrapHole(val x: Float, val y: Float, val r: Float = 11f)
data class BonusStar(val x: Float, val y: Float, val r: Float = 11f, val active: Boolean = true)

data class BallState(
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val r: Float = 9.5f
)

data class PitchLayout(
    val level: PitchLevel,
    val pegs: List<Peg>,
    val walls: List<Wall>,
    val traps: List<TrapHole>,
    val keeperY: Float = 72f,
    val keeperSpeed: Float = 1.9f
)

data class PhysicsStepResult(
    val ball: BallState,
    val keeperX: Float,
    val scoredGoal: Boolean,
    val hitTrap: Boolean,
    val collectedStar: Boolean,
    val impactStrength: Float,
    val impactX: Float,
    val impactY: Float
)

/**
 * Motor matemático puro de física 2D para el balín metálico sobre el tablero de acrílico.
 * Coordenadas lógicas fijas: 300 × 450 (escaladas automáticamente a cualquier pantalla).
 */
object FutbolitoEngine {

    const val PITCH_W = 300f
    const val PITCH_H = 450f
    const val PAD = 14f
    const val GOAL_LEFT = 110f
    const val GOAL_RIGHT = 190f

    fun initialBall(targetGoal: TargetGoal = TargetGoal.TOP): BallState {
        return when (targetGoal) {
            TargetGoal.TOP -> BallState(x = PITCH_W / 2f, y = PITCH_H - 60f)
            TargetGoal.BOTTOM -> BallState(x = PITCH_W / 2f, y = 60f)
        }
    }

    fun buildLayout(level: PitchLevel, targetGoal: TargetGoal = TargetGoal.TOP): PitchLayout {
        val basePegs = when (level) {
            PitchLevel.EASY -> listOf(
                Peg(90f, 150f), Peg(210f, 150f),
                Peg(150f, 225f),
                Peg(90f, 300f), Peg(210f, 300f)
            )
            PitchLevel.CLASSIC -> listOf(
                Peg(65f, 120f), Peg(118f, 138f), Peg(182f, 138f), Peg(235f, 120f),
                Peg(90f, 185f), Peg(150f, 170f), Peg(210f, 185f),
                Peg(55f, 235f), Peg(245f, 235f),
                Peg(95f, 282f), Peg(150f, 296f), Peg(205f, 282f),
                Peg(68f, 342f), Peg(126f, 352f), Peg(174f, 352f), Peg(232f, 342f),
                Peg(128f, 78f, 6.5f), Peg(172f, 78f, 6.5f)
            )
            PitchLevel.HARD -> listOf(
                Peg(62f, 118f), Peg(115f, 135f), Peg(185f, 135f), Peg(238f, 118f),
                Peg(84f, 180f), Peg(150f, 168f), Peg(216f, 180f),
                Peg(54f, 225f), Peg(115f, 225f), Peg(185f, 225f), Peg(246f, 225f),
                Peg(84f, 275f), Peg(150f, 292f), Peg(216f, 275f),
                Peg(66f, 340f), Peg(128f, 350f), Peg(172f, 350f), Peg(234f, 340f)
            )
            PitchLevel.EXPERT -> listOf(
                Peg(60f, 116f), Peg(114f, 136f), Peg(186f, 136f), Peg(240f, 116f),
                Peg(82f, 178f), Peg(150f, 166f), Peg(218f, 178f),
                Peg(52f, 225f), Peg(118f, 225f), Peg(182f, 225f), Peg(248f, 225f),
                Peg(82f, 276f), Peg(150f, 292f), Peg(218f, 276f),
                Peg(64f, 342f), Peg(126f, 354f), Peg(174f, 354f), Peg(236f, 342f)
            )
        }

        val baseWalls = when (level) {
            PitchLevel.EASY -> listOf(
                Wall(PAD, 215f, 44f, 9f),
                Wall(PITCH_W - PAD - 44f, 215f, 44f, 9f)
            )
            PitchLevel.CLASSIC -> listOf(
                Wall(PAD, 165f, 46f, 9f),
                Wall(PITCH_W - PAD - 46f, 165f, 46f, 9f),
                Wall(PAD, 310f, 50f, 9f),
                Wall(PITCH_W - PAD - 50f, 310f, 50f, 9f),
                Wall(118f, 102f, 64f, 8f)
            )
            PitchLevel.HARD -> listOf(
                Wall(PAD, 152f, 52f, 9f),
                Wall(PITCH_W - PAD - 52f, 152f, 52f, 9f),
                Wall(114f, 102f, 72f, 8f),
                Wall(PAD, 295f, 54f, 9f),
                Wall(PITCH_W - PAD - 54f, 295f, 54f, 9f),
                Wall(116f, 332f, 68f, 8f)
            )
            PitchLevel.EXPERT -> listOf(
                Wall(PAD, 148f, 56f, 9f),
                Wall(PITCH_W - PAD - 56f, 148f, 56f, 9f),
                Wall(112f, 100f, 76f, 8f),
                Wall(PAD, 292f, 56f, 9f),
                Wall(PITCH_W - PAD - 56f, 292f, 56f, 9f),
                Wall(112f, 336f, 76f, 8f)
            )
        }

        val traps = if (level == PitchLevel.EXPERT) {
            listOf(
                TrapHole(46f, 122f),
                TrapHole(254f, 122f),
                TrapHole(46f, 324f),
                TrapHole(254f, 324f)
            )
        } else {
            emptyList()
        }

        val keeperY = if (targetGoal == TargetGoal.TOP) 64f else PITCH_H - 64f
        val keeperSpeed = if (level == PitchLevel.EXPERT) 2.5f else 1.8f

        return PitchLayout(
            level = level,
            pegs = basePegs,
            walls = baseWalls,
            traps = traps,
            keeperY = keeperY,
            keeperSpeed = keeperSpeed
        )
    }

    fun spawnBonusStar(random: Random = Random.Default): BonusStar {
        val spots = listOf(
            Pair(74f, 200f), Pair(226f, 200f),
            Pair(74f, 252f), Pair(226f, 252f),
            Pair(150f, 134f), Pair(150f, 320f)
        )
        val (sx, sy) = spots[random.nextInt(spots.size)]
        return BonusStar(x = sx, y = sy, active = true)
    }

    /**
     * Avanza un paso de simulación física (pensado para ~60 FPS, dtScale ~ 1.0f).
     */
    fun stepPhysics(
        ball: BallState,
        tiltX: Float,
        tiltY: Float,
        layout: PitchLayout,
        targetGoal: TargetGoal,
        timeSeconds: Float,
        bonusStar: BonusStar?,
        dtScale: Float = 1f
    ): PhysicsStepResult {
        val accel = 0.40f * dtScale
        val damping = 0.978f

        var vx = (ball.vx + tiltX.coerceIn(-1f, 1f) * accel) * damping
        var vy = (ball.vy + tiltY.coerceIn(-1f, 1f) * accel) * damping
        val maxSpeed = 10.5f
        val speed = hypot(vx, vy)
        if (speed > maxSpeed) {
            val scale = maxSpeed / speed
            vx *= scale
            vy *= scale
        }

        var x = ball.x + vx * dtScale
        var y = ball.y + vy * dtScale
        val r = ball.r

        var maxImpact = 0f
        var impactX = x
        var impactY = y

        fun recordImpact(deltaSpeed: Float, ix: Float, iy: Float) {
            val strength = (deltaSpeed / 7.5f).coerceIn(0f, 1f)
            if (strength > maxImpact && strength > 0.12f) {
                maxImpact = strength
                impactX = ix
                impactY = iy
            }
        }

        // Límites exteriores (abriendo boca de portería superior e inferior)
        val minX = PAD + r
        val maxX = PITCH_W - PAD - r
        val inGoalX = x > GOAL_LEFT + 3f && x < GOAL_RIGHT - 3f
        val minY = if (inGoalX && targetGoal == TargetGoal.TOP) 3f + r else PAD + r
        val maxY = if (inGoalX && targetGoal == TargetGoal.BOTTOM) PITCH_H - 3f - r else PITCH_H - PAD - r

        if (x < minX) {
            recordImpact(abs(vx), minX, y)
            x = minX
            vx = -vx * 0.65f
        } else if (x > maxX) {
            recordImpact(abs(vx), maxX, y)
            x = maxX
            vx = -vx * 0.65f
        }

        if (y < minY) {
            recordImpact(abs(vy), x, minY)
            y = minY
            vy = -vy * 0.65f
        } else if (y > maxY) {
            recordImpact(abs(vy), x, maxY)
            y = maxY
            vy = -vy * 0.65f
        }

        // Posición del portero móvil (en niveles Difícil y Experto)
        val keeperX = PITCH_W / 2f + sin(timeSeconds * layout.keeperSpeed) * 34f
        val allPegs = if (layout.level.hasMovingKeeper) {
            layout.pegs + Peg(keeperX, layout.keeperY, 8.5f)
        } else {
            layout.pegs
        }

        // Colisiones con postes de acrílico y portero móvil
        for (peg in allPegs) {
            val dx = x - peg.x
            val dy = y - peg.y
            val dist = hypot(dx, dy)
            val minDist = r + peg.r
            if (dist < minDist && dist > 0.0001f) {
                val nx = dx / dist
                val ny = dy / dist
                x = peg.x + nx * minDist
                y = peg.y + ny * minDist
                val dot = vx * nx + vy * ny
                if (dot < 0f) {
                    recordImpact(-dot, peg.x + nx * peg.r, peg.y + ny * peg.r)
                    vx -= 1.68f * dot * nx
                    vy -= 1.68f * dot * ny
                }
            }
        }

        // Colisiones con paredes internas de acrílico
        for (w in layout.walls) {
            val cx = x.coerceIn(w.x, w.x + w.w)
            val cy = y.coerceIn(w.y, w.y + w.h)
            val dx = x - cx
            val dy = y - cy
            val dist = hypot(dx, dy)
            if (dist < r && dist > 0.0001f) {
                val nx = dx / dist
                val ny = dy / dist
                x = cx + nx * r
                y = cy + ny * r
                val dot = vx * nx + vy * ny
                if (dot < 0f) {
                    recordImpact(-dot, cx, cy)
                    vx -= 1.62f * dot * nx
                    vy -= 1.62f * dot * ny
                }
            }
        }

        // Detección de gol en la portería objetivo
        val scoredGoal = when (targetGoal) {
            TargetGoal.TOP -> inGoalX && y <= PAD + 5f
            TargetGoal.BOTTOM -> inGoalX && y >= PITCH_H - PAD - 5f
        }

        // Detección de zonas de falta (nivel Experto)
        val hitTrap = layout.traps.any { trap ->
            hypot(x - trap.x, y - trap.y) < trap.r + r * 0.45f
        }

        // Detección de estrella dorada de bono
        val collectedStar = bonusStar != null && bonusStar.active &&
            hypot(x - bonusStar.x, y - bonusStar.y) < bonusStar.r + r

        return PhysicsStepResult(
            ball = BallState(x = x, y = y, vx = vx, vy = vy, r = r),
            keeperX = keeperX,
            scoredGoal = scoredGoal,
            hitTrap = hitTrap,
            collectedStar = collectedStar,
            impactStrength = maxImpact,
            impactX = impactX,
            impactY = impactY
        )
    }
}

