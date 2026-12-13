@file:OptIn(ExperimentalMaterial3Api::class)

package com.measurepro.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.measurepro.app.data.Fmt
import com.measurepro.app.data.HistoryEntry
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun shareFile(ctx: Context, f: File, mime: String) {
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Экспорт измерений"))
}

@Composable
fun HistoryScreen(settingsVm: SettingsViewModel, historyVm: HistoryViewModel) {
    val items by historyVm.items.collectAsState()
    val settings by settingsVm.settings.collectAsState()
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HistoryEntry?>(null) }
    var delete by remember { mutableStateOf<HistoryEntry?>(null) }
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    fun export(csv: Boolean) {
        if (items.isEmpty()) { Toast.makeText(ctx, "История пуста", Toast.LENGTH_SHORT).show(); return }
        shareFile(ctx, historyVm.export(csv, settings.unit), if (csv) "text/csv" else "text/plain")
    }

    Column(Modifier.fillMaxSize()) {
        ScreenTop("История") {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Меню") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Экспорт в TXT") }, onClick = { menu = false; export(false) })
                DropdownMenuItem(text = { Text("Экспорт в CSV") }, onClick = { menu = false; export(true) })
                DropdownMenuItem(text = { Text("Очистить историю") }, onClick = { menu = false; confirmClear = true })
            }
        }
        if (items.isEmpty()) {
            CenterMessage("История пуста. Сохраняйте результаты кнопкой «Сохранить» в любом инструменте.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.id }) { e ->
                    val value = Fmt.entry(e, settings.unit)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(e.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(e.tool + " · " + e.method + " · " + fmt.format(Date(e.timestamp)), style = MaterialTheme.typography.bodySmall)
                            if (e.details.isNotBlank()) Text(e.details, style = MaterialTheme.typography.bodySmall)
                            Row {
                                TextButton(onClick = {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Measure Pro", e.name + ": " + value))
                                    Toast.makeText(ctx, "Скопировано", Toast.LENGTH_SHORT).show()
                                }) { Text("Копировать") }
                                TextButton(onClick = { editing = e }) { Text("Изменить") }
                                TextButton(onClick = { delete = e }) { Text("Удалить") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Очистить историю?") },
        text = { Text("Все сохранённые измерения будут удалены без возможности восстановления.") },
        confirmButton = { TextButton(onClick = { historyVm.clear(); confirmClear = false }) { Text("Очистить") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } }
    )
    delete?.let { d ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text("Удалить запись?") },
            text = { Text(d.name) },
            confirmButton = { TextButton(onClick = { historyVm.delete(d.id); delete = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { delete = null }) { Text("Отмена") } }
        )
    }
    editing?.let { e ->
        var name by remember(e.id) { mutableStateOf(e.name) }
        var details by remember(e.id) { mutableStateOf(e.details) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Изменить запись") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                    OutlinedTextField(details, { details = it }, label = { Text("Заметка") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    historyVm.edit(e.copy(name = name.ifBlank { e.tool }, details = details))
                    editing = null
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } }
        )
    }
}
