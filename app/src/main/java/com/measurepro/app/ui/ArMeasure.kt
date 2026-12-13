package com.measurepro.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.measurepro.app.ar.ArEngine
import com.measurepro.app.ar.ArSessionController
import com.measurepro.app.ar.ArUiState
import com.measurepro.app.data.Fmt
import com.measurepro.app.data.MeasureKind
import com.measurepro.app.data.Settings
import com.measurepro.app.domain.Geometry
import java.util.Locale

enum class ArTool(val needed: Int) { RULER(2), CAMERA(0), AREA(3), HEIGHT(2), ANGLE(3) }

@Composable
fun ArMeasure(
    tool: ArTool,
    settings: Settings,
    onSave: (MeasureResult, String) -> Unit,
    onCalibrate: ((Double) -> Unit)? = null
) {
    val ctx = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    if (!granted) {
        CenterMessage(
            "Для измерений через камеру нужен доступ к камере. Изображение не сохраняется и никуда не передаётся.\n\n" +
                "Без камеры доступен ручной режим на соседней вкладке.",
            "Разрешить камеру"
        ) { launcher.launch(Manifest.permission.CAMERA) }
    } else {
        val activity = ctx.findActivity()
        if (activity == null) {
            CenterMessage("Не удалось получить доступ к окну приложения.")
        } else {
            val controller = remember(activity) { ArSessionController(activity) }
            ArSessionHost(controller, tool, settings, onSave, onCalibrate)
        }
    }
}

@Composable
private fun ArSessionHost(
    controller: ArSessionController,
    tool: ArTool,
    settings: Settings,
    onSave: (MeasureResult, String) -> Unit,
    onCalibrate: ((Double) -> Unit)?
) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> controller.onResume()
                Lifecycle.Event.ON_PAUSE -> controller.onPause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose {
            owner.lifecycle.removeObserver(obs)
            controller.onPause()
            controller.close()
        }
    }
    val engine = controller.engine
    val err = controller.error
    when {
        err != null -> CenterMessage(
            err + "\n\nАльтернатива без AR: используйте ручной режим на соседней вкладке (расчёт по углу и введённым размерам)."
        )
        engine == null -> CenterMessage("Подготовка AR…")
        else -> ArMeasureContent(tool, engine, settings, onSave, onCalibrate)
    }
}

private class Calc(val value: String, val hint: String, val result: MeasureResult?, val raw: Double? = null)

private fun scaleText(s: Double) = "масштаб ×" + String.format(Locale.getDefault(), "%.3f", s)

