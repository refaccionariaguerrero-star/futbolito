package com.futbolito.app

import com.futbolito.app.game.BallState
import com.futbolito.app.game.BonusStar
import com.futbolito.app.game.FutbolitoEngine
import com.futbolito.app.game.PitchLevel
import com.futbolito.app.game.TargetGoal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/**
 * Pruebas unitarias obligatorias (Regla 11):
 * Verifican los 12 tableros (10 vs 10 jugadores = 20 pines), 0 superposiciones con barras/arcos/trampas,
 * física del balín, rebote en arcos curvos y detección de goles.
 */
class FutbolitoEngineTest {

    @Test
    fun allTwelveBoardsHaveExactlyTenVsTenPlayersAndZeroOverlaps() {
        assertEquals(12, FutbolitoEngine.allBoards.size)

        for (def in FutbolitoEngine.allBoards) {
            val layout = FutbolitoEngine.buildLayout(def.level, TargetGoal.TOP, def.variantIndex)
            val topCount = layout.pegs.count { it.isTopSide }
            val bottomCount = layout.pegs.count { !it.isTopSide }

            assertEquals("Tablero ${def.name} debe tener 10 jugadores arriba", 10, topCount)
            assertEquals("Tablero ${def.name} debe tener 10 jugadores abajo", 10, bottomCount)

            for (p in layout.pegs) {
                for (w in layout.walls) {
                    val cx = p.x.coerceIn(w.x, w.x + w.w)
                    val cy = p.y.coerceIn(w.y, w.y + w.h)
                    val d = hypot(p.x - cx, p.y - cy)
                    assertTrue(
                        "Jugador (${p.x},${p.y}) en ${def.name} choca con pared $w (dist=$d)",
                        d >= p.r + 2.5f
                    )
                }
                for (a in layout.arcs) {
                    val d = FutbolitoEngine.distancePointToArc(p.x, p.y, a).dist
                    assertTrue(
                        "Jugador (${p.x},${p.y}) en ${def.name} choca con arco $a (dist=$d)",
                        d >= p.r + a.thickness / 2f + 2.0f
                    )
                }
                for (tr in layout.traps) {
                    val d = hypot(p.x - tr.x, p.y - tr.y)
                    assertTrue(
                        "Jugador (${p.x},${p.y}) en ${def.name} choca con trampa $tr (dist=$d)",
                        d >= p.r + tr.r + 1.5f
                    )
                }
            }
        }
    }

    @Test
    fun ballBouncesOffCurvedArcWall() {
        val layout = FutbolitoEngine.buildLayout(PitchLevel.CLASSIC, TargetGoal.TOP, 0)
        // Arco central (150, 225) radio 24 (20°..70°) -> balín moviéndose desde el centro hacia el arco
        val ball = BallState(x = 160f, y = 235f, vx = 4f, vy = 4f)
        val res = FutbolitoEngine.stepPhysics(
            ball = ball,
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("El balín debe rebotar contra el arco curvo central", res.impactStrength > 0.12f)
    }

    @Test
    fun topAndBottomGoalsAreDetectedCorrectly() {
        val layoutTop = FutbolitoEngine.buildLayout(PitchLevel.EASY, TargetGoal.TOP, 0)
        val enteringTop = BallState(x = 150f, y = 16f, vx = 0f, vy = -4f)
        val resTop = FutbolitoEngine.stepPhysics(
            ball = enteringTop,
            tiltX = 0f,
            tiltY = -1f,
            layout = layoutTop,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("Debe detectar gol en portería superior", resTop.scoredGoal)

        val layoutBottom = FutbolitoEngine.buildLayout(PitchLevel.EASY, TargetGoal.BOTTOM, 0)
        val enteringBottom = BallState(x = 150f, y = FutbolitoEngine.PITCH_H - 16f, vx = 0f, vy = 4f)
        val resBottom = FutbolitoEngine.stepPhysics(
            ball = enteringBottom,
            tiltX = 0f,
            tiltY = 1f,
            layout = layoutBottom,
            targetGoal = TargetGoal.BOTTOM,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("Debe detectar gol en portería inferior", resBottom.scoredGoal)
    }

    @Test
    fun expertTrapsAndBonusStarTriggerProperly() {
        val layout = FutbolitoEngine.buildLayout(PitchLevel.EXPERT, TargetGoal.TOP, 0)
        val trap = layout.traps.first()
        val trapRes = FutbolitoEngine.stepPhysics(
            ball = BallState(x = trap.x, y = trap.y),
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("Debe detectar caída en trampa", trapRes.hitTrap)

        val star = BonusStar(x = 150f, y = 136f, active = true)
        val starRes = FutbolitoEngine.stepPhysics(
            ball = BallState(x = 150f, y = 136f),
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = star
        )
        assertTrue("Debe detectar estrella de bono", starRes.collectedStar)
        assertFalse("No debe marcar gol en mediocampo", starRes.scoredGoal)
    }
}
