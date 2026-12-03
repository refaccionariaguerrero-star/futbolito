package com.futbolito.app

import com.futbolito.app.game.BallState
import com.futbolito.app.game.BonusStar
import com.futbolito.app.game.FutbolitoEngine
import com.futbolito.app.game.PitchLevel
import com.futbolito.app.game.TargetGoal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias obligatorias (Regla 11):
 * Verifican física del balín, rebotes contra postes/paredes, trampas, estrellas y detección de goles.
 */
class FutbolitoEngineTest {

    @Test
    fun ballAcceleratesInTiltDirection() {
        val layout = FutbolitoEngine.buildLayout(PitchLevel.EASY)
        val start = BallState(x = 150f, y = 260f)
        val res = FutbolitoEngine.stepPhysics(
            ball = start,
            tiltX = 0.8f,
            tiltY = -0.6f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("El balín debe moverse a la derecha con inclinación +X", res.ball.x > start.x)
        assertTrue("El balín debe moverse hacia arriba con inclinación -Y", res.ball.y < start.y)
    }

    @Test
    fun ballBouncesOffAcrylicPegWithImpact() {
        val layout = FutbolitoEngine.buildLayout(PitchLevel.EASY)
        // Poste central en (150, 225), radio 7. Balín justo debajo subiendo fuerte hacia él.
        val ball = BallState(x = 150f, y = 239f, vx = 0f, vy = -5.5f)
        val res = FutbolitoEngine.stepPhysics(
            ball = ball,
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("El balín debe rebotar hacia abajo (+vy)", res.ball.vy > 0f)
        assertTrue("El choque debe reportar intensidad de impacto > 0", res.impactStrength > 0.2f)
    }

    @Test
    fun topAndBottomGoalsAreDetectedCorrectly() {
        val layout = FutbolitoEngine.buildLayout(PitchLevel.EASY, TargetGoal.TOP)
        val enteringTop = BallState(x = 150f, y = 18f, vx = 0f, vy = -4f)
        val resTop = FutbolitoEngine.stepPhysics(
            ball = enteringTop,
            tiltX = 0f,
            tiltY = -1f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("Debe detectar gol en portería superior", resTop.scoredGoal)

        val layoutBottom = FutbolitoEngine.buildLayout(PitchLevel.EASY, TargetGoal.BOTTOM)
        val enteringBottom = BallState(x = 150f, y = FutbolitoEngine.PITCH_H - 18f, vx = 0f, vy = 4f)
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
        val layout = FutbolitoEngine.buildLayout(PitchLevel.EXPERT)
        val trap = layout.traps.first()
        val nearTrap = BallState(x = trap.x, y = trap.y)
        val trapRes = FutbolitoEngine.stepPhysics(
            ball = nearTrap,
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = null
        )
        assertTrue("Debe detectar caída en zona de falta", trapRes.hitTrap)

        val star = BonusStar(x = 150f, y = 320f, active = true)
        val nearStar = BallState(x = 150f, y = 320f)
        val starRes = FutbolitoEngine.stepPhysics(
            ball = nearStar,
            tiltX = 0f,
            tiltY = 0f,
            layout = layout,
            targetGoal = TargetGoal.TOP,
            timeSeconds = 0f,
            bonusStar = star
        )
        assertTrue("Debe detectar recolección de estrella de bono", starRes.collectedStar)
        assertFalse("No debe marcar gol lejos de la portería", starRes.scoredGoal)
    }
}