private fun calculate(tool: ArTool, st: ArUiState, s: Settings, frozen: Double?): Calc {
    val p = st.points
    val sc = s.scale
    val u = s.unit
    val ret = st.reticleWorld
    val method = "AR (ARCore)"
    return when (tool) {
        ArTool.RULER -> when {
            p.size >= 2 -> {
                val raw = Geometry.dist(p[0], p[1])
                val d = raw * sc
                Calc(Fmt.length(d, u), "Расстояние между точками",
                    MeasureResult(MeasureKind.LENGTH, d, "Две точки, " + scaleText(sc), "Рулетка", method), raw)
            }
            p.size == 1 && ret != null ->
                Calc(Fmt.length(Geometry.dist(p[0], ret) * sc, u), "Предварительно — поставьте вторую точку", null)
            else -> Calc("—", "", null)
        }
        ArTool.CAMERA -> {
            val cam = st.cameraPos
            val live = if (cam != null && ret != null) Geometry.dist(cam, ret) * sc else null
            val shown = frozen ?: live
            Calc(
                shown?.let { Fmt.length(it, u) } ?: "—",
                if (frozen != null) "Зафиксировано" else "От телефона до точки под перекрестием",
                frozen?.let { MeasureResult(MeasureKind.LENGTH, it, "От камеры до объекта, " + scaleText(sc), "Расстояние до объекта", method) }
            )
        }
        ArTool.AREA -> when {
            p.size >= 3 -> {
                val r = Geometry.rect(p[0], p[1], p[2])
                if (r == null) Calc("—", "Точки совпадают", null) else {
                    val a = r.area * sc * sc
                    Calc(Fmt.area(a, u),
                        "Длина " + Fmt.length(r.length * sc, u) + " × ширина " + Fmt.length(r.width * sc, u),
                        MeasureResult(MeasureKind.AREA, a,
                            "Длина " + Fmt.length(r.length * sc, u) + ", ширина " + Fmt.length(r.width * sc, u) + " (прямоугольник), " + scaleText(sc),
                            "Площадь", method))
                }
            }
            p.size == 2 -> Calc(Fmt.length(Geometry.dist(p[0], p[1]) * sc, u), "Длина. Поставьте третью точку для ширины", null)
            else -> Calc("—", "", null)
        }
        ArTool.HEIGHT -> when {
            p.size >= 2 -> {
                val h = Geometry.verticalDiff(p[0], p[1]) * sc
                Calc(Fmt.length(h, u), "Вертикальная разница между точками",
                    MeasureResult(MeasureKind.LENGTH, h, "Вертикаль между двумя точками, " + scaleText(sc), "Высота", method))
            }
            p.size == 1 && ret != null ->
                Calc(Fmt.length(Geometry.verticalDiff(p[0], ret) * sc, u), "Предварительно — поставьте верхнюю точку", null)
            else -> Calc("—", "", null)
        }
        ArTool.ANGLE -> when {
            p.size >= 3 -> {
                val a = Geometry.angleAt(p[0], p[1], p[2])
                if (a == null) Calc("—", "Точки совпадают", null)
                else Calc(Fmt.angle(a), "Угол при второй точке",
                    MeasureResult(MeasureKind.ANGLE, a, "Три точки в AR, вершина — вторая точка", "Угломер (камера)", method))
            }
            p.size == 2 && ret != null -> {
                val a = Geometry.angleAt(p[0], p[1], ret)
                Calc(if (a != null) Fmt.angle(a) else "—", "Предварительно — поставьте третью точку", null)
            }
            else -> Calc("—", "", null)
        }
    }
}

private fun stepHint(tool: ArTool, n: Int): String {
    val l = when (tool) {
        ArTool.RULER -> listOf("Наведите перекрестие на первую точку и нажмите «Поставить точку»", "Наведите на вторую точку", "Готово")
        ArTool.CAMERA -> listOf("Наведите перекрестие на объект и нажмите «Зафиксировать»")
        ArTool.AREA -> listOf("Точка 1: начало длины", "Точка 2: конец длины", "Точка 3: на противоположной стороне (ширина)", "Готово")
        ArTool.HEIGHT -> listOf("Точка 1: основание объекта", "Точка 2: верхняя точка", "Готово")
        ArTool.ANGLE -> listOf("Точка 1: на первой стороне угла", "Точка 2: вершина угла", "Точка 3: на второй стороне", "Готово")
    }
    return l[n.coerceIn(0, l.size - 1)]
}

