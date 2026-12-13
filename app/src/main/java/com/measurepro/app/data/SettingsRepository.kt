package com.measurepro.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    fun update(transform: (Settings) -> Settings) {
        val n = transform(_state.value)
        save(n)
        _state.value = n
    }

    private inline fun <reified T : Enum<T>> enumOr(s: String?, d: T): T =
        enumValues<T>().firstOrNull { it.name == s } ?: d

    private fun load(): Settings = Settings(
        unit = enumOr(prefs.getString("unit", null), LengthUnit.CM),
        scale = prefs.getString("scale", "1.0")?.toDoubleOrNull() ?: 1.0,
        flatX = prefs.getFloat("flatX", 0f),
        flatY = prefs.getFloat("flatY", 0f),
        vertX = prefs.getFloat("vertX", 0f),
        vertY = prefs.getFloat("vertY", 0f),
        theme = enumOr(prefs.getString("theme", null), ThemeMode.SYSTEM),
        sound = prefs.getBoolean("sound", true),
        vibrate = prefs.getBoolean("vibrate", true)
    )

    private fun save(s: Settings) {
        prefs.edit()
            .putString("unit", s.unit.name)
            .putString("scale", s.scale.toString())
            .putFloat("flatX", s.flatX)
            .putFloat("flatY", s.flatY)
            .putFloat("vertX", s.vertX)
            .putFloat("vertY", s.vertY)
            .putString("theme", s.theme.name)
            .putBoolean("sound", s.sound)
            .putBoolean("vibrate", s.vibrate)
            .apply()
    }
}
