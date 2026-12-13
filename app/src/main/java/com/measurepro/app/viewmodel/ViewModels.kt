package com.measurepro.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.measurepro.app.data.*
import com.measurepro.app.sensors.Tilt
import com.measurepro.app.sensors.TiltSensor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.io.File

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository(app)
    val settings: StateFlow<Settings> = repo.state

    fun setUnit(u: LengthUnit) = repo.update { it.copy(unit = u) }
    fun setImperial(imperial: Boolean) = repo.update {
        if (it.unit.imperial == imperial) it else it.copy(unit = if (imperial) LengthUnit.IN else LengthUnit.CM)
    }
    fun setScale(f: Double) = repo.update { it.copy(scale = f) }
    fun resetScale() = repo.update { it.copy(scale = 1.0) }
    fun setTheme(t: ThemeMode) = repo.update { it.copy(theme = t) }
    fun setSound(v: Boolean) = repo.update { it.copy(sound = v) }
    fun setVibrate(v: Boolean) = repo.update { it.copy(vibrate = v) }
    fun setLevelOffset(vertical: Boolean, x: Float, y: Float) = repo.update {
        if (vertical) it.copy(vertX = x, vertY = y) else it.copy(flatX = x, flatY = y)
    }
    fun resetLevelOffsets() = repo.update { it.copy(flatX = 0f, flatY = 0f, vertX = 0f, vertY = 0f) }
}

class HistoryViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = HistoryRepository(app)
    val items: StateFlow<List<HistoryEntry>> = repo.items

    fun add(kind: MeasureKind, value: Double, tool: String, method: String, details: String, name: String) {
        repo.add(
            HistoryEntry(
                id = System.currentTimeMillis(), name = name.ifBlank { tool }, tool = tool,
                method = method, kind = kind, value = value, details = details,
                timestamp = System.currentTimeMillis()
            )
        )
    }
    fun edit(e: HistoryEntry) = repo.update(e)
    fun delete(id: Long) = repo.delete(id)
    fun clear() = repo.clear()
    fun export(csv: Boolean, unit: LengthUnit): File = Exporter.write(app, csv, items.value, unit)
}

class TiltViewModel(app: Application) : AndroidViewModel(app) {
    val sensor = TiltSensor(app)
    val tilt: StateFlow<Tilt?> =
        if (sensor.available) sensor.flow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(3000), null)
        else MutableStateFlow(null)
}
