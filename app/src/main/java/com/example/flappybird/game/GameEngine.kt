package com.example.flappybird.game

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin Flappy Bird simulation engine.
 *
 * Holds all game state, physics integration, pipe spawning/recycling, scoring,
 * and circle-vs-AABB collision detection without any Android View dependencies.
 */
class GameEngine(
    initialBestScore: Int = 0,
    private val random: Random = Random.Default,
    private val listener: GameEventListener? = null
) {
    var worldWidth: Float = GameConfig.DEFAULT_WORLD_WIDTH
        private set
    val worldHeight: Float = GameConfig.WORLD_HEIGHT
    val groundY: Float = GameConfig.PLAYFIELD_HEIGHT

    var phase: GamePhase = GamePhase.READY
        private set

    var score: Int = 0
        private set

    var bestScore: Int = initialBestScore.coerceAtLeast(0)
        private set

    var isNewBest: Boolean = false
        private set

    val bird = BirdState()

    private val _pipes = mutableListOf<PipePair>()
    val pipes: List<PipePair> get() = _pipes

    private val _clouds = mutableListOf<Cloud>()
    val clouds: List<Cloud> get() = _clouds

    var groundOffset: Float = 0f
        private set

    var skylineOffset: Float = 0f
        private set

    var hitFlashAlpha: Float = 0f
        private set

    private var readyTime: Float = 0f
    private var gameOverElapsed: Float = 0f

    init {
        initClouds()
        reset()
    }

    /**
     * Updates the logical world width to match the host surface's aspect ratio.
     */
    fun setWorldSize(pixelWidth: Int, pixelHeight: Int) {
        if (pixelWidth <= 0 || pixelHeight <= 0) return
        val newWidth = (worldHeight * pixelWidth.toFloat() / pixelHeight.toFloat())
            .coerceAtLeast(360f)
        worldWidth = newWidth
        bird.x = worldWidth * GameConfig.BIRD_X_RATIO
        if (_clouds.isEmpty()) {
            initClouds()
        }
    }

    /**
     * Resets the round back to [GamePhase.READY] while preserving [bestScore].
     */
    fun reset() {
        phase = GamePhase.READY
        score = 0
        isNewBest = false
        readyTime = 0f
        gameOverElapsed = 0f
        hitFlashAlpha = 0f

        bird.x = worldWidth * GameConfig.BIRD_X_RATIO
        bird.y = GameConfig.BIRD_READY_Y
        bird.velocityY = 0f
        bird.rotationDeg = 0f
        bird.wingPhase = 0f

        _pipes.clear()
    }

    /**
     * Handles a screen tap / spacebar press according to the current [phase].
     */
    fun onTap() {
        when (phase) {
            GamePhase.READY -> {
                phase = GamePhase.PLAYING
                spawnInitialPipes()
                applyFlap()
            }
            GamePhase.PLAYING -> {
                applyFlap()
            }
            GamePhase.DYING -> Unit // Ignore taps while tumbling
            GamePhase.GAME_OVER -> {
                if (gameOverElapsed >= GameConfig.RESTART_COOLDOWN) {
                    reset()
                }
            }
        }
    }

    /**
     * Advances the simulation by [rawDtSeconds] seconds.
     */
    fun update(rawDtSeconds: Float) {
        if (rawDtSeconds <= 0f) return
        val dt = rawDtSeconds.coerceAtMost(GameConfig.MAX_FRAME_DT)

        if (hitFlashAlpha > 0f) {
            hitFlashAlpha = max(0f, hitFlashAlpha - dt / GameConfig.HIT_FLASH_DURATION)
        }

        when (phase) {
            GamePhase.READY -> updateReady(dt)
            GamePhase.PLAYING -> updatePlaying(dt)
            GamePhase.DYING -> updateDying(dt)
            GamePhase.GAME_OVER -> {
                gameOverElapsed += dt
            }
        }
    }

    private fun updateReady(dt: Float) {
        readyTime += dt
        bird.y = GameConfig.BIRD_READY_Y +
            sin(readyTime * GameConfig.BIRD_BOB_SPEED) * GameConfig.BIRD_BOB_AMPLITUDE
        bird.wingPhase = (bird.wingPhase + dt * 10f) % (2f * PI.toFloat())
        bird.rotationDeg = 0f

        scrollEnvironment(dt)
    }

    private fun updatePlaying(dt: Float) {
        scrollEnvironment(dt)
        updateBirdPhysics(dt)

        // Advance wing flap cycle faster when climbing
        val wingSpeed = if (bird.velocityY < 0f) 18f else 9f
        bird.wingPhase = (bird.wingPhase + dt * wingSpeed) % (2f * PI.toFloat())

        // Move pipes left, award points, and recycle off-screen pipes
        val pipeIterator = _pipes.iterator()
        while (pipeIterator.hasNext()) {
            val pipe = pipeIterator.next()
            pipe.x -= GameConfig.PIPE_SPEED * dt

            val pipeCenterX = pipe.x + GameConfig.PIPE_WIDTH / 2f
            if (!pipe.scored && bird.x >= pipeCenterX) {
                pipe.scored = true
                score += 1
                listener?.onScore(score)
                if (score > bestScore) {
                    bestScore = score
                    isNewBest = true
                    listener?.onNewBestScore(bestScore)
                }
            }

            if (pipe.x + GameConfig.PIPE_WIDTH + GameConfig.PIPE_CAP_OVERHANG < 0f) {
                pipeIterator.remove()
            }
        }

        ensurePipesAhead()

        // Check ground & pipe collisions
        if (bird.y + GameConfig.BIRD_HITBOX_RADIUS >= groundY) {
            bird.y = groundY - GameConfig.BIRD_HITBOX_RADIUS
            triggerHitFlash()
            listener?.onHit()
            enterGameOver()
            return
        }

        if (checkPipeCollisions()) {
            triggerHitFlash()
            listener?.onHit()
            listener?.onDie()
            phase = GamePhase.DYING
            // Give a small downward nudge if the bird was still ascending
            if (bird.velocityY < 0f) {
                bird.velocityY = 80f
            }
        }
    }

    private fun updateDying(dt: Float) {
        updateBirdPhysics(dt)
        if (bird.y + GameConfig.BIRD_HITBOX_RADIUS >= groundY) {
            bird.y = groundY - GameConfig.BIRD_HITBOX_RADIUS
            bird.velocityY = 0f
            bird.rotationDeg = GameConfig.MAX_DIVE_ROTATION_DEG
            enterGameOver()
        }
    }

    private fun updateBirdPhysics(dt: Float) {
        bird.velocityY = min(
            GameConfig.MAX_FALL_SPEED,
            bird.velocityY + GameConfig.GRAVITY * dt
        )
        bird.y += bird.velocityY * dt

        // Prevent flying above the top of the screen
        if (bird.y - GameConfig.BIRD_HITBOX_RADIUS < 0f) {
            bird.y = GameConfig.BIRD_HITBOX_RADIUS
            if (bird.velocityY < 0f) {
                bird.velocityY = 0f
            }
        }

        // Tilt upward on flap, rotate nose-down when falling
        if (bird.velocityY < 120f && phase == GamePhase.PLAYING) {
            bird.rotationDeg = GameConfig.FLAP_ROTATION_DEG
        } else {
            bird.rotationDeg = min(
                GameConfig.MAX_DIVE_ROTATION_DEG,
                bird.rotationDeg + GameConfig.ROTATION_DOWN_SPEED * dt
            )
        }
    }

    private fun applyFlap() {
        bird.velocityY = GameConfig.FLAP_VELOCITY
        bird.rotationDeg = GameConfig.FLAP_ROTATION_DEG
        listener?.onFlap()
    }

    private fun scrollEnvironment(dt: Float) {
        groundOffset = (groundOffset + GameConfig.PIPE_SPEED * dt) % 48f
        skylineOffset = (skylineOffset + GameConfig.SKYLINE_SPEED * dt) % 240f

        for (cloud in _clouds) {
            cloud.x -= GameConfig.CLOUD_SPEED * cloud.scale * dt
            if (cloud.x < -140f) {
                cloud.x = worldWidth + 120f
            }
        }
    }

    private fun initClouds() {
        _clouds.clear()
        val count = 4
        val spacing = (worldWidth + 240f) / count
        for (i in 0 until count) {
            _clouds.add(
                Cloud(
                    x = i * spacing,
                    y = 110f + (i % 3) * 75f,
                    scale = 0.8f + (i % 2) * 0.35f
                )
            )
        }
    }

    private fun spawnInitialPipes() {
        _pipes.clear()
        var nextX = worldWidth + GameConfig.FIRST_PIPE_OFFSET
        while (nextX < worldWidth + GameConfig.FIRST_PIPE_OFFSET + GameConfig.PIPE_SPACING * 3) {
            _pipes.add(createPipePair(nextX))
            nextX += GameConfig.PIPE_SPACING
        }
    }

    private fun ensurePipesAhead() {
        val rightmostX = _pipes.maxOfOrNull { it.x } ?: worldWidth
        var nextX = rightmostX + GameConfig.PIPE_SPACING
        while (nextX < worldWidth + GameConfig.PIPE_SPACING * 2) {
            _pipes.add(createPipePair(nextX))
            nextX += GameConfig.PIPE_SPACING
        }
    }

    private fun createPipePair(x: Float): PipePair {
        val halfGap = GameConfig.PIPE_GAP / 2f
        val minCenter = GameConfig.PIPE_MIN_MARGIN + halfGap
        val maxCenter = groundY - GameConfig.PIPE_MIN_MARGIN - halfGap
        val gapCenterY = minCenter + random.nextFloat() * (maxCenter - minCenter)
        return PipePair(x = x, gapCenterY = gapCenterY)
    }

    private fun checkPipeCollisions(): Boolean {
        val cx = bird.x
        val cy = bird.y
        val r = GameConfig.BIRD_HITBOX_RADIUS

        for (pipe in _pipes) {
            // Quick horizontal broad-phase check
            val pipeLeft = pipe.x - GameConfig.PIPE_CAP_OVERHANG
            val pipeRight = pipe.x + GameConfig.PIPE_WIDTH + GameConfig.PIPE_CAP_OVERHANG
            if (cx + r < pipeLeft || cx - r > pipeRight) continue

            // Top pipe body
            if (circleIntersectsRect(
                    cx, cy, r,
                    pipe.x, -200f,
                    pipe.x + GameConfig.PIPE_WIDTH, pipe.topPipeBottomY
                )
            ) {
                return true
            }

            // Top pipe cap
            if (circleIntersectsRect(
                    cx, cy, r,
                    pipeLeft, pipe.topPipeBottomY - GameConfig.PIPE_CAP_HEIGHT,
                    pipeRight, pipe.topPipeBottomY
                )
            ) {
                return true
            }

            // Bottom pipe body
            if (circleIntersectsRect(
                    cx, cy, r,
                    pipe.x, pipe.bottomPipeTopY,
                    pipe.x + GameConfig.PIPE_WIDTH, groundY
                )
            ) {
                return true
            }

            // Bottom pipe cap
            if (circleIntersectsRect(
                    cx, cy, r,
                    pipeLeft, pipe.bottomPipeTopY,
                    pipeRight, pipe.bottomPipeTopY + GameConfig.PIPE_CAP_HEIGHT
                )
            ) {
                return true
            }
        }
        return false
    }

    private fun triggerHitFlash() {
        hitFlashAlpha = 1f
    }

    private fun enterGameOver() {
        phase = GamePhase.GAME_OVER
        gameOverElapsed = 0f
    }

    companion object {
        /**
         * Returns true if a circle centered at ([cx], [cy]) with radius [radius]
         * overlaps the axis-aligned rectangle [[left], [top], [right], [bottom]].
         */
        fun circleIntersectsRect(
            cx: Float,
            cy: Float,
            radius: Float,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float
        ): Boolean {
            val closestX = cx.coerceIn(left, right)
            val closestY = cy.coerceIn(top, bottom)
            val dx = cx - closestX
            val dy = cy - closestY
            return dx * dx + dy * dy < radius * radius
        }
    }
}
