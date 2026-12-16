package com.example.flappybird.game

/**
 * High-level lifecycle phases of a single Flappy Bird round.
 */
enum class GamePhase {
    /** Bird bobs gently in place waiting for the player's first tap. */
    READY,

    /** Active gameplay: gravity, pipes, scoring, and collision detection are active. */
    PLAYING,

    /** Bird struck a pipe mid-air and is tumbling toward the ground. */
    DYING,

    /** Bird reached the ground; the scoreboard and restart prompt are displayed. */
    GAME_OVER
}

/**
 * Medal tiers awarded on the Game Over scoreboard based on final score.
 */
enum class Medal {
    NONE,
    BRONZE,
    SILVER,
    GOLD,
    PLATINUM;

    companion object {
        fun fromScore(score: Int): Medal = when {
            score >= GameConfig.MEDAL_PLATINUM_SCORE -> PLATINUM
            score >= GameConfig.MEDAL_GOLD_SCORE -> GOLD
            score >= GameConfig.MEDAL_SILVER_SCORE -> SILVER
            score >= GameConfig.MEDAL_BRONZE_SCORE -> BRONZE
            else -> NONE
        }
    }
}

/**
 * Mutable state of the player-controlled bird in logical world coordinates.
 */
data class BirdState(
    var x: Float = GameConfig.DEFAULT_WORLD_WIDTH * GameConfig.BIRD_X_RATIO,
    var y: Float = GameConfig.BIRD_READY_Y,
    var velocityY: Float = 0f,
    var rotationDeg: Float = 0f,
    var wingPhase: Float = 0f
)

/**
 * Represents a matched top-and-bottom obstacle pair moving right-to-left.
 *
 * @property x Left edge of the pipe column in logical world units.
 * @property gapCenterY Vertical center of the passable opening.
 * @property gapHeight Vertical height of the passable opening.
 * @property scored True once the bird has passed the pipe center and earned a point.
 */
data class PipePair(
    var x: Float,
    val gapCenterY: Float,
    val gapHeight: Float = GameConfig.PIPE_GAP,
    var scored: Boolean = false
) {
    val topPipeBottomY: Float
        get() = gapCenterY - gapHeight / 2f

    val bottomPipeTopY: Float
        get() = gapCenterY + gapHeight / 2f
}

/**
 * Decorative drifting cloud in the parallax sky layer.
 */
data class Cloud(
    var x: Float,
    val y: Float,
    val scale: Float
)

/**
 * Callbacks emitted by [GameEngine] when discrete gameplay events occur.
 */
interface GameEventListener {
    fun onFlap() {}
    fun onScore(newScore: Int) {}
    fun onHit() {}
    fun onDie() {}
    fun onNewBestScore(bestScore: Int) {}
}
