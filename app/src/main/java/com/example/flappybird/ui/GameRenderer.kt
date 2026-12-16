package com.example.flappybird.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.flappybird.game.BirdState
import com.example.flappybird.game.Cloud
import com.example.flappybird.game.GameColors
import com.example.flappybird.game.GameConfig
import com.example.flappybird.game.GameEngine
import com.example.flappybird.game.GamePhase
import com.example.flappybird.game.Medal
import com.example.flappybird.game.PipePair
import kotlin.math.sin

/**
 * Stateless vector-style [Canvas] renderer for [GameEngine].
 *
 * Maps the engine's logical world height ([GameConfig.WORLD_HEIGHT] = 1000 units)
 * uniformly onto the target canvas height so artwork stays crisp at any DPI.
 */
class GameRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val textFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
    }

    private val textStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        textAlign = Paint.Align.CENTER
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
    }

    private val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cachedSkyHeight = -1f

    private val tempRect = RectF()
    private val tempPath = Path()

    /**
     * Hitbox of the mute toggle icon in logical world coordinates.
     * Updated every frame by [render].
     */
    val muteButtonBounds = RectF()

    private var pulseTime = 0f

    fun render(
        canvas: Canvas,
        engine: GameEngine,
        isMuted: Boolean,
        dtSeconds: Float
    ) {
        pulseTime += dtSeconds.coerceIn(0f, 0.05f)

        val canvasWidth = canvas.width.toFloat()
        val canvasHeight = canvas.height.toFloat()
        if (canvasWidth <= 0f || canvasHeight <= 0f) return

        val scale = canvasHeight / engine.worldHeight

        canvas.save()
        canvas.scale(scale, scale)

        drawSky(canvas, engine.worldWidth, engine.groundY)
        drawClouds(canvas, engine.clouds)
        drawSkylineAndBushes(canvas, engine.worldWidth, engine.groundY, engine.skylineOffset)

        for (pipe in engine.pipes) {
            drawPipePair(canvas, pipe, engine.groundY)
        }

        drawGround(canvas, engine.worldWidth, engine.groundY, engine.groundOffset)
        drawBird(canvas, engine.bird)

        drawMuteButton(canvas, engine.worldWidth, isMuted)
        drawHud(canvas, engine)

        if (engine.hitFlashAlpha > 0f) {
            fillPaint.color = Color.argb(
                (engine.hitFlashAlpha * 215).toInt().coerceIn(0, 255),
                255,
                255,
                255
            )
            canvas.drawRect(0f, 0f, engine.worldWidth, engine.worldHeight, fillPaint)
        }

        canvas.restore()
    }

    private fun drawSky(canvas: Canvas, worldWidth: Float, groundY: Float) {
        if (cachedSkyHeight != groundY) {
            cachedSkyHeight = groundY
            skyPaint.shader = LinearGradient(
                0f, 0f, 0f, groundY,
                GameColors.SKY_TOP,
                GameColors.SKY_BOTTOM,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, worldWidth, groundY, skyPaint)
    }

    private fun drawClouds(canvas: Canvas, clouds: List<Cloud>) {
        for (cloud in clouds) {
            val r = 24f * cloud.scale
            val cx = cloud.x
            val cy = cloud.y

            fillPaint.color = GameColors.CLOUD_SHADOW
            canvas.drawRoundRect(
                cx - r * 1.9f, cy - r * 0.25f,
                cx + r * 1.9f, cy + r * 0.95f,
                r * 0.6f, r * 0.6f, fillPaint
            )

            fillPaint.color = GameColors.CLOUD_FILL
            canvas.drawCircle(cx - r * 0.95f, cy + r * 0.1f, r * 0.85f, fillPaint)
            canvas.drawCircle(cx, cy - r * 0.25f, r * 1.1f, fillPaint)
            canvas.drawCircle(cx + r * 1.0f, cy + r * 0.1f, r * 0.8f, fillPaint)
            canvas.drawRoundRect(
                cx - r * 1.75f, cy - r * 0.15f,
                cx + r * 1.75f, cy + r * 0.78f,
                r * 0.55f, r * 0.55f, fillPaint
            )
        }
    }

    private fun drawSkylineAndBushes(
        canvas: Canvas,
        worldWidth: Float,
        groundY: Float,
        skylineOffset: Float
    ) {
        // Distant city silhouettes
        val tileWidth = 240f
        var startX = -skylineOffset
        val heights = floatArrayOf(115f, 155f, 95f, 175f, 130f)
        val widths = floatArrayOf(46f, 52f, 40f, 56f, 46f)

        while (startX < worldWidth + tileWidth) {
            var bx = startX
            for (i in heights.indices) {
                val bw = widths[i]
                val bh = heights[i]
                val top = groundY - bh - 24f
                fillPaint.color = GameColors.CITY_FILL
                canvas.drawRect(bx, top, bx + bw - 2f, groundY, fillPaint)

                // Subtle lit windows
                fillPaint.color = GameColors.CITY_WINDOW
                var wy = top + 12f
                while (wy < groundY - 46f) {
                    canvas.drawRect(bx + 8f, wy, bx + 16f, wy + 10f, fillPaint)
                    canvas.drawRect(bx + bw - 18f, wy, bx + bw - 10f, wy + 10f, fillPaint)
                    wy += 22f
                }
                bx += bw
            }
            startX += tileWidth
        }

        // Foreground bush silhouettes anchored along the horizon
        val bushStep = 80f
        var bushX = -(skylineOffset * 1.5f) % bushStep
        while (bushX < worldWidth + bushStep) {
            fillPaint.color = GameColors.BUSH_DARK
            canvas.drawCircle(bushX + 20f, groundY - 6f, 34f, fillPaint)
            canvas.drawCircle(bushX + 56f, groundY - 2f, 28f, fillPaint)

            fillPaint.color = GameColors.BUSH_LIGHT
            canvas.drawCircle(bushX + 20f, groundY - 12f, 25f, fillPaint)
            canvas.drawCircle(bushX + 54f, groundY - 8f, 20f, fillPaint)
            bushX += bushStep
        }
    }

    private fun drawPipePair(canvas: Canvas, pipe: PipePair, groundY: Float) {
        val left = pipe.x
        val right = pipe.x + GameConfig.PIPE_WIDTH
        val capLeft = left - GameConfig.PIPE_CAP_OVERHANG
        val capRight = right + GameConfig.PIPE_CAP_OVERHANG
        val capH = GameConfig.PIPE_CAP_HEIGHT

        // Top pipe shaft + cap
        val topBottom = pipe.topPipeBottomY
        if (topBottom > 0f) {
            drawPipeSection(canvas, left, -10f, right, topBottom - capH)
            drawPipeSection(canvas, capLeft, topBottom - capH, capRight, topBottom)
        }

        // Bottom pipe shaft + cap
        val bottomTop = pipe.bottomPipeTopY
        if (bottomTop < groundY) {
            drawPipeSection(canvas, left, bottomTop + capH, right, groundY + 4f)
            drawPipeSection(canvas, capLeft, bottomTop, capRight, bottomTop + capH)
        }
    }

    private fun drawPipeSection(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ) {
        if (bottom <= top) return
        val width = right - left

        // Base green body
        fillPaint.color = GameColors.PIPE_BASE
        canvas.drawRect(left, top, right, bottom, fillPaint)

        // Left specular highlight bands
        fillPaint.color = GameColors.PIPE_HIGHLIGHT
        canvas.drawRect(left + width * 0.10f, top, left + width * 0.24f, bottom, fillPaint)
        canvas.drawRect(left + width * 0.28f, top, left + width * 0.34f, bottom, fillPaint)

        // Right shadow strip
        fillPaint.color = GameColors.PIPE_SHADOW
        canvas.drawRect(right - width * 0.20f, top, right, bottom, fillPaint)

        // Crisp dark outline
        strokePaint.color = GameColors.PIPE_OUTLINE
        strokePaint.strokeWidth = 3.5f
        canvas.drawRect(left, top, right, bottom, strokePaint)
    }

    private fun drawGround(
        canvas: Canvas,
        worldWidth: Float,
        groundY: Float,
        groundOffset: Float
    ) {
        val turfHeight = 28f

        // Earth layer
        fillPaint.color = GameColors.GROUND_DIRT
        canvas.drawRect(0f, groundY + turfHeight, worldWidth, GameConfig.WORLD_HEIGHT, fillPaint)

        // Subtle dirt texture stripes
        fillPaint.color = GameColors.GROUND_DIRT_SHADE
        canvas.drawRect(0f, groundY + turfHeight, worldWidth, groundY + turfHeight + 10f, fillPaint)

        // Scrolling grass turf band
        fillPaint.color = GameColors.GROUND_TURF_LIGHT
        canvas.drawRect(0f, groundY, worldWidth, groundY + turfHeight, fillPaint)

        val stripeWidth = 24f
        val period = 48f
        fillPaint.color = GameColors.GROUND_TURF_DARK
        var sx = -groundOffset - period
        while (sx < worldWidth + period) {
            tempPath.reset()
            tempPath.moveTo(sx, groundY + turfHeight)
            tempPath.lineTo(sx + stripeWidth, groundY + turfHeight)
            tempPath.lineTo(sx + stripeWidth + 14f, groundY)
            tempPath.lineTo(sx + 14f, groundY)
            tempPath.close()
            canvas.drawPath(tempPath, fillPaint)
            sx += period
        }

        // Crisp top & bottom borders on the turf strip
        strokePaint.color = GameColors.GROUND_BORDER
        strokePaint.strokeWidth = 4f
        canvas.drawLine(0f, groundY, worldWidth, groundY, strokePaint)
        canvas.drawLine(0f, groundY + turfHeight, worldWidth, groundY + turfHeight, strokePaint)
    }

    private fun drawBird(canvas: Canvas, bird: BirdState) {
        val r = GameConfig.BIRD_VISUAL_RADIUS
        canvas.save()
        canvas.translate(bird.x, bird.y)
        canvas.rotate(bird.rotationDeg)

        // Main plump oval body
        tempRect.set(-r * 1.12f, -r * 0.92f, r * 1.05f, r * 0.92f)
        fillPaint.color = GameColors.BIRD_BODY
        canvas.drawOval(tempRect, fillPaint)

        // Warm lower belly shading
        canvas.save()
        tempPath.reset()
        tempPath.addOval(tempRect, Path.Direction.CW)
        canvas.clipPath(tempPath)
        fillPaint.color = GameColors.BIRD_BODY_SHADE
        canvas.drawOval(
            -r * 1.15f, r * 0.22f,
            r * 1.1f, r * 1.15f,
            fillPaint
        )
        canvas.restore()

        // Body outline
        strokePaint.color = GameColors.BIRD_OUTLINE
        strokePaint.strokeWidth = 3.2f
        canvas.drawOval(tempRect, strokePaint)

        // Expressive eye
        val eyeX = r * 0.42f
        val eyeY = -r * 0.24f
        val eyeR = r * 0.36f
        fillPaint.color = Color.WHITE
        canvas.drawCircle(eyeX, eyeY, eyeR, fillPaint)
        strokePaint.strokeWidth = 2.6f
        canvas.drawCircle(eyeX, eyeY, eyeR, strokePaint)

        // Pupil + catchlight
        fillPaint.color = GameColors.BIRD_OUTLINE
        canvas.drawCircle(eyeX + eyeR * 0.28f, eyeY, eyeR * 0.42f, fillPaint)
        fillPaint.color = Color.WHITE
        canvas.drawCircle(eyeX + eyeR * 0.42f, eyeY - eyeR * 0.18f, eyeR * 0.15f, fillPaint)

        // Two-part orange beak
        tempRect.set(r * 0.58f, -r * 0.02f, r * 1.48f, r * 0.28f)
        fillPaint.color = GameColors.BIRD_BEAK_TOP
        canvas.drawRoundRect(tempRect, 8f, 8f, fillPaint)
        canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint)

        tempRect.set(r * 0.58f, r * 0.22f, r * 1.36f, r * 0.48f)
        fillPaint.color = GameColors.BIRD_BEAK_BOTTOM
        canvas.drawRoundRect(tempRect, 8f, 8f, fillPaint)
        canvas.drawRoundRect(tempRect, 8f, 8f, strokePaint)

        // Animated flapping wing
        val wingOffsetY = sin(bird.wingPhase) * (r * 0.24f)
        tempRect.set(
            -r * 0.82f,
            -r * 0.12f + wingOffsetY,
            r * 0.05f,
            r * 0.48f + wingOffsetY
        )
        fillPaint.color = GameColors.BIRD_WING
        canvas.drawOval(tempRect, fillPaint)
        strokePaint.strokeWidth = 2.8f
        canvas.drawOval(tempRect, strokePaint)

        canvas.restore()
    }

    private fun drawMuteButton(canvas: Canvas, worldWidth: Float, isMuted: Boolean) {
        val size = 50f
        val margin = 20f
        val left = worldWidth - margin - size
        val top = margin + 12f
        muteButtonBounds.set(left, top, left + size, top + size)

        fillPaint.color = Color.argb(120, 30, 50, 60)
        canvas.drawRoundRect(muteButtonBounds, 14f, 14f, fillPaint)
        strokePaint.color = Color.argb(200, 255, 255, 255)
        strokePaint.strokeWidth = 2.4f
        canvas.drawRoundRect(muteButtonBounds, 14f, 14f, strokePaint)

        val cx = muteButtonBounds.centerX()
        val cy = muteButtonBounds.centerY()

        // Speaker cone icon
        tempPath.reset()
        tempPath.moveTo(cx - 12f, cy - 5f)
        tempPath.lineTo(cx - 5f, cy - 5f)
        tempPath.lineTo(cx + 3f, cy - 12f)
        tempPath.lineTo(cx + 3f, cy + 12f)
        tempPath.lineTo(cx - 5f, cy + 5f)
        tempPath.lineTo(cx - 12f, cy + 5f)
        tempPath.close()

        fillPaint.color = Color.WHITE
        canvas.drawPath(tempPath, fillPaint)

        strokePaint.color = if (isMuted) GameColors.NEW_BADGE_RED else Color.WHITE
        strokePaint.strokeWidth = 2.8f
        if (isMuted) {
            canvas.drawLine(cx + 7f, cy - 7f, cx + 15f, cy + 7f, strokePaint)
            canvas.drawLine(cx + 15f, cy - 7f, cx + 7f, cy + 7f, strokePaint)
        } else {
            tempRect.set(cx + 2f, cy - 7f, cx + 11f, cy + 7f)
            canvas.drawArc(tempRect, -55f, 110f, false, strokePaint)
            tempRect.set(cx + 4f, cy - 12f, cx + 17f, cy + 12f)
            canvas.drawArc(tempRect, -55f, 110f, false, strokePaint)
        }
    }

    private fun drawHud(canvas: Canvas, engine: GameEngine) {
        val centerX = engine.worldWidth / 2f

        when (engine.phase) {
            GamePhase.READY -> {
                drawOutlinedText(
                    canvas,
                    "FLAPPY BIRD",
                    centerX,
                    205f,
                    54f,
                    GameColors.TEXT_WHITE,
                    GameColors.TEXT_SHADOW,
                    8f
                )
                drawOutlinedText(
                    canvas,
                    "GET READY!",
                    centerX,
                    268f,
                    32f,
                    GameColors.BIRD_BODY,
                    GameColors.TEXT_SHADOW,
                    5f
                )

                val bob = sin(pulseTime * 4f) * 5f
                drawTapPromptPill(canvas, centerX, 585f + bob, "TAP TO FLAP")

                if (engine.bestScore > 0) {
                    drawOutlinedText(
                        canvas,
                        "BEST: ${engine.bestScore}",
                        centerX,
                        665f,
                        26f,
                        GameColors.TEXT_WHITE,
                        GameColors.TEXT_SHADOW,
                        4.5f
                    )
                }
            }

            GamePhase.PLAYING, GamePhase.DYING -> {
                drawOutlinedText(
                    canvas,
                    engine.score.toString(),
                    centerX,
                    120f,
                    68f,
                    GameColors.TEXT_WHITE,
                    GameColors.TEXT_SHADOW,
                    9f
                )
            }

            GamePhase.GAME_OVER -> {
                drawGameOverOverlay(canvas, engine, centerX)
            }
        }
    }

    private fun drawTapPromptPill(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        label: String
    ) {
        val pillWidth = 230f
        val pillHeight = 56f
        tempRect.set(
            centerX - pillWidth / 2f,
            centerY - pillHeight / 2f,
            centerX + pillWidth / 2f,
            centerY + pillHeight / 2f
        )

        fillPaint.color = GameColors.ACCENT_ORANGE
        canvas.drawRoundRect(tempRect, 18f, 18f, fillPaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3.5f
        canvas.drawRoundRect(tempRect, 18f, 18f, strokePaint)

        drawOutlinedText(
            canvas,
            label,
            centerX,
            centerY + 10f,
            26f,
            Color.WHITE,
            GameColors.TEXT_SHADOW,
            3.5f
        )
    }

    private fun drawGameOverOverlay(
        canvas: Canvas,
        engine: GameEngine,
        centerX: Float
    ) {
        drawOutlinedText(
            canvas,
            "GAME OVER",
            centerX,
            210f,
            52f,
            GameColors.ACCENT_ORANGE,
            Color.WHITE,
            8f
        )

        val panelW = (engine.worldWidth - 64f).coerceIn(290f, 380f)
        val panelH = 210f
        val panelLeft = centerX - panelW / 2f
        val panelTop = 260f
        tempRect.set(panelLeft, panelTop, panelLeft + panelW, panelTop + panelH)

        // Drop shadow
        fillPaint.color = Color.argb(90, 0, 0, 0)
        canvas.drawRoundRect(
            panelLeft + 4f, panelTop + 8f,
            panelLeft + panelW + 4f, panelTop + panelH + 8f,
            20f, 20f, fillPaint
        )

        // Scoreboard panel
        fillPaint.color = GameColors.PANEL_BG
        canvas.drawRoundRect(tempRect, 20f, 20f, fillPaint)
        strokePaint.color = GameColors.PANEL_BORDER
        strokePaint.strokeWidth = 5f
        canvas.drawRoundRect(tempRect, 20f, 20f, strokePaint)

        // Medal slot on left side of panel
        val medalCx = panelLeft + panelW * 0.25f
        val medalCy = panelTop + 116f
        val medalR = 38f

        textFillPaint.color = GameColors.ACCENT_ORANGE
        textFillPaint.textSize = 20f
        textFillPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("MEDAL", medalCx, panelTop + 50f, textFillPaint)

        val medal = Medal.fromScore(engine.score)
        if (medal == Medal.NONE) {
            fillPaint.color = GameColors.PANEL_INNER_SHADOW
            canvas.drawCircle(medalCx, medalCy, medalR, fillPaint)
        } else {
            drawMedal(canvas, medalCx, medalCy, medalR, medal)
        }

        // Score & Best columns on right side of panel
        val statsX = panelLeft + panelW * 0.72f
        textFillPaint.color = GameColors.ACCENT_ORANGE
        textFillPaint.textSize = 20f
        canvas.drawText("SCORE", statsX, panelTop + 50f, textFillPaint)
        drawOutlinedText(
            canvas,
            engine.score.toString(),
            statsX,
            panelTop + 94f,
            38f,
            Color.WHITE,
            GameColors.PANEL_BORDER,
            5f
        )

        textFillPaint.color = GameColors.ACCENT_ORANGE
        textFillPaint.textSize = 20f
        canvas.drawText("BEST", statsX, panelTop + 136f, textFillPaint)
        drawOutlinedText(
            canvas,
            engine.bestScore.toString(),
            statsX,
            panelTop + 180f,
            38f,
            Color.WHITE,
            GameColors.PANEL_BORDER,
            5f
        )

        if (engine.isNewBest) {
            val badgeLeft = statsX - 78f
            val badgeTop = panelTop + 118f
            tempRect.set(badgeLeft, badgeTop, badgeLeft + 46f, badgeTop + 22f)
            fillPaint.color = GameColors.NEW_BADGE_RED
            canvas.drawRoundRect(tempRect, 6f, 6f, fillPaint)

            textFillPaint.color = Color.WHITE
            textFillPaint.textSize = 14f
            canvas.drawText("NEW", tempRect.centerX(), badgeTop + 16f, textFillPaint)
        }

        val bob = sin(pulseTime * 4f) * 4f
        drawTapPromptPill(canvas, centerX, panelTop + panelH + 68f + bob, "TAP TO RESTART")
    }

    private fun drawMedal(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        medal: Medal
    ) {
        val medalColor = when (medal) {
            Medal.BRONZE -> GameColors.MEDAL_BRONZE
            Medal.SILVER -> GameColors.MEDAL_SILVER
            Medal.GOLD -> GameColors.MEDAL_GOLD
            Medal.PLATINUM -> GameColors.MEDAL_PLATINUM
            Medal.NONE -> GameColors.PANEL_INNER_SHADOW
        }

        fillPaint.color = medalColor
        canvas.drawCircle(cx, cy, radius, fillPaint)

        strokePaint.color = GameColors.PANEL_BORDER
        strokePaint.strokeWidth = 3.5f
        canvas.drawCircle(cx, cy, radius, strokePaint)

        // Inner ring + glint
        strokePaint.color = Color.argb(140, 255, 255, 255)
        strokePaint.strokeWidth = 3f
        canvas.drawCircle(cx, cy, radius * 0.72f, strokePaint)

        fillPaint.color = Color.argb(190, 255, 255, 255)
        canvas.drawCircle(cx - radius * 0.34f, cy - radius * 0.34f, radius * 0.16f, fillPaint)
    }

    private fun drawOutlinedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        size: Float,
        fillColor: Int,
        strokeColor: Int,
        strokeWidth: Float
    ) {
        textStrokePaint.textSize = size
        textStrokePaint.color = strokeColor
        textStrokePaint.strokeWidth = strokeWidth
        canvas.drawText(text, x, y, textStrokePaint)

        textFillPaint.textSize = size
        textFillPaint.color = fillColor
        canvas.drawText(text, x, y, textFillPaint)
    }
}
