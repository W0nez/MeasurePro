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

@Composable
fun HeightScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel, onBack: () -> Unit) {
    val settings by settingsVm.settings.collectAsState()
    val onSave = rememberSaveAction(historyVm)
    var tab by rememberSaveable { mutableStateOf(0) }
    var info by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Высота", onBack) {
            IconButton(onClick = { info = true }) { Icon(Icons.Default.Info, "Инструкция") }
        }
        Tabs(listOf("Камера (AR)", "По углу"), tab) { tab = it }
        UnitChips(settings.unit, { settingsVm.setUnit(it) }, Modifier.padding(vertical = 4.dp))
        if (tab == 0) {
            Box(Modifier.weight(1f)) { ArMeasure(ArTool.HEIGHT, settings, onSave) }
        } else {
            AngleHeight(settingsVm, onSave, Modifier.weight(1f))
        }
    }
    if (info) InfoDialog(
        "Высота",
        if (tab == 0)
            "Поставьте первую точку у основания объекта, вторую — на верхней точке. Результат — вертикальная разница между точками " +
                "(ось вертикали берётся из ARCore).\n\nТочность: ограничена отслеживанием ARCore; на высоких объектах и при слабой текстуре ошибка растёт."
        else
            "Встаньте на известном расстоянии от объекта. Прицельтесь верхним ребром телефона на верх объекта и нажмите «С датчика». " +
                "Далее либо укажите высоту глаз над землёй, либо прицельтесь на основание и снимите второй угол.\n\n" +
                "Точность: зависит от точности прицеливания и введённого расстояния; при углах свыше 89° расчёт невозможен."
    ) { info = false }
}

@Composable
private fun AngleHeight(settingsVm: SettingsViewModel, onSave: (MeasureResult, String) -> Unit, modifier: Modifier) {
    val tiltVm: TiltViewModel = viewModel()
    val tilt by tiltVm.tilt.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val u = settings.unit
    var dist by rememberSaveable { mutableStateOf("") }
    var top by rememberSaveable { mutableStateOf("") }
    var eye by rememberSaveable { mutableStateOf("") }
    var base by rememberSaveable { mutableStateOf("") }
    var useBase by rememberSaveable { mutableStateOf(false) }
    var save by remember { mutableStateOf(false) }

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!tiltVm.sensor.available) {
            Text("В устройстве нет датчиков наклона. Введите углы вручную или используйте AR.")
        }
        NumField("Расстояние до объекта, " + u.label, dist, { dist = it }, Modifier.fillMaxWidth())
        ElevationField("Угол на вершину, °", top, { top = it }, tilt)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!useBase, { useBase = false }, label = { Text("Высота глаз") })
            FilterChip(useBase, { useBase = true }, label = { Text("Угол на основание") })
        }
        if (useBase) ElevationField("Угол на основание, ° (вниз — минус)", base, { base = it }, tilt)
        else NumField("Высота глаз над землёй, " + u.label, eye, { eye = it }, Modifier.fillMaxWidth())

        val d = dist.toDoubleRu()?.div(u.perMeter)
        val a = top.toDoubleRu()
        val h: Double? = if (d != null && a != null && d > 0) {
            if (useBase) base.toDoubleRu()?.let { Geometry.heightByBase(d, a, it) }
            else eye.toDoubleRu()?.let { Geometry.heightByEye(d, a, it / u.perMeter) }
        } else null
        val ok = h != null && h > 0
        ResultCard(if (ok) Fmt.length(h!!, u) else "—", "Приблизительная высота объекта")
        Button(onClick = { save = true }, enabled = ok) { Text("Сохранить") }
        Note("Угол берётся вдоль верхнего ребра телефона. Это оценка, а не точное измерение.")
        if (save && ok) {
            val details = "Расстояние " + dist + " " + u.label + ", угол на вершину " + top + "°, " +
                (if (useBase) "угол на основание $base°" else "высота глаз $eye " + u.label)
            val r = MeasureResult(MeasureKind.LENGTH, h!!, details, "Высота", "Датчики наклона + ввод")
            SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
        }
    }
}
