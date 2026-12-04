package com.futbolito.app.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modos de juego de Futbolito.
 */
enum class GameMode(val title: String, val subtitle: String) {
    TIME_ATTACK("60 seg", "Máximo de goles"),
    TOURNAMENT("Niveles", "1 – 4"),
    BACK_AND_FORTH("Ida / Vuelta", "2 metas"),
    VERSUS("Equipos", "Local / En Línea")
}

/**
 * Niveles / dificultades disponibles.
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

data class Peg(
    val x: Float,
    val y: Float,
    val r: Float = 4.8f,
    val isTopSide: Boolean = true
)

data class Wall(val x: Float, val y: Float, val w: Float, val h: Float)

/**
 * Pared curva de acrílico (lunas en esquinas, medias lunas en áreas de portería y arcos centrales).
 */
data class ArcWall(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val startDeg: Float,
    val sweepDeg: Float,
    val thickness: Float = 5.5f
)

data class TrapHole(val x: Float, val y: Float, val r: Float = 9f)
data class BonusStar(val x: Float, val y: Float, val r: Float = 10f, val active: Boolean = true)

data class BallState(
    val x: Float,
    val y: Float,
    val vx: Float = 0f,
    val vy: Float = 0f,
    val r: Float = 7.0f
)

/**
 * Definición de un tablero táctico (10 vs 10 jugadores + barras acrílicas rectas y curvas).
 */
data class PitchBoardDef(
    val id: Int,
    val level: PitchLevel,
    val variantIndex: Int, // 0, 1 o 2 dentro de su dificultad
    val name: String
)

