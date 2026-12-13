package com.measurepro.app.domain

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.sqrt
import kotlin.math.tan

object Geometry {
    data class Rect(val length: Double, val width: Double) {
        val area get() = length * width
    }

    fun dist(a: FloatArray, b: FloatArray): Double {
        val dx = (a[0] - b[0]).toDouble()
        val dy = (a[1] - b[1]).toDouble()
        val dz = (a[2] - b[2]).toDouble()
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    /** Ось Y мира ARCore направлена вверх (против силы тяжести). */
    fun verticalDiff(a: FloatArray, b: FloatArray): Double = abs((a[1] - b[1]).toDouble())

    fun angleAt(a: FloatArray, v: FloatArray, b: FloatArray): Double? {
        val ax = (a[0] - v[0]).toDouble(); val ay = (a[1] - v[1]).toDouble(); val az = (a[2] - v[2]).toDouble()
        val bx = (b[0] - v[0]).toDouble(); val by = (b[1] - v[1]).toDouble(); val bz = (b[2] - v[2]).toDouble()
        val la = sqrt(ax * ax + ay * ay + az * az)
        val lb = sqrt(bx * bx + by * by + bz * bz)
        if (la < 1e-6 || lb < 1e-6) return null
        val c = ((ax * bx + ay * by + az * bz) / (la * lb)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(c))
    }

    /** Прямоугольник: длина = |P1P2|, ширина = расстояние от P3 до прямой P1P2. */
    fun rect(p1: FloatArray, p2: FloatArray, p3: FloatArray): Rect? {
        val dx = (p2[0] - p1[0]).toDouble(); val dy = (p2[1] - p1[1]).toDouble(); val dz = (p2[2] - p1[2]).toDouble()
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-6) return null
        val vx = (p3[0] - p1[0]).toDouble(); val vy = (p3[1] - p1[1]).toDouble(); val vz = (p3[2] - p1[2]).toDouble()
        val cx = vy * dz - vz * dy
        val cy = vz * dx - vx * dz
        val cz = vx * dy - vy * dx
        return Rect(len, sqrt(cx * cx + cy * cy + cz * cz) / len)
    }

    fun angleBetweenVectors(a: FloatArray, b: FloatArray): Double {
        val c = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]).toDouble().coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(c))
    }

    /** Высота = рост глаз + d·tg(α). */
    fun heightByEye(d: Double, topDeg: Double, eye: Double): Double? =
        if (abs(topDeg) >= 89.0) null else eye + d * tan(Math.toRadians(topDeg))

    /** Высота = d·(tg(α) − tg(β)), β — угол на основание (ниже горизонта отрицателен). */
    fun heightByBase(d: Double, topDeg: Double, baseDeg: Double): Double? =
        if (abs(topDeg) >= 89.0 || abs(baseDeg) >= 89.0) null
        else d * (tan(Math.toRadians(topDeg)) - tan(Math.toRadians(baseDeg)))

    /** Расстояние до точки на полу: d = h / tg(угол ниже горизонта). */
    fun distanceByDepression(h: Double, depressionDeg: Double): Double? =
        if (depressionDeg < 1.0 || depressionDeg > 89.0) null else h / tan(Math.toRadians(depressionDeg))
}
