package com.measurepro.app.data

import java.util.Locale

enum class LengthUnit(
    val label: String,
    val areaLabel: String,
    val perMeter: Double,
    val imperial: Boolean,
    val lenDec: Int,
    val areaDec: Int
) {
    MM("мм", "мм²", 1000.0, false, 0, 0),
    CM("см", "см²", 100.0, false, 1, 0),
    M("м", "м²", 1.0, false, 2, 2),
    IN("дюйм", "дюйм²", 39.37007874, true, 1, 1),
    FT("фут", "фут²", 3.280839895, true, 2, 2)
}

object Fmt {
    private fun f(v: Double, dec: Int): String = String.format(Locale.getDefault(), "%." + dec + "f", v)

    fun lengthNum(m: Double, u: LengthUnit) = f(m * u.perMeter, u.lenDec)
    fun length(m: Double, u: LengthUnit) = lengthNum(m, u) + " " + u.label
    fun areaNum(m2: Double, u: LengthUnit) = f(m2 * u.perMeter * u.perMeter, u.areaDec)
    fun area(m2: Double, u: LengthUnit) = areaNum(m2, u) + " " + u.areaLabel
    fun angle(deg: Double) = f(deg, 1) + "°"

    fun entry(e: HistoryEntry, u: LengthUnit): String = when (e.kind) {
        MeasureKind.LENGTH -> length(e.value, u)
        MeasureKind.AREA -> area(e.value, u)
        MeasureKind.ANGLE -> angle(e.value)
    }

    fun entryNumber(e: HistoryEntry, u: LengthUnit): String = when (e.kind) {
        MeasureKind.LENGTH -> lengthNum(e.value, u)
        MeasureKind.AREA -> areaNum(e.value, u)
        MeasureKind.ANGLE -> f(e.value, 1)
    }

    fun entryUnit(e: HistoryEntry, u: LengthUnit): String = when (e.kind) {
        MeasureKind.LENGTH -> u.label
        MeasureKind.AREA -> u.areaLabel
        MeasureKind.ANGLE -> "°"
    }
}
