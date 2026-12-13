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
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel
import com.measurepro.app.viewmodel.TiltViewModel

private const val INFO_AR =
    "Как пользоваться: медленно двигайте телефон, пока ARCore не определит поверхность. Наведите перекрестие на первую точку, " +
        "нажмите «Поставить точку», затем на вторую. Режим «До объекта» показывает расстояние от телефона до точки под перекрестием.\n\n" +
        "Точность и ограничения: погрешность может достигать нескольких процентов и растёт с расстоянием, при плохом свете и на гладких " +
        "однотонных поверхностях. Для повышения точности используйте «Калибр.»: измерьте предмет известной длины и введите реальное значение. " +
        "Это не профессиональный прибор."
private const val INFO_ANGLE =
    "Метод без AR: держите телефон на известной высоте над полом, прицельтесь верхним ребром на точку на полу и нажмите «С датчика» — " +
        "будет взят угол ниже горизонта. Расстояние = высота / tg(угла).\n\n" +
        "Точность: ошибка прицеливания по ребру телефона и неточность высоты сильно влияют на результат, особенно при малых углах. " +
        "Угол должен быть от 1° до 89°."

@Composable
fun RulerScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel, onBack: () -> Unit) {
    val settings by settingsVm.settings.collectAsState()
    val onSave = rememberSaveAction(historyVm)
    var tab by rememberSaveable { mutableStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(0) }
    var info by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Рулетка", onBack) {
            IconButton(onClick = { info = true }) { Icon(Icons.Default.Info, "Инструкция") }
        }
        Tabs(listOf("Камера (AR)", "По углу (без AR)"), tab) { tab = it }
        UnitChips(settings.unit, { settingsVm.setUnit(it) }, Modifier.padding(vertical = 4.dp))
        if (tab == 0) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(mode == 0, { mode = 0 }, label = { Text("Между точками") })
                FilterChip(mode == 1, { mode = 1 }, label = { Text("До объекта") })
            }
            Box(Modifier.weight(1f)) {
                ArMeasure(
                    tool = if (mode == 0) ArTool.RULER else ArTool.CAMERA,
                    settings = settings, onSave = onSave,
                    onCalibrate = { settingsVm.setScale(it) }
                )
            }
        } else {
            DepressionTab(settingsVm, onSave, Modifier.weight(1f))
        }
    }
    if (info) InfoDialog("Рулетка", if (tab == 0) INFO_AR else INFO_ANGLE) { info = false }
}

@Composable
private fun DepressionTab(settingsVm: SettingsViewModel, onSave: (MeasureResult, String) -> Unit, modifier: Modifier) {
    val tiltVm: TiltViewModel = viewModel()
    val tilt by tiltVm.tilt.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val u = settings.unit
    var h by rememberSaveable { mutableStateOf("") }
    var ang by rememberSaveable { mutableStateOf("") }
    var save by remember { mutableStateOf(false) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!tiltVm.sensor.available) {
            Text("В устройстве нет датчиков наклона — метод недоступен.")
        } else {
            NumField("Высота телефона над полом, " + u.label, h, { h = it }, Modifier.fillMaxWidth())
            ElevationField("Угол ниже горизонта, °", ang, { ang = it }, tilt, sign = -1)
            val hv = h.toDoubleRu()?.div(u.perMeter)
            val av = ang.toDoubleRu()
            val d = if (hv != null && av != null && hv > 0) Geometry.distanceByDepression(hv, av) else null
            ResultCard(d?.let { Fmt.length(it, u) } ?: "—", "Расстояние до точки на полу")
            Button(
                enabled = d != null, onClick = { save = true }
            ) { Text("Сохранить") }
            Note("Угол берётся вдоль верхнего ребра телефона. Погрешность выше, чем у AR.")
            SensorSourceNote(tiltVm.sensor.sourceName)
            if (save && d != null) {
                val r = MeasureResult(MeasureKind.LENGTH, d, "Высота " + h + " " + u.label + ", угол вниз " + ang + "°", "Рулетка (по углу)", "Датчики наклона")
                SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
            }
        }
    }
}
