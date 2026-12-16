package com.example.flappybird.ui

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import com.example.flappybird.audio.SoundEffects
import com.example.flappybird.data.ScoreRepository
import com.example.flappybird.game.GameConfig
import com.example.flappybird.game.GameEngine
import com.example.flappybird.game.GameEventListener
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Custom [SurfaceView] hosting the dedicated 60+ FPS game loop thread.
 *
 * Bridges Android touch/key input, [GameEngine] updates, [GameRenderer] drawing,
 * [SoundEffects], and [ScoreRepository] persistence.
 */
class FlappyBirdView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    private sealed interface InputEvent {
        data class Touch(val pixelX: Float, val pixelY: Float) : InputEvent
        data object KeyFlap : InputEvent
    }

    private val scoreRepository = ScoreRepository(context)
    private val soundEffects = SoundEffects(initialMuted = scoreRepository.isMuted())
    private val renderer = GameRenderer()
    private val inputQueue = ConcurrentLinkedQueue<InputEvent>()
    private val engineLock = Any()

    private val engine = GameEngine(
        initialBestScore = scoreRepository.getBestScore(),
        listener = object : GameEventListener {
            override fun onFlap() = soundEffects.playFlap()
            override fun onScore(newScore: Int) = soundEffects.playScore()
            override fun onHit() = soundEffects.playHit()
            override fun onDie() = soundEffects.playDie()
            override fun onNewBestScore(bestScore: Int) {
                scoreRepository.saveBestScore(bestScore)
            }
        }
    )

    private var gameThread: GameLoopThread? = null
    private var surfaceReady = false
    private var hostResumed = false

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        if (hostResumed) {
            startLoop()
        }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        synchronized(engineLock) {
            engine.setWorldSize(width, height)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopLoop()
    }

    fun onHostResume() {
        hostResumed = true
        if (surfaceReady) {
            startLoop()
        }
    }

    fun onHostPause() {
        hostResumed = false
        stopLoop()
    }

    fun onHostDestroy() {
        stopLoop()
        soundEffects.release()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            inputQueue.add(InputEvent.Touch(event.x, event.y))
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SPACE ||
            keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER
        ) {
            if (event?.repeatCount == 0) {
                inputQueue.add(InputEvent.KeyFlap)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun startLoop() {
        if (gameThread != null) return
        gameThread = GameLoopThread().apply { start() }
    }

    private fun stopLoop() {
        val thread = gameThread ?: return
        gameThread = null
        thread.requestStop()
        var joined = false
        while (!joined) {
            try {
                thread.join(500)
                joined = true
            } catch (_: InterruptedException) {
                // Retry join until loop exits cleanly
            }
        }
    }

    private inner class GameLoopThread : Thread("FlappyBirdGameLoop") {

        @Volatile
        private var running = true

        fun requestStop() {
            running = false
        }

        override fun run() {
            var lastTimeNs = System.nanoTime()

            while (running) {
                val frameStartNs = System.nanoTime()
                val dtSeconds = ((frameStartNs - lastTimeNs) / 1_000_000_000f)
                    .coerceIn(0f, GameConfig.MAX_FRAME_DT)
                lastTimeNs = frameStartNs

                val canvas = holder.lockCanvas()
                if (canvas != null) {
                    try {
                        val scale = canvas.height.toFloat() / engine.worldHeight
                        synchronized(engineLock) {
                            processQueuedInput(scale)
                            engine.update(dtSeconds)
                            renderer.render(canvas, engine, soundEffects.isMuted, dtSeconds)
                        }
                    } finally {
                        holder.unlockCanvasAndPost(canvas)
                    }
                }

                // Target ~60 FPS cap when surface lock doesn't already VSync-block
                val elapsedMs = (System.nanoTime() - frameStartNs) / 1_000_000L
                val sleepMs = 16L - elapsedMs
                if (sleepMs > 1L) {
                    try {
                        sleep(sleepMs)
                    } catch (_: InterruptedException) {
                        // Exit check happens at loop condition
                    }
                }
            }
        }

        private fun processQueuedInput(scale: Float) {
            while (true) {
                val event = inputQueue.poll() ?: break
                when (event) {
                    is InputEvent.KeyFlap -> engine.onTap()
                    is InputEvent.Touch -> {
                        if (scale > 0f) {
                            val worldX = event.pixelX / scale
                            val worldY = event.pixelY / scale
                            if (renderer.muteButtonBounds.contains(worldX, worldY)) {
                                val nextMuted = !soundEffects.isMuted
                                soundEffects.isMuted = nextMuted
                                scoreRepository.setMuted(nextMuted)
                                continue
                            }
                        }
                        engine.onTap()
                    }
                }
            }
        }
    }
}