data class PitchLayout(
    val level: PitchLevel,
    val variantIndex: Int,
    val boardName: String,
    val pegs: List<Peg>,
    val walls: List<Wall>,
    val arcs: List<ArcWall>,
    val traps: List<TrapHole>,
    val keeperY: Float = 66f,
    val keeperSpeed: Float = 2.0f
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

data class ArcDistance(val dist: Float, val closestX: Float, val closestY: Float)

/**
 * Motor matemático puro de física 2D para el balín metálico sobre el tablero acrílico.
 * Incluye colisión exacta contra postes (20 jugadores 10 vs 10), barras rectas (T, L, U)
 * y paredes curvas (ArcWall: lunas de esquinas, medias lunas de portería y arcos centrales).
 */
object FutbolitoEngine {

    const val PITCH_W = 300f
    const val PITCH_H = 450f
    const val PAD = 14f
    const val GOAL_LEFT = 112f
    const val GOAL_RIGHT = 188f
    private const val T = 5.5f

    /**
     * Catálogo de los 12 tableros seleccionables (3 formaciones tácticas por cada dificultad).
     */
    val allBoards: List<PitchBoardDef> = listOf(
        // Fácil
        PitchBoardDef(0, PitchLevel.EASY, 0, "4-4-2"),
        PitchBoardDef(1, PitchLevel.EASY, 1, "4-3-3"),
        PitchBoardDef(2, PitchLevel.EASY, 2, "3-5-2"),
        // Clásico
        PitchBoardDef(3, PitchLevel.CLASSIC, 0, "4-4-2 Retro"),
        PitchBoardDef(4, PitchLevel.CLASSIC, 1, "4-2-3-1"),
        PitchBoardDef(5, PitchLevel.CLASSIC, 2, "3-4-3"),
        // Difícil
        PitchBoardDef(6, PitchLevel.HARD, 0, "5-3-2"),
        PitchBoardDef(7, PitchLevel.HARD, 1, "4-1-4-1"),
        PitchBoardDef(8, PitchLevel.HARD, 2, "5-4-1"),
        // Experto
        PitchBoardDef(9, PitchLevel.EXPERT, 0, "5-3-2 Fortaleza"),
        PitchBoardDef(10, PitchLevel.EXPERT, 1, "4-5-1 Bloque"),
        PitchBoardDef(11, PitchLevel.EXPERT, 2, "5-4-1 Muralla")
    )

    fun boardsForLevel(level: PitchLevel): List<PitchBoardDef> =
        allBoards.filter { it.level == level }

    fun initialBall(targetGoal: TargetGoal = TargetGoal.TOP): BallState {
        return when (targetGoal) {
            TargetGoal.TOP -> BallState(x = PITCH_W / 2f, y = PITCH_H - 28f)
            TargetGoal.BOTTOM -> BallState(x = PITCH_W / 2f, y = 28f)
        }
    }

    private fun cornerMoons(): List<ArcWall> = listOf(
        ArcWall(40f, 40f, 22f, 185f, 80f, T),
        ArcWall(260f, 40f, 22f, 275f, 80f, T),
        ArcWall(40f, 410f, 22f, 95f, 80f, T),
        ArcWall(260f, 410f, 22f, 5f, 80f, T)
    )

    private fun goalAreaMoons(): List<ArcWall> = listOf(
        ArcWall(150f, 52f, 44f, 18f, 52f, T),
        ArcWall(150f, 52f, 44f, 110f, 52f, T),
        ArcWall(150f, 398f, 44f, 198f, 52f, T),
        ArcWall(150f, 398f, 44f, 290f, 52f, T)
    )

    private fun centerCircleArcs(): List<ArcWall> = listOf(
        ArcWall(150f, 225f, 24f, 20f, 50f, T),
        ArcWall(150f, 225f, 24f, 110f, 50f, T),
        ArcWall(150f, 225f, 24f, 200f, 50f, T),
        ArcWall(150f, 225f, 24f, 290f, 50f, T)
    )

    private fun shapeT(x: Float, y: Float, armLen: Float, stemLen: Float, pointingRight: Boolean): List<Wall> {
        return if (pointingRight) {
            listOf(
                Wall(x, y - stemLen / 2f, T, stemLen),
                Wall(x, y - T / 2f, armLen, T)
            )
        } else {
            listOf(
                Wall(x - T, y - stemLen / 2f, T, stemLen),
                Wall(x - armLen, y - T / 2f, armLen, T)
            )
        }
    }

    private fun shapeL(x: Float, y: Float, wLen: Float, hLen: Float, corner: String): List<Wall> = when (corner) {
        "tl" -> listOf(Wall(x, y, wLen, T), Wall(x, y, T, hLen))
        "tr" -> listOf(Wall(x - wLen, y, wLen, T), Wall(x - T, y, T, hLen))
        "bl" -> listOf(Wall(x, y - T, wLen, T), Wall(x, y - hLen, T, hLen))
        else -> listOf(Wall(x - wLen, y - T, wLen, T), Wall(x - T, y - hLen, T, hLen))
    }

    private fun shapeGoalU(top: Boolean): List<Wall> = if (top) {
        listOf(
            Wall(100f, 14f, T, 32f),
            Wall(194f, 14f, T, 32f),
            Wall(100f, 40f, 22f, T),
            Wall(178f, 40f, 22f, T)
        )
    } else {
        listOf(
            Wall(100f, 404f, T, 32f),
            Wall(194f, 404f, T, 32f),
            Wall(100f, 404f, 22f, T),
            Wall(178f, 404f, 22f, T)
        )
    }

    /**
     * Genera exactamente 10 jugadores arriba + 10 jugadores abajo (20 pines en total)
     * según las líneas tácticas (ej. [4, 4, 2] o [5, 3, 2]).
     */
    private fun buildFormationPegs(lines: List<Int>, r: Float = 4.8f): List<Peg> {
        val pegs = mutableListOf<Peg>()
        val rowYs = if (lines.size == 3) listOf(116f, 158f, 194f) else listOf(112f, 140f, 168f, 196f)

        fun addHalf(isTop: Boolean) {
            lines.forEachIndexed { rowIdx, count ->
                val y = if (isTop) rowYs[rowIdx] else PITCH_H - rowYs[rowIdx]
                val margin = when {
                    count >= 5 -> 60f
                    count == 4 -> 68f
                    count == 3 -> 82f
                    count == 2 -> 112f
                    else -> 150f
                }
                for (i in 0 until count) {
                    val x = if (count == 1) 150f else margin + (i * (PITCH_W - margin * 2f)) / (count - 1)
                    pegs.add(Peg(x = x, y = y, r = r, isTopSide = isTop))
                }
            }
        }
        addHalf(true)
        addHalf(false)
        return pegs
    }

    fun buildLayout(
        level: PitchLevel,
        targetGoal: TargetGoal = TargetGoal.TOP,
        variantIndex: Int = 0
    ): PitchLayout {
        val v = variantIndex.coerceIn(0, 2)
        val def = boardsForLevel(level).getOrElse(v) { boardsForLevel(level).first() }
        val keeperY = if (targetGoal == TargetGoal.TOP) 66f else PITCH_H - 66f

        val pegs: List<Peg>
        val walls: List<Wall>
        val arcs: List<ArcWall>
        val traps: List<TrapHole>
        val keeperSpeed: Float

        when (level) {
            PitchLevel.EASY -> {
                keeperSpeed = 0f
                traps = emptyList()
                arcs = cornerMoons() + goalAreaMoons()
                when (v) {
                    0 -> {
                        pegs = buildFormationPegs(listOf(4, 4, 2))
                        walls = shapeT(32f, 225f, 36f, 44f, true) + shapeT(268f, 225f, 36f, 44f, false)
                    }
                    1 -> {
                        pegs = buildFormationPegs(listOf(4, 3, 3))
                        walls = listOf(
                            Wall(34f, 120f, T, 62f), Wall(260f, 120f, T, 62f),
                            Wall(34f, 268f, T, 62f), Wall(260f, 268f, T, 62f),
                            Wall(118f, 222f, 64f, T)
                        )
                    }
                    else -> {
                        pegs = buildFormationPegs(listOf(3, 5, 2))
                        walls = shapeL(28f, 126f, 26f, 36f, "tl") + shapeL(272f, 126f, 26f, 36f, "tr") +
                            shapeL(28f, 324f, 26f, 36f, "bl") + shapeL(272f, 324f, 26f, 36f, "br") +
                            listOf(Wall(122f, 222f, 56f, T))
                    }
                }
            }

            PitchLevel.CLASSIC -> {
                keeperSpeed = 0f
                traps = emptyList()
                arcs = cornerMoons() + goalAreaMoons() + centerCircleArcs()
                when (v) {
                    0 -> {
                        pegs = buildFormationPegs(listOf(4, 4, 2))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            listOf(
                                Wall(30f, 74f, T, 48f), Wall(50f, 80f, T, 42f),
                                Wall(264f, 74f, T, 48f), Wall(244f, 80f, T, 42f),
                                Wall(30f, 328f, T, 48f), Wall(50f, 328f, T, 42f),
                                Wall(264f, 328f, T, 48f), Wall(244f, 328f, T, 42f),
                                Wall(14f, 222f, 68f, T), Wall(218f, 222f, 68f, T)
                            ) +
                            shapeT(32f, 178f, 34f, 42f, true) + shapeT(268f, 178f, 34f, 42f, false) +
                            shapeT(32f, 272f, 34f, 42f, true) + shapeT(268f, 272f, 34f, 42f, false)
                    }
                    1 -> {
                        pegs = buildFormationPegs(listOf(4, 2, 3, 1))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            shapeL(28f, 86f, 30f, 38f, "tl") + shapeL(272f, 86f, 30f, 38f, "tr") +
                            shapeL(28f, 364f, 30f, 38f, "bl") + shapeL(272f, 364f, 30f, 38f, "br") +
                            shapeT(34f, 225f, 42f, 54f, true) + shapeT(266f, 225f, 42f, 54f, false) +
                            listOf(
                                Wall(30f, 142f, T, 36f), Wall(264f, 142f, T, 36f),
                                Wall(30f, 272f, T, 36f), Wall(264f, 272f, T, 36f)
                            )
                    }
                    else -> {
                        pegs = buildFormationPegs(listOf(3, 4, 3))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            listOf(
                                Wall(30f, 74f, T, 120f), Wall(52f, 92f, T, 86f),
                                Wall(264f, 74f, T, 120f), Wall(242f, 92f, T, 86f),
                                Wall(30f, 256f, T, 120f), Wall(52f, 272f, T, 86f),
                                Wall(264f, 256f, T, 120f), Wall(242f, 272f, T, 86f),
                                Wall(14f, 222f, 66f, T), Wall(220f, 222f, 66f, T)
                            )
                    }
                }
            }

            PitchLevel.HARD -> {
                traps = emptyList()
                arcs = cornerMoons() + goalAreaMoons() + centerCircleArcs()
                when (v) {
                    0 -> {
                        keeperSpeed = 2.0f
                        pegs = buildFormationPegs(listOf(5, 3, 2))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            shapeT(30f, 176f, 36f, 46f, true) + shapeT(270f, 176f, 36f, 46f, false) +
                            shapeT(30f, 274f, 36f, 46f, true) + shapeT(270f, 274f, 36f, 46f, false) +
                            listOf(
                                Wall(14f, 134f, 72f, T), Wall(214f, 134f, 72f, T),
                                Wall(14f, 310f, 72f, T), Wall(214f, 310f, 72f, T),
                                Wall(14f, 222f, 78f, T), Wall(208f, 222f, 78f, T),
                                Wall(30f, 74f, T, 42f), Wall(264f, 74f, T, 42f),
                                Wall(30f, 334f, T, 42f), Wall(264f, 334f, T, 42f)
                            )
                    }
                    1 -> {
                        keeperSpeed = 2.1f
                        pegs = buildFormationPegs(listOf(4, 1, 4, 1))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            listOf(
                                Wall(14f, 322f, 144f, T), Wall(214f, 322f, 72f, T),
                                Wall(14f, 266f, 72f, T), Wall(142f, 266f, 144f, T),
                                Wall(14f, 179f, 144f, T), Wall(214f, 179f, 72f, T),
                                Wall(14f, 123f, 72f, T), Wall(142f, 123f, 144f, T)
                            )
                    }
                    else -> {
                        keeperSpeed = 2.2f
                        pegs = buildFormationPegs(listOf(5, 4, 1))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            shapeL(28f, 76f, 46f, 54f, "tl") + shapeL(272f, 76f, 46f, 54f, "tr") +
                            shapeL(28f, 374f, 46f, 54f, "bl") + shapeL(272f, 374f, 46f, 54f, "br") +
                            listOf(
                                Wall(28f, 152f, T, 146f), Wall(266f, 152f, T, 146f),
                                Wall(86f, 174f, 128f, T), Wall(86f, 270f, 128f, T),
                                Wall(14f, 222f, 74f, T), Wall(212f, 222f, 74f, T)
                            )
                    }
                }
            }

            PitchLevel.EXPERT -> {
                arcs = cornerMoons() + goalAreaMoons() + centerCircleArcs()
                when (v) {
                    0 -> {
                        keeperSpeed = 2.7f
                        pegs = buildFormationPegs(listOf(5, 3, 2))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            shapeT(30f, 176f, 40f, 48f, true) + shapeT(270f, 176f, 40f, 48f, false) +
                            shapeT(30f, 274f, 40f, 48f, true) + shapeT(270f, 274f, 40f, 48f, false) +
                            listOf(
                                Wall(14f, 134f, 86f, T), Wall(200f, 134f, 86f, T),
                                Wall(14f, 310f, 86f, T), Wall(200f, 310f, 86f, T),
                                Wall(14f, 222f, 82f, T), Wall(204f, 222f, 82f, T)
                            )
                        traps = listOf(
                            TrapHole(34f, 356f), TrapHole(266f, 356f),
                            TrapHole(34f, 94f), TrapHole(266f, 94f)
                        )
                    }
                    1 -> {
                        keeperSpeed = 2.8f
                        pegs = buildFormationPegs(listOf(4, 5, 1))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            shapeL(28f, 78f, 42f, 54f, "tl") + shapeL(272f, 78f, 42f, 54f, "tr") +
                            shapeL(28f, 372f, 42f, 54f, "bl") + shapeL(272f, 372f, 42f, 54f, "br") +
                            listOf(
                                Wall(28f, 154f, T, 142f), Wall(266f, 154f, T, 142f),
                                Wall(92f, 174f, 116f, T), Wall(92f, 270f, 116f, T)
                            )
                        traps = listOf(
                            TrapHole(64f, 225f), TrapHole(236f, 225f),
                            TrapHole(102f, 225f), TrapHole(198f, 225f)
                        )
                    }
                    else -> {
                        keeperSpeed = 2.9f
                        pegs = buildFormationPegs(listOf(5, 4, 1))
                        walls = shapeGoalU(true) + shapeGoalU(false) +
                            listOf(
                                Wall(14f, 314f, 98f, T), Wall(188f, 314f, 98f, T),
                                Wall(74f, 270f, 152f, T),
                                Wall(14f, 222f, 72f, T), Wall(214f, 222f, 72f, T),
                                Wall(74f, 174f, 152f, T),
                                Wall(14f, 132f, 98f, T), Wall(188f, 132f, 98f, T)
                            )
                        traps = listOf(
                            TrapHole(34f, 364f), TrapHole(266f, 364f),
                            TrapHole(150f, 225f),
                            TrapHole(34f, 86f), TrapHole(266f, 86f)
                        )
                    }
                }
            }
        }

        return PitchLayout(
            level = level,
            variantIndex = v,
            boardName = def.name,
            pegs = pegs,
            walls = walls,
            arcs = arcs,
            traps = traps,
            keeperY = keeperY,
            keeperSpeed = keeperSpeed
        )
    }

    fun spawnBonusStar(random: Random = Random.Default): BonusStar {
        val spots = listOf(
            Pair(150f, 136f), Pair(150f, 314f),
            Pair(92f, 225f), Pair(208f, 225f)
        )
        val (sx, sy) = spots[random.nextInt(spots.size)]
        return BonusStar(x = sx, y = sy, active = true)
    }

    /**
     * Distancia exacta de un punto (px, py) al segmento de arco circular [arc].
     */
    fun distancePointToArc(px: Float, py: Float, arc: ArcWall): ArcDistance {
        val dx = px - arc.cx
        val dy = py - arc.cy
        var ang = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        if (ang < 0f) ang += 360f
        val start = ((arc.startDeg % 360f) + 360f) % 360f
        var rel = ang - start
        if (rel < 0f) rel += 360f

        val closestX: Float
        val closestY: Float
        if (rel <= arc.sweepDeg) {
            val d = hypot(dx, dy).coerceAtLeast(0.0001f)
            closestX = arc.cx + (dx / d) * arc.radius
            closestY = arc.cy + (dy / d) * arc.radius
        } else {
            val sRad = start * PI / 180.0
            val eRad = (start + arc.sweepDeg) * PI / 180.0
            val sx = arc.cx + (cos(sRad) * arc.radius).toFloat()
            val sy = arc.cy + (sin(sRad) * arc.radius).toFloat()
            val ex = arc.cx + (cos(eRad) * arc.radius).toFloat()
            val ey = arc.cy + (sin(eRad) * arc.radius).toFloat()
            if (hypot(px - sx, py - sy) < hypot(px - ex, py - ey)) {
                closestX = sx
                closestY = sy
            } else {
                closestX = ex
                closestY = ey
            }
        }
        return ArcDistance(hypot(px - closestX, py - closestY), closestX, closestY)
    }

    /**
     * Avanza un paso de simulación física (~60 FPS).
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
        val accel = 0.38f * dtScale
        val damping = 0.976f

        var vx = (ball.vx + tiltX.coerceIn(-1f, 1f) * accel) * damping
        var vy = (ball.vy + tiltY.coerceIn(-1f, 1f) * accel) * damping
        val maxSpeed = 9.5f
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
            val strength = (deltaSpeed / 7.0f).coerceIn(0f, 1f)
            if (strength > maxImpact && strength > 0.12f) {
                maxImpact = strength
                impactX = ix
                impactY = iy
            }
        }

        // Límites exteriores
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

        // Portero móvil (Difícil y Experto)
        val keeperX = PITCH_W / 2f + sin(timeSeconds * layout.keeperSpeed) * 30f
        val allPegs = if (layout.level.hasMovingKeeper) {
            layout.pegs + Peg(keeperX, layout.keeperY, 7.2f, isTopSide = true)
        } else {
            layout.pegs
        }

        // Colisiones con los 20 jugadores + portero móvil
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
                    vx -= 1.66f * dot * nx
                    vy -= 1.66f * dot * ny
                }
            }
        }

        // Colisiones con paredes rectas (T, L, U y carriles)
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

        // Colisiones con arcos curvos (lunas en esquinas, medias lunas de área y arcos centrales)
        for (arc in layout.arcs) {
            val hit = distancePointToArc(x, y, arc)
            val minDist = r + arc.thickness / 2f
            if (hit.dist < minDist && hit.dist > 0.0001f) {
                val nx = (x - hit.closestX) / hit.dist
                val ny = (y - hit.closestY) / hit.dist
                x = hit.closestX + nx * minDist
                y = hit.closestY + ny * minDist
                val dot = vx * nx + vy * ny
                if (dot < 0f) {
                    recordImpact(-dot, hit.closestX, hit.closestY)
                    vx -= 1.62f * dot * nx
                    vy -= 1.62f * dot * ny
                }
            }
        }

        val scoredGoal = when (targetGoal) {
            TargetGoal.TOP -> inGoalX && y <= PAD + 5f
            TargetGoal.BOTTOM -> inGoalX && y >= PITCH_H - PAD - 5f
        }

        val hitTrap = layout.traps.any { trap ->
            hypot(x - trap.x, y - trap.y) < trap.r + r * 0.45f
        }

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
