package com.measurepro.app.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporter {
    private fun date(ts: Long) = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ts))

    fun toTxt(items: List<HistoryEntry>, u: LengthUnit): String = buildString {
        appendLine("Measure Pro — экспорт измерений")
        appendLine("Значения получены смартфоном и могут содержать погрешность.")
        appendLine()
        items.forEach { e ->
            appendLine("[" + date(e.timestamp) + "] " + e.name + ": " + Fmt.entry(e, u))
            appendLine("  Инструмент: " + e.tool + "; метод: " + e.method)
            if (e.details.isNotBlank()) appendLine("  " + e.details)
        }
    }

    private fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    fun toCsv(items: List<HistoryEntry>, u: LengthUnit): String = buildString {
        append('\uFEFF')
        appendLine("Дата;Название;Инструмент;Метод;Значение;Единица;Детали")
        items.forEach { e ->
            appendLine(
                listOf(
                    q(date(e.timestamp)), q(e.name), q(e.tool), q(e.method),
                    q(Fmt.entryNumber(e, u)), q(Fmt.entryUnit(e, u)), q(e.details)
                ).joinToString(";")
            )
        }
    }

    fun write(context: Context, csv: Boolean, items: List<HistoryEntry>, u: LengthUnit): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val f = File(dir, "measure_pro_" + stamp + if (csv) ".csv" else ".txt")
        f.writeText(if (csv) toCsv(items, u) else toTxt(items, u), Charsets.UTF_8)
        return f
    }
}