@Composable
private fun ArMeasureContent(
    tool: ArTool,
    engine: ArEngine,
    settings: Settings,
    onSave: (MeasureResult, String) -> Unit,
    onCalibrate: ((Double) -> Unit)?
) {
    val st by engine.state.collectAsState()
    LaunchedEffect(tool) { engine.reset() }
    var frozen by remember(tool) { mutableStateOf<Double?>(null) }
    var saveOpen by remember { mutableStateOf(false) }
    var calOpen by remember { mutableStateOf(false) }
    val calc = calculate(tool, st, settings, frozen)
    val measurer = rememberTextMeasurer()
    val unit = settings.unit
    val sc = settings.scale

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { engine.glView }, modifier = Modifier.fillMaxSize())

        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val reticleColor = if (st.reticleHit) Color(0xFF4CAF50) else Color.White.copy(alpha = 0.7f)
            drawCircle(reticleColor, 16.dp.toPx(), c, style = Stroke(2.dp.toPx()))
            drawCircle(reticleColor, 2.5.dp.toPx(), c)
            val s = st.screen
            for (i in 1 until s.size) {
                val a = s[i - 1]; val b = s[i]
                if (a != null && b != null) {
                    drawLine(Color(0xFFFFC107), a, b, 3.dp.toPx())
                    if (tool != ArTool.ANGLE) {
                        val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
                        val txt = Fmt.length(Geometry.dist(st.points[i - 1], st.points[i]) * sc, unit)
                        drawText(measurer, txt, mid + Offset(-30.dp.toPx(), -22.dp.toPx()),
                            TextStyle(color = Color.White, fontSize = 14.sp, background = Color.Black.copy(alpha = 0.6f)))
                    }
                }
            }
            if (tool != ArTool.CAMERA && st.reticleHit && st.points.size in 1 until tool.needed) {
                s.lastOrNull()?.let {
                    drawLine(Color.White.copy(alpha = 0.8f), it, c, 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                }
            }
            s.forEach { o ->
                if (o != null) {
                    drawCircle(Color(0xFFFFC107), 8.dp.toPx(), o)
                    drawCircle(Color.Black, 8.dp.toPx(), o, style = Stroke(1.5.dp.toPx()))
                }
            }
            if (tool == ArTool.ANGLE && s.size >= 3) {
                val v = s[1]
                if (v != null) drawText(measurer, calc.value, v + Offset(14.dp.toPx(), -30.dp.toPx()),
                    TextStyle(color = Color.White, fontSize = 16.sp, background = Color.Black.copy(alpha = 0.6f)))
            }
        }

        st.message?.let {
            Surface(
                Modifier.align(Alignment.TopCenter).padding(12.dp),
                shape = RoundedCornerShape(12.dp), color = Color.Black.copy(alpha = 0.65f)
            ) { Text(it, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = Color.White, style = MaterialTheme.typography.bodySmall) }
        }

        Card(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.93f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stepHint(tool, if (tool == ArTool.CAMERA) 0 else st.points.size), style = MaterialTheme.typography.bodySmall)
                BigValue(calc.value)
                if (calc.hint.isNotBlank()) Text(calc.hint, style = MaterialTheme.typography.bodySmall)
                Note(
                    "Возможна погрешность" + (if (st.depthActive) " (глубина включена)" else " (датчик глубины не используется)") +
                        ", см. ⓘ. Основа: " + (st.hitKind ?: "—") + "."
                )
                Spacer(Modifier.height(4.dp))
                if (tool == ArTool.CAMERA) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val cam = st.cameraPos
                                val r = st.reticleWorld
                                frozen = if (frozen != null) null
                                else if (cam != null && r != null) Geometry.dist(cam, r) * sc
                                else null
                            },
                            enabled = frozen != null || st.reticleHit,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (frozen == null) "Зафиксировать" else "Снять") }
                        OutlinedButton(onClick = { saveOpen = true }, enabled = calc.result != null) { Text("Сохранить") }
                    }
                } else {
                    Button(
                        onClick = { engine.addPoint() },
                        enabled = st.tracking && st.reticleHit && st.points.size < tool.needed,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Поставить точку") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { engine.undo() }, enabled = st.points.isNotEmpty()) { Text("Назад") }
                        OutlinedButton(onClick = { engine.reset() }, enabled = st.points.isNotEmpty()) { Text("Сброс") }
                        OutlinedButton(onClick = { saveOpen = true }, enabled = calc.result != null) { Text("Сохранить") }
                        if (tool == ArTool.RULER && onCalibrate != null && calc.raw != null) {
                            OutlinedButton(onClick = { calOpen = true }) { Text("Калибр.") }
                        }
                    }
                }
            }
        }
    }

    if (saveOpen && calc.result != null) {
        SaveDialog(defaultName(calc.result.tool), { saveOpen = false }) { name -> onSave(calc.result, name) }
    }
    if (calOpen && calc.raw != null && onCalibrate != null) {
        CalibrateDialog(settings, calc.raw, onDismiss = { calOpen = false }, onCalibrate = onCalibrate)
    }
}

@Composable
private fun CalibrateDialog(settings: Settings, raw: Double, onDismiss: () -> Unit, onCalibrate: (Double) -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Калибровка масштаба") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Вы измерили предмет известной длины (например, лист А4 — 29,7 см). Введите его реальную длину в «" + settings.unit.label + "».")
                NumField("Реальная длина, " + settings.unit.label, text, { text = it })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val real = text.toDoubleRu()
                if (real == null || real <= 0.0) { error = "Введите положительное число"; return@TextButton }
                val factor = (real / settings.unit.perMeter) / raw
                if (factor < 0.5 || factor > 2.0) {
                    error = "Расхождение слишком велико — проверьте точки и единицы"
                    return@TextButton
                }
                onCalibrate(factor)
                onDismiss()
            }) { Text("Применить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}
