package com.measurepro.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.measurepro.app.data.Fmt
import com.measurepro.app.data.MeasureKind
import com.measurepro.app.domain.Geometry
import com.measurepro.app.sensors.Tilt
import com.measurepro.app.sensors.TiltMath
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel
import com.measurepro.app.viewmodel.TiltViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin

private val INFOS = listOf(
    "Горизонтальный: положите телефон на поверхность — показан угол её наклона к горизонту.\n" +
        "Вертикальный: приложите телефон верхним ребром вдоль линии — показан угол ребра к горизонту (вверх — плюс).\n" +
        "«Зафиксировать» запоминает значение, «Сохранить» отправляет его в историю.\n\n" +
        "Точность: обычно доли градуса в идеальных условиях; при вибрации и на неровных поверхностях выше. Не заменяет профессиональный угломер.",
    "Приложите телефон задней стороной к первой поверхности (экран должен смотреть в помещение), нажмите «Зафиксировать 1». " +
        "Затем так же ко второй поверхности и «Зафиксировать 2». Показан внутренний угол между поверхностями.\n\n" +
        "Нужен гироскопный датчик (GAME_ROTATION_VECTOR). Делайте оба замера в течение нескольких секунд — гироскоп со временем дрейфует. " +
        "Погрешность обычно составляет градусы.",
    "Поставьте три точки в AR: точку на первой стороне, вершину угла, точку на второй стороне. Результат — угол при вершине.\n\n" +
        "Точность ограничена отслеживанием ARCore и тем, насколько точно поставлены точки; для малых углов и далёких точек ошибка больше."
)

@Composable
fun ProtractorScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel, onBack: () -> Unit) {
    val tiltVm: TiltViewModel = viewModel()
    val tilt by tiltVm.tilt.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val onSave = rememberSaveAction(historyVm)
    var tab by rememberSaveable { mutableStateOf(0) }
    var info by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Угломер", onBack) {
            IconButton(onClick = { info = true }) { Icon(Icons.Default.Info, "Инструкция") }
        }
        Tabs(listOf("Наклон", "Поверхности", "Камера"), tab) { tab = it }
        when (tab) {
            0 -> InclinationTab(tiltVm, tilt, onSave)
            1 -> SurfacesTab(tiltVm, tilt, onSave)
            else -> Box(Modifier.weight(1f)) { ArMeasure(ArTool.ANGLE, settings, onSave) }
        }
    }
    if (info) InfoDialog("Угломер", INFOS[tab]) { info = false }
}

@Composable
private fun InclinationTab(tiltVm: TiltViewModel, tilt: Tilt?, onSave: (MeasureResult, String) -> Unit) {
    var vertical by rememberSaveable { mutableStateOf(false) }
    var frozen by remember { mutableStateOf<Pair<Double, String>?>(null) }
    var save by remember { mutableStateOf(false) }

    if (!tiltVm.sensor.available) {
        CenterMessage("Датчики наклона недоступны. Эмуляция датчиков не используется.")
        return
    }
    val live: Pair<Double, String>? = tilt?.let { t ->
        if (!vertical) {
            val a = Math.toDegrees(acos(abs(t.up[2]).toDouble().coerceIn(0.0, 1.0)))
            val x = Math.toDegrees(asin(t.up[0].toDouble().coerceIn(-1.0, 1.0)))
            val y = Math.toDegrees(asin(t.up[1].toDouble().coerceIn(-1.0, 1.0)))
            a to String.format(Locale.getDefault(), "Горизонтальный режим; по короткой стороне %.1f°, по длинной %.1f°", x, y)
        } else {
            val a = TiltMath.elevationDeg(t.up)
            a to "Вертикальный режим; угол верхнего ребра к горизонту (вверх — плюс)"
        }
    }
    val shown = frozen ?: live

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!vertical, { vertical = false; frozen = null }, label = { Text("Горизонтальный") })
            FilterChip(vertical, { vertical = true; frozen = null }, label = { Text("Вертикальный") })
        }
        ResultCard(shown?.let { Fmt.angle(it.first) } ?: "—", shown?.second ?: "")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { frozen = if (frozen == null) live else null }, enabled = live != null) {
                Text(if (frozen == null) "Зафиксировать" else "Снять")
            }
            OutlinedButton(onClick = { save = true }, enabled = shown != null) { Text("Сохранить") }
        }
        Note("Возможна погрешность датчика (обычно доли градуса, выше при вибрации).")
        SensorSourceNote(tiltVm.sensor.sourceName)
    }
    if (save && shown != null) {
        val r = MeasureResult(MeasureKind.ANGLE, shown.first, shown.second, "Угломер (наклон)", "Датчики: " + tiltVm.sensor.sourceName)
        SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
    }
}

@Composable
private fun SurfacesTab(tiltVm: TiltViewModel, tilt: Tilt?, onSave: (MeasureResult, String) -> Unit) {
    var n1 by remember { mutableStateOf<FloatArray?>(null) }
    var n2 by remember { mutableStateOf<FloatArray?>(null) }
    var save by remember { mutableStateOf(false) }

    if (!tiltVm.sensor.hasFused) {
        CenterMessage(
            "Для угла между поверхностями нужен гироскопный датчик (GAME_ROTATION_VECTOR), а он на этом устройстве недоступен. " +
                "Используйте вкладку «Камера» или «Наклон»."
        )
        return
    }
    val a = n1
    val b = n2
    val inner: Double? = if (a != null && b != null) 180.0 - Geometry.angleBetweenVectors(a, b) else null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Приложите телефон задней стороной к поверхности (экран смотрит в помещение) и зафиксируйте.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { n1 = tilt?.normalWorld?.copyOf() }, enabled = tilt?.normalWorld != null) {
                Text(if (a == null) "Зафиксировать 1" else "Заново 1")
            }
            Button(onClick = { n2 = tilt?.normalWorld?.copyOf() }, enabled = tilt?.normalWorld != null && a != null) {
                Text(if (b == null) "Зафиксировать 2" else "Заново 2")
            }
        }
        ResultCard(inner?.let { Fmt.angle(it) } ?: "—", if (inner != null) "Внутренний угол между поверхностями" else "Зафиксируйте обе поверхности")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { n1 = null; n2 = null }) { Text("Сброс") }
            OutlinedButton(onClick = { save = true }, enabled = inner != null) { Text("Сохранить") }
        }
        Note("Возможна погрешность в несколько градусов; гироскоп со временем дрейфует — не затягивайте между замерами.")
        SensorSourceNote(tiltVm.sensor.sourceName)
    }
    if (save && inner != null) {
        val r = MeasureResult(MeasureKind.ANGLE, inner, "Внутренний угол между двумя поверхностями", "Угломер (поверхности)", "Датчики: гироскоп + акселерометр")
        SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
    }
}
