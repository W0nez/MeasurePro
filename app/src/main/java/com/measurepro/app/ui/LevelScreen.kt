package com.measurepro.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.measurepro.app.data.Fmt
import com.measurepro.app.data.MeasureKind
import com.measurepro.app.sensors.TiltMath
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel
import com.measurepro.app.viewmodel.TiltViewModel
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

private const val LEVEL_INFO =
    "Горизонтальный режим: положите телефон на поверхность. Пузырёк смещается в сторону более высокого края.\n" +
        "Вертикальный режим: приложите телефон длинным ребром к стене или стойке, экраном от себя; показывается отклонение от отвеса.\n\n" +
        "Когда отклонение становится меньше 0,5°, срабатывают вибрация и звук (их можно отключить в настройках).\n\n" +
        "Калибровка: положите телефон на заведомо ровную поверхность (для вертикали — на заведомо вертикальную) и нажмите «Калибровать ноль». " +
        "Точность зависит от датчика телефона: обычно доли градуса — не заменяет строительный уровень."

@Composable
fun LevelScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel, onBack: () -> Unit) {
    val tiltVm: TiltViewModel = viewModel()
    val tilt by tiltVm.tilt.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val onSave = rememberSaveAction(historyVm)
    val ctx = LocalContext.current
    var vertical by rememberSaveable { mutableStateOf(false) }
    var frozen by remember { mutableStateOf<Triple<Double, Double, Double>?>(null) }
    var info by remember { mutableStateOf(false) }
    var save by remember { mutableStateOf(false) }
    var levelState by remember { mutableStateOf(false) }

    val raw = tilt?.let { TiltMath.levelAngles(it.up, vertical) }
    val ox = (if (vertical) settings.vertX else settings.flatX).toDouble()
    val oy = (if (vertical) settings.vertY else settings.flatY).toDouble()
    val liveX = (raw?.first ?: 0.0) - ox
    val liveY = (raw?.second ?: 0.0) - oy
    val liveMain = if (vertical) abs(liveX) else hypot(liveX, liveY)
    val shown = frozen ?: Triple(liveX, liveY, liveMain)

    LaunchedEffect(liveMain, tilt != null) {
        if (tilt == null) return@LaunchedEffect
        if (!levelState && liveMain < 0.5) levelState = true
        else if (levelState && liveMain > 1.0) levelState = false
    }
    LaunchedEffect(levelState) {
        if (levelState) Feedback.levelReached(ctx, settings.sound, settings.vibrate)
    }

    val maxDeg = 10.0
    val tx by animateFloatAsState((shown.first / maxDeg).coerceIn(-1.0, 1.0).toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "bx")
    val ty by animateFloatAsState((shown.second / maxDeg).coerceIn(-1.0, 1.0).toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "by")
    val okColor = Color(0xFF4CAF50)
    val ringColor = MaterialTheme.colorScheme.outline
    val bubbleColor = if (levelState) okColor else MaterialTheme.colorScheme.primary

    Column(Modifier.fillMaxSize()) {
        ScreenTop("Уровень", onBack) {
            IconButton(onClick = { info = true }) { Icon(Icons.Default.Info, "Инструкция") }
        }
        if (!tiltVm.sensor.available) {
            CenterMessage("В устройстве нет акселерометра или гироскопа — цифровой уровень недоступен. Эмуляция датчиков не используется.")
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!vertical, { vertical = false; frozen = null }, label = { Text("Горизонтальный") })
                    FilterChip(vertical, { vertical = true; frozen = null }, label = { Text("Вертикальный") })
                }
                Canvas(Modifier.size(260.dp)) {
                    val r = size.minDimension / 2
                    val c = center
                    drawCircle(ringColor, r - 2.dp.toPx(), c, style = Stroke(3.dp.toPx()))
                    drawLine(ringColor, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.dp.toPx())
                    drawLine(ringColor, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.dp.toPx())
                    drawCircle(if (levelState) okColor else ringColor, 24.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                    val b = Offset(c.x + tx * (r - 24.dp.toPx()), c.y - ty * (r - 24.dp.toPx()))
                    drawCircle(bubbleColor.copy(alpha = 0.85f), 18.dp.toPx(), b)
                }
                BigValue(Fmt.angle(shown.third), color = if (levelState) okColor else MaterialTheme.colorScheme.onSurface)
                Text(
                    if (levelState) "Ровно" else String.format(
                        Locale.getDefault(), "X: %.1f°   Y: %.1f°", shown.first, shown.second
                    ),
                    style = MaterialTheme.typography.titleMedium
                )
                if (vertical && tilt != null && abs(tilt!!.up[1]) < 0.5f) {
                    Note("Держите телефон вертикально — сейчас отклонение от вертикали неоднозначно.")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { frozen = if (frozen == null) Triple(liveX, liveY, liveMain) else null }) {
                        Text(if (frozen == null) "Зафиксировать" else "Снять")
                    }
                    OutlinedButton(onClick = { save = true }) { Text("Сохранить") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = raw != null,
                        onClick = { raw?.let { settingsVm.setLevelOffset(vertical, it.first.toFloat(), it.second.toFloat()) } }
                    ) { Text("Калибровать ноль") }
                    OutlinedButton(onClick = { settingsVm.setLevelOffset(vertical, 0f, 0f) }) { Text("Сбросить") }
                }
                Note("Возможна погрешность датчика. Показываемое значение не заменяет поверенный уровень.")
                SensorSourceNote(tiltVm.sensor.sourceName)
            }
        }
    }
    if (info) InfoDialog("Уровень", LEVEL_INFO) { info = false }
    if (save) {
        val r = MeasureResult(
            MeasureKind.ANGLE, shown.third,
            String.format(Locale.getDefault(), "%s режим, X: %.1f°, Y: %.1f°", if (vertical) "Вертикальный" else "Горизонтальный", shown.first, shown.second),
            "Уровень", "Датчики: " + tiltVm.sensor.sourceName
        )
        SaveDialog(defaultName(r.tool), { save = false }) { onSave(r, it) }
    }
}
