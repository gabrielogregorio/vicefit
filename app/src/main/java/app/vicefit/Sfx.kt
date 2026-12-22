package app.vicefit

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class Sound(val res: Int) {
    TICK(R.raw.tick),
    SELECT(R.raw.select),
    WHOOSH(R.raw.whoosh),
    BEEP(R.raw.beep),
    GO(R.raw.go),
    MISSION(R.raw.mission_passed),
    LEVEL_UP(R.raw.level_up),
    WASTED(R.raw.wasted),
    REST_END(R.raw.rest_end),
}

/** Short sounds through SoundPool + vibration. */
class Sfx(ctx: Context) {
    private val pool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids = Sound.entries.associateWith { pool.load(ctx, it.res, 1) }

    // VibratorManager only exists from API 31; Wear OS 3 (API 30) still uses the old service
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    fun play(sound: Sound, volume: Float = 1f) {
        val id = ids[sound] ?: return
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    /** One pulse at full motor power: the predefined click was too weak to feel on the wrist mid-exercise. */
    fun vibrateShort() {
        vibrator.vibrate(VibrationEffect.createOneShot(SHORT_MS, FULL))
    }

    /** Three pulses at full power, the last one longer: set, rest and mission endings. */
    fun vibrateStrong() {
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 80, 200, 80, 420), intArrayOf(0, FULL, 0, FULL, 0, FULL), -1))
    }

    fun release() {
        pool.release()
    }

    companion object {
        /** Maximum amplitude the API accepts (100%). */
        const val FULL = 255
        const val SHORT_MS = 120L
    }
}
