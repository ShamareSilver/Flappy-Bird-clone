package com.example.flappybird.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Persists the player's high score and audio mute preference in [SharedPreferences].
 */
class ScoreRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getBestScore(): Int = prefs.getInt(KEY_BEST_SCORE, 0)

    fun saveBestScore(score: Int) {
        if (score > getBestScore()) {
            prefs.edit().putInt(KEY_BEST_SCORE, score).apply()
        }
    }

    fun isMuted(): Boolean = prefs.getBoolean(KEY_MUTED, false)

    fun setMuted(muted: Boolean) {
        prefs.edit().putBoolean(KEY_MUTED, muted).apply()
    }

    private companion object {
        const val PREFS_NAME = "flappy_bird_prefs"
        const val KEY_BEST_SCORE = "best_score"
        const val KEY_MUTED = "is_muted"
    }
}
