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
import com.measurepro.app.data.Fmt
import com.measurepro.app.data.MeasureKind
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel

@Composable
fun AreaScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel, onBack: () -> Unit) {
    val settings by settingsVm.settings.collectAsState()
    val onSave = rememberSaveAction(historyVm)
    var tab by rememberSaveable { mutableStateOf(0) }
    var info by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Площадь", onBack) {
            IconButton(onClick = { info = true }) { Icon(Icons.Default.Info, "Инструкция") }
        }
        Tabs(listOf("Камера (AR)", "Вручную"), tab) { tab = it }
        UnitChips(settings.unit, { settingsVm.setUnit(it) }, Modifier.padding(vertical = 4.dp))
        if (tab == 0) {
            Box(Modifier.weight(1f)) { ArMeasure(ArTool.AREA, settings, onSave) }
        } else {
            ManualArea(settingsVm, onSave, Modifier.weight(1f))
        }
    }
    if (info) InfoDialog(
        "Площадь",
        if (tab == 0)
            "Поставьте три точки: начало и конец длины, затем точку на противоположной стороне. Ширина — расстояние от третьей точки " +
                "до линии длины; фигура считается прямоугольником.\n\nПогрешность растёт для площади (ошибки длины и ширины складываются). " +
                "Единицы площади соответствуют выбранной единице длины."
        else
            "Введите длину и ширину, например по рулетке или по результатам измерений. Площадь = длина × ширина (прямоугольник). " +
                "Точность зависит только от введённых значений."
    ) { info = false }
}

@Composable
private fun ManualArea(settingsVm: SettingsViewModel, onSave: (MeasureResult, String) -> Unit, modifier: Modifier) {
    val settings by settingsVm.settings.collectAsState()
    val u = settings.unit
    var l by rememberSaveable { mutableStateOf("") }
    var w by rememberSaveable { mutableStateOf("") }
    var save by remember { mutableStateOf(false) }
    val lm = l.toDoubleRu()?.div(u.perMeter)
    val wm = w.toDoubleRu()?.div(u.perMeter)
    val area = if (lm != null && wm != null && lm > 0 && wm > 0) lm * wm else null

    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumField("Длина, " + u.label, l, { l = it }, Modifier.fillMaxWidth())
        NumField("Ширина, " + u.label, w, { w = it }, Modifier.fillMaxWidth())
        ResultCard(area?.let { Fmt.area(it, u) } ?: "—", "Площадь прямоугольника")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { save = true }, enabled = area != null) { Text("Сохранить") }
            OutlinedButton(onClick = { l = ""; w = "" }) { Text("Сброс") }
        }
        if (save && area != null) {
            val r = MeasureResult(MeasureKind.AREA, area, "Длина " + l + " " + u.label + " × ширина " + w + " " + u.label, "Площадь", "Ручной ввод")
            SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
        }
    }
}
