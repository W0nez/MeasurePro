@file:OptIn(ExperimentalMaterial3Api::class)

package com.measurepro.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.measurepro.app.data.LengthUnit
import com.measurepro.app.data.MeasureKind
import com.measurepro.app.sensors.Tilt
import com.measurepro.app.sensors.TiltMath
import com.measurepro.app.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MeasureResult(
    val kind: MeasureKind,
    val value: Double,
    val details: String,
    val tool: String,
    val method: String
)

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun String.toDoubleRu(): Double? = replace(',', '.').trim().toDoubleOrNull()

fun defaultName(tool: String): String =
    tool + " " + SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

@Composable
fun rememberSaveAction(historyVm: HistoryViewModel): (MeasureResult, String) -> Unit {
    val ctx = LocalContext.current
    return remember(historyVm) {
        { r: MeasureResult, n: String ->
            historyVm.add(r.kind, r.value, r.tool, r.method, r.details, n)
            Toast.makeText(ctx, "Сохранено в историю", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun ScreenTop(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Назад") }
            }
        },
        actions = actions,
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
    )
}

@Composable
fun Tabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    TabRow(selectedTabIndex = selected, containerColor = Color.Transparent) {
        titles.forEachIndexed { i, t ->
            Tab(selected = i == selected, onClick = { onSelect(i) }, text = { Text(t, maxLines = 1) })
        }
    }
}

@Composable
fun BigValue(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(
        text, modifier = modifier, color = color, fontSize = 40.sp,
        fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace
    )
}

@Composable
fun CenterMessage(text: String, button: String? = null, onClick: () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        if (button != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Понятно") } },
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(text) } }
    )
}

@Composable
fun SaveDialog(defaultName: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сохранить измерение") },
        text = {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onSave(name); onDismiss() }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@Composable
fun UnitChips(current: LengthUnit, onChange: (LengthUnit) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LengthUnit.entries.forEach { u ->
            FilterChip(selected = u == current, onClick = { onChange(u) }, label = { Text(u.label) })
        }
    }
}

@Composable
fun NumField(label: String, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onValue, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = modifier
    )
}

/** Угол «с датчика»: возвышение верхнего ребра телефона над горизонтом (sign = -1 — угол вниз). */
@Composable
fun ElevationField(label: String, value: String, onValue: (String) -> Unit, tilt: Tilt?, sign: Int = 1) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField(label, value, onValue, Modifier.weight(1f))
        FilledTonalButton(
            enabled = tilt != null,
            onClick = {
                tilt?.let {
                    onValue(String.format(Locale.getDefault(), "%.1f", sign * TiltMath.elevationDeg(it.up)))
                }
            }
        ) { Text("С датчика") }
    }
}

@Composable
fun ResultCard(value: String, caption: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            BigValue(value)
            if (caption.isNotBlank()) Text(caption, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun SensorSourceNote(sourceName: String) = Note("Датчик: $sourceName")
