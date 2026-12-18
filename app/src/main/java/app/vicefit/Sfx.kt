package app.vicefit

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class Som(val res: Int) {
    TICK(R.raw.tick),
    SELECT(R.raw.select),
    WHOOSH(R.raw.whoosh),
    BEEP(R.raw.beep),
    GO(R.raw.go),
    MISSAO(R.raw.mission_passed),
    NIVEL(R.raw.level_up),
    WASTED(R.raw.wasted),
    FIM_DESCANSO(R.raw.rest_end),
}

/** Sons curtos via SoundPool + vibracao. */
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

    private val ids = Som.entries.associateWith { pool.load(ctx, it.res, 1) }

    private val vibrator: Vibrator =
        (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator

    fun tocar(som: Som, volume: Float = 1f) {
        val id = ids[som] ?: return
        pool.play(id, volume, volume, 1, 0, 1f)
    }

    fun vibrarCurto() {
        vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
    }

    fun vibrarForte() {
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 120, 80, 120, 80, 260), -1))
    }

    fun soltar() {
        pool.release()
    }
}
