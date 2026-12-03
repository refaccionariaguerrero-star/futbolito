package com.futbolito.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.futbolito.app.BuildConfig
import com.futbolito.app.game.PitchLevel
import java.io.File
import java.io.FileOutputStream

/**
 * Persistencia local de preferencias, récords y escudo personalizado subido desde la galería.
 * Claves estables para no perder datos al actualizar el APK (Regla 11).
 */
class FutbolitoPreferences(private val context: Context) {

    private val prefs = context.getSharedPreferences("futbolito_prefs", Context.MODE_PRIVATE)
    private val logoFile = File(context.filesDir, "custom_team_logo.png")

    var isNightMode: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_MODE, false)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_MODE, value).apply()

    var isSoundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND, value).apply()

    var isHapticsEnabled: Boolean
        get() = prefs.getBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var teamColorIndex: Int
        get() = prefs.getInt(KEY_TEAM_COLOR, 0)
        set(value) = prefs.edit().putInt(KEY_TEAM_COLOR, value).apply()

    var playerName: String
        get() = prefs.getString(KEY_PLAYER_NAME, "Jugador") ?: "Jugador"
        set(value) = prefs.edit().putString(KEY_PLAYER_NAME, value.trim().ifBlank { "Jugador" }).apply()

    var matchServerUrl: String
        get() = prefs.getString(KEY_MATCH_SERVER, BuildConfig.DEFAULT_MATCH_SERVER)
            ?: BuildConfig.DEFAULT_MATCH_SERVER
        set(value) = prefs.edit().putString(KEY_MATCH_SERVER, value.trim()).apply()

    var bestTimeAttackGoals: Int
        get() = prefs.getInt(KEY_BEST_TIME_ATTACK, 0)
        set(value) {
            if (value > bestTimeAttackGoals) {
                prefs.edit().putInt(KEY_BEST_TIME_ATTACK, value).apply()
            }
        }

    var bestBackAndForthGoals: Int
        get() = prefs.getInt(KEY_BEST_BACK_AND_FORTH, 0)
        set(value) {
            if (value > bestBackAndForthGoals) {
                prefs.edit().putInt(KEY_BEST_BACK_AND_FORTH, value).apply()
            }
        }

    fun getBestLevelTime(level: PitchLevel): Int? =
        prefs.getInt("best_level_time_${level.number}", -1).takeIf { it >= 0 }

    fun updateBestLevelTimeIfBetter(level: PitchLevel, seconds: Int): Boolean {
        val current = getBestLevelTime(level)
        if (current == null || seconds < current) {
            prefs.edit().putInt("best_level_time_${level.number}", seconds).apply()
            return true
        }
        return false
    }

    /**
     * Guarda una imagen elegida desde la galería como escudo local (escalada a máx. 384px).
     */
    fun saveCustomLogo(uri: Uri): Bitmap? {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val maxDim = 384
            val scaled = if (raw.width > maxDim || raw.height > maxDim) {
                val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * ratio).toInt().coerceAtLeast(1),
                    (raw.height * ratio).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                raw
            }

            FileOutputStream(logoFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            scaled
        } catch (_: Exception) {
            null
        }
    }

    fun loadCustomLogo(): Bitmap? {
        return if (logoFile.exists()) {
            try {
                BitmapFactory.decodeFile(logoFile.absolutePath)
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    }

    fun clearCustomLogo() {
        if (logoFile.exists()) logoFile.delete()
    }

    companion object {
        private const val KEY_NIGHT_MODE = "night_mode"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_TEAM_COLOR = "team_color_index"
        private const val KEY_PLAYER_NAME = "player_name"
        private const val KEY_MATCH_SERVER = "match_server_url"
        private const val KEY_BEST_TIME_ATTACK = "best_time_attack_goals"
        private const val KEY_BEST_BACK_AND_FORTH = "best_back_and_forth_goals"
    }
}

