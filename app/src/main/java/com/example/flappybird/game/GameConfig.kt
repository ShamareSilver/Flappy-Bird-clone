package com.example.flappybird.game

/**
 * Centralized tuning constants and color palette for the Flappy Bird clone.
 *
 * All spatial dimensions are expressed in logical world units where [WORLD_HEIGHT]
 * is fixed at 1000 units and the logical world width scales proportionally with
 * the screen's aspect ratio. This keeps physics, gap sizes, and speeds identical
 * across phones, foldables, and tablets.
 */
object GameConfig {
    // Logical coordinate system
    const val WORLD_HEIGHT = 1000f
    const val DEFAULT_WORLD_WIDTH = 562.5f // 9:16 fallback before view layout
    const val GROUND_HEIGHT = 160f
    const val PLAYFIELD_HEIGHT = WORLD_HEIGHT - GROUND_HEIGHT // 840f

    // Bird dimensions and placement
    const val BIRD_X_RATIO = 0.28f
    const val BIRD_READY_Y = 420f
    const val BIRD_VISUAL_RADIUS = 23f
    const val BIRD_HITBOX_RADIUS = 18.5f
    const val BIRD_BOB_AMPLITUDE = 10f
    const val BIRD_BOB_SPEED = 5.2f

    // Vertical physics (units per second / second^2)
    const val GRAVITY = 2350f
    const val FLAP_VELOCITY = -690f
    const val MAX_FALL_SPEED = 980f
    const val MAX_FRAME_DT = 0.05f

    // Bird pitch rotation (degrees)
    const val FLAP_ROTATION_DEG = -25f
    const val MAX_DIVE_ROTATION_DEG = 90f
    const val ROTATION_DOWN_SPEED = 240f

    // Pipe geometry & spawning
    const val PIPE_WIDTH = 104f
    const val PIPE_CAP_OVERHANG = 8f
    const val PIPE_CAP_HEIGHT = 34f
    const val PIPE_GAP = 215f
    const val PIPE_SPEED = 240f
    const val PIPE_SPACING = 310f
    const val PIPE_MIN_MARGIN = 115f
    const val FIRST_PIPE_OFFSET = 260f

    // Parallax speeds
    const val CLOUD_SPEED = 32f
    const val SKYLINE_SPEED = 68f

    // Feedback & state timers (seconds)
    const val HIT_FLASH_DURATION = 0.18f
    const val RESTART_COOLDOWN = 0.45f

    // Medal thresholds
    const val MEDAL_BRONZE_SCORE = 10
    const val MEDAL_SILVER_SCORE = 20
    const val MEDAL_GOLD_SCORE = 30
    const val MEDAL_PLATINUM_SCORE = 40
}

/**
 * Retro arcade color palette used by [com.example.flappybird.ui.GameRenderer].
 */
object GameColors {
    const val SKY_TOP = 0xFF4EC0CA.toInt()
    const val SKY_BOTTOM = 0xFF8BE2EA.toInt()
    const val CLOUD_FILL = 0xFFF2FBFC.toInt()
    const val CLOUD_SHADOW = 0xFFD6EEF2.toInt()

    const val CITY_FILL = 0xFFA2DCE2.toInt()
    const val CITY_WINDOW = 0xFFC5ECEF.toInt()
    const val BUSH_DARK = 0xFF5FB85A.toInt()
    const val BUSH_LIGHT = 0xFF83D96C.toInt()

    const val PIPE_BASE = 0xFF73BF2E.toInt()
    const val PIPE_HIGHLIGHT = 0xFF9CE659.toInt()
    const val PIPE_SHADOW = 0xFF558C22.toInt()
    const val PIPE_OUTLINE = 0xFF2D3E1E.toInt()

    const val GROUND_TURF_LIGHT = 0xFF73BF2E.toInt()
    const val GROUND_TURF_DARK = 0xFF559E1D.toInt()
    const val GROUND_BORDER = 0xFF455327.toInt()
    const val GROUND_DIRT = 0xFFDED895.toInt()
    const val GROUND_DIRT_SHADE = 0xFFD0C874.toInt()

    const val BIRD_BODY = 0xFFF7D51D.toInt()
    const val BIRD_BODY_SHADE = 0xFFE59400.toInt()
    const val BIRD_WING = 0xFFFFF4B8.toInt()
    const val BIRD_BEAK_TOP = 0xFFFF6F22.toInt()
    const val BIRD_BEAK_BOTTOM = 0xFFE64616.toInt()
    const val BIRD_OUTLINE = 0xFF2C2318.toInt()

    const val TEXT_WHITE = 0xFFFFFFFF.toInt()
    const val TEXT_SHADOW = 0xFF2B2B2B.toInt()
    const val PANEL_BG = 0xFFDED895.toInt()
    const val PANEL_BORDER = 0xFF543847.toInt()
    const val PANEL_INNER_SHADOW = 0xFFC4BC74.toInt()
    const val ACCENT_ORANGE = 0xFFE86101.toInt()
    const val NEW_BADGE_RED = 0xFFE53935.toInt()

    const val MEDAL_BRONZE = 0xFFCD7F32.toInt()
    const val MEDAL_SILVER = 0xFFC0C8D0.toInt()
    const val MEDAL_GOLD = 0xFFFFD700.toInt()
    const val MEDAL_PLATINUM = 0xFFE5F4FF.toInt()
}
