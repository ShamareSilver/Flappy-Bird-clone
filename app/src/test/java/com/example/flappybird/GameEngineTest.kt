package com.example.flappybird

import com.example.flappybird.game.GameConfig
import com.example.flappybird.game.GameEngine
import com.example.flappybird.game.GameEventListener
import com.example.flappybird.game.GamePhase
import com.example.flappybird.game.Medal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    private class RecordingListener : GameEventListener {
        var flaps = 0
        var scores = mutableListOf<Int>()
        var hits = 0
        var dies = 0
        var bests = mutableListOf<Int>()

        override fun onFlap() { flaps++ }
        override fun onScore(newScore: Int) { scores.add(newScore) }
        override fun onHit() { hits++ }
        override fun onDie() { dies++ }
        override fun onNewBestScore(bestScore: Int) { bests.add(bestScore) }
    }

    @Test
    fun readyPhase_bobsWithoutFalling() {
        val engine = GameEngine(random = Random(1))
        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(0, engine.score)
        assertTrue(engine.pipes.isEmpty())

        repeat(60) {
            engine.update(0.016f)
        }
        assertEquals(GamePhase.READY, engine.phase)
        assertTrue(
            engine.bird.y in (GameConfig.BIRD_READY_Y - GameConfig.BIRD_BOB_AMPLITUDE - 1f)..
                (GameConfig.BIRD_READY_Y + GameConfig.BIRD_BOB_AMPLITUDE + 1f)
        )
    }

    @Test
    fun firstTap_startsPlayingAndAppliesFlapImpulse() {
        val listener = RecordingListener()
        val engine = GameEngine(random = Random(1), listener = listener)

        engine.onTap()

        assertEquals(GamePhase.PLAYING, engine.phase)
        assertEquals(GameConfig.FLAP_VELOCITY, engine.bird.velocityY, 0.001f)
        assertEquals(1, listener.flaps)
        assertTrue(engine.pipes.isNotEmpty())
    }

    @Test
    fun gravity_pullsBirdDownDuringPlay() {
        val engine = GameEngine(random = Random(1))
        engine.onTap()
        val initialY = engine.bird.y

        // Step long enough for bird to pass apex and fall below starting Y
        repeat(45) {
            engine.update(0.016f)
        }

        assertTrue(engine.bird.velocityY > 0f)
        assertTrue(engine.bird.y > initialY)
    }

    @Test
    fun passingPipe_incrementsScoreOnceAndUpdatesBest() {
        val listener = RecordingListener()
        val engine = GameEngine(initialBestScore = 0, random = Random(1), listener = listener)
        engine.setWorldSize(1080, 1920)
        engine.onTap()

        // Keep the bird safely hovering near the first pipe's gap center until it passes
        val firstPipe = engine.pipes.first()
        var steps = 0
        while (!firstPipe.scored && steps < 400) {
            engine.bird.y = firstPipe.gapCenterY
            engine.bird.velocityY = 0f
            engine.update(0.016f)
            steps++
        }

        assertTrue("Expected first pipe to be scored", firstPipe.scored)
        assertEquals(1, engine.score)
        assertEquals(1, engine.bestScore)
        assertTrue(engine.isNewBest)
        assertEquals(listOf(1), listener.scores)
        assertEquals(listOf(1), listener.bests)

        // Advance a few more frames and ensure the same pipe does not score twice
        repeat(10) {
            engine.bird.y = firstPipe.gapCenterY
            engine.bird.velocityY = 0f
            engine.update(0.016f)
        }
        assertEquals(1, engine.score)
    }

    @Test
    fun groundCollision_entersGameOverImmediately() {
        val listener = RecordingListener()
        val engine = GameEngine(random = Random(1), listener = listener)
        engine.onTap()

        // Let the bird free-fall onto the ground
        repeat(150) {
            if (engine.phase == GamePhase.GAME_OVER) return@repeat
            engine.update(0.016f)
        }

        assertEquals(GamePhase.GAME_OVER, engine.phase)
        assertEquals(1, listener.hits)
        assertEquals(engine.groundY - GameConfig.BIRD_HITBOX_RADIUS, engine.bird.y, 0.01f)
    }

    @Test
    fun pipeCollision_entersDyingThenGameOverOnGround() {
        val listener = RecordingListener()
        val engine = GameEngine(random = Random(1), listener = listener)
        engine.setWorldSize(1080, 1920)
        engine.onTap()

        val firstPipe = engine.pipes.first()
        // Move the pipe onto the bird's x position while placing bird inside the solid top pipe
        firstPipe.x = engine.bird.x - GameConfig.PIPE_WIDTH / 2f
        engine.bird.y = firstPipe.topPipeBottomY - 40f
        engine.bird.velocityY = 0f

        engine.update(0.016f)

        assertEquals(GamePhase.DYING, engine.phase)
        assertEquals(1, listener.hits)
        assertEquals(1, listener.dies)

        // Continue simulation until bird hits the ground
        repeat(150) {
            if (engine.phase == GamePhase.GAME_OVER) return@repeat
            engine.update(0.016f)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)
    }

    @Test
    fun restartCooldown_preventsImmediateResetThenResetsCleanly() {
        val engine = GameEngine(initialBestScore = 5, random = Random(1))
        engine.onTap()
        repeat(150) {
            if (engine.phase == GamePhase.GAME_OVER) return@repeat
            engine.update(0.016f)
        }
        assertEquals(GamePhase.GAME_OVER, engine.phase)

        // Immediate tap is ignored
        engine.onTap()
        assertEquals(GamePhase.GAME_OVER, engine.phase)

        // Wait past cooldown
        repeat(35) {
            engine.update(0.02f)
        }
        engine.onTap()

        assertEquals(GamePhase.READY, engine.phase)
        assertEquals(0, engine.score)
        assertEquals(5, engine.bestScore)
        assertFalse(engine.isNewBest)
        assertTrue(engine.pipes.isEmpty())
    }

    @Test
    fun medalFromScore_matchesExpectedTiers() {
        assertEquals(Medal.NONE, Medal.fromScore(0))
        assertEquals(Medal.NONE, Medal.fromScore(9))
        assertEquals(Medal.BRONZE, Medal.fromScore(10))
        assertEquals(Medal.SILVER, Medal.fromScore(20))
        assertEquals(Medal.GOLD, Medal.fromScore(30))
        assertEquals(Medal.PLATINUM, Medal.fromScore(40))
        assertEquals(Medal.PLATINUM, Medal.fromScore(99))
    }
}
