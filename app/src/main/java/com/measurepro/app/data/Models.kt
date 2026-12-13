package com.measurepro.app.data

/** Значения хранятся в СИ: метры, квадратные метры, градусы. */
enum class MeasureKind { LENGTH, AREA, ANGLE }

enum class ThemeMode(val label: String) {
    SYSTEM("Системная"), LIGHT("Светлая"), DARK("Тёмная")
}

data class HistoryEntry(
    val id: Long,
    val name: String,
    val tool: String,
    val method: String,
    val kind: MeasureKind,
    val value: Double,
    val details: String,
    val timestamp: Long
)

data class Settings(
    val unit: LengthUnit = LengthUnit.CM,
    val scale: Double = 1.0,
    val flatX: Float = 0f,
    val flatY: Float = 0f,
    val vertX: Float = 0f,
    val vertY: Float = 0f,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val sound: Boolean = true,
    val vibrate: Boolean = true
)
