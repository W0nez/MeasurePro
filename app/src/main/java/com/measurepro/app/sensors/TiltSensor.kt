package com.measurepro.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * up — единичный вектор «вверх» в системе координат устройства (X вправо, Y к верхнему краю, Z из экрана).
 * normalWorld — нормаль экрана в мировой системе (есть только при гироскопном датчике).
 */
class Tilt(val up: FloatArray, val normalWorld: FloatArray?, val fused: Boolean)

class TiltSensor(context: Context) {
    private val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val fusedSensor: Sensor? = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    private val accel: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    val hasFused get() = fusedSensor != null
    val hasAccelerometer get() = accel != null
    val hasGyroscope get() = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
    val available get() = fusedSensor != null || accel != null

    val sourceName: String
        get() = if (fusedSensor != null) "гироскоп + акселерометр (GAME_ROTATION_VECTOR)"
        else if (accel != null) "акселерометр" else "нет датчиков"

    fun flow(): Flow<Tilt> = callbackFlow {
        val rot = FloatArray(9)
        val lp = FloatArray(3)
        var init = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (e.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
                    SensorManager.getRotationMatrixFromVector(rot, e.values)
                    trySend(Tilt(floatArrayOf(rot[6], rot[7], rot[8]), floatArrayOf(rot[2], rot[5], rot[8]), true))
                } else if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    if (!init) { for (i in 0..2) lp[i] = e.values[i]; init = true }
                    else for (i in 0..2) lp[i] += 0.15f * (e.values[i] - lp[i])
                    val n = sqrt(lp[0] * lp[0] + lp[1] * lp[1] + lp[2] * lp[2])
                    if (n > 1e-3f) trySend(Tilt(floatArrayOf(lp[0] / n, lp[1] / n, lp[2] / n), null, false))
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        val s = fusedSensor ?: accel
        if (s != null) sm.registerListener(listener, s, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { sm.unregisterListener(listener) }
    }.conflate()
}

object TiltMath {
    private fun d(r: Double) = Math.toDegrees(r)

    /** Горизонтальный режим: наклон по X и Y. Вертикальный: крен вокруг оси Z и отклон экрана. */
    fun levelAngles(up: FloatArray, vertical: Boolean): Pair<Double, Double> =
        if (!vertical) d(asin(up[0].toDouble().coerceIn(-1.0, 1.0))) to d(asin(up[1].toDouble().coerceIn(-1.0, 1.0)))
        else d(atan2(up[0].toDouble(), up[1].toDouble())) to d(asin(up[2].toDouble().coerceIn(-1.0, 1.0)))

    /** Угол верхнего ребра телефона над горизонтом (вниз — отрицательный). */
    fun elevationDeg(up: FloatArray): Double = d(asin(up[1].toDouble().coerceIn(-1.0, 1.0)))
}
