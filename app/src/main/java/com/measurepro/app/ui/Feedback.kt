package com.measurepro.app.ui

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object Feedback {
    @Suppress("DEPRECATION")
    private fun vibrator(ctx: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= 31)
            (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        else ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

    fun levelReached(ctx: Context, sound: Boolean, vibrate: Boolean) {
        if (vibrate) {
            vibrator(ctx)?.takeIf { it.hasVibrator() }
                ?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        }
        if (sound) {
            runCatching {
                val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
                tg.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
                Handler(Looper.getMainLooper()).postDelayed({ tg.release() }, 300)
            }
        }
    }
}
