package com.measurepro.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.ar.core.ArCoreApk
import com.measurepro.app.data.ThemeMode
import com.measurepro.app.sensors.TiltSensor
import com.measurepro.app.viewmodel.SettingsViewModel
import java.util.Locale

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun SettingsScreen(settingsVm: SettingsViewModel) {
    val s by settingsVm.settings.collectAsState()
    val ctx = LocalContext.current
    val sensor = remember { TiltSensor(ctx) }
    val arText = remember {
        when (ArCoreApk.getInstance().checkAvailability(ctx)) {
            ArCoreApk.Availability.SUPPORTED_INSTALLED -> "поддерживается, установлен"
            ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED,
            ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD -> "поддерживается, нужна установка/обновление Google Play Services for AR"
            ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> "не поддерживается"
            else -> "не удалось определить"
        }
    }
    fun yn(b: Boolean) = if (b) "есть" else "нет"

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Настройки")
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Section("Единицы измерения") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!s.unit.imperial, { settingsVm.setImperial(false) }, label = { Text("Метрическая") })
                    FilterChip(s.unit.imperial, { settingsVm.setImperial(true) }, label = { Text("Имперская") })
                }
                UnitChips(s.unit, { settingsVm.setUnit(it) }, Modifier.padding(horizontal = 0.dp))
            }
            Section("Тема") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(s.theme == m, { settingsVm.setTheme(m) }, label = { Text(m.label) })
                    }
                }
            }
            Section("Уровень") {
                SwitchRow("Вибрация при ровном положении", s.vibrate) { settingsVm.setVibrate(it) }
                SwitchRow("Звук при ровном положении", s.sound) { settingsVm.setSound(it) }
            }
            Section("Калибровка") {
                Text("Поправка масштаба AR: ×" + String.format(Locale.getDefault(), "%.3f", s.scale))
                Note("Измерьте в «Рулетке» предмет известной длины и нажмите «Калибр.».")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { settingsVm.resetScale() }, enabled = s.scale != 1.0) { Text("Сбросить масштаб") }
                    OutlinedButton(onClick = { settingsVm.resetLevelOffsets() }) { Text("Сбросить ноль уровня") }
                }
            }
            Section("Устройство") {
                Text("ARCore: $arText")
                Text("Акселерометр: " + yn(sensor.hasAccelerometer))
                Text("Гироскоп: " + yn(sensor.hasGyroscope))
                Text("Гироскопный датчик наклона (GAME_ROTATION_VECTOR): " + yn(sensor.hasFused))
            }
            Section("О точности") {
                Text(
                    "Все значения получены датчиками и камерой смартфона и содержат погрешность. Результаты AR зависят от света, " +
                        "текстуры поверхности и расстояния; углы — от качества датчиков. Приложение не заменяет поверенные " +
                        "измерительные приборы. Основные инструменты работают без интернета, регистрация не требуется."
                )
            }
        }
    }
}
