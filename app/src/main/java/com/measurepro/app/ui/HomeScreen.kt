@file:OptIn(ExperimentalMaterial3Api::class)

package com.measurepro.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class ToolCard(val route: String, val icon: String, val title: String, val desc: String)

private val tools = listOf(
    ToolCard("ruler", "📏", "Рулетка", "Расстояния через камеру (AR)"),
    ToolCard("protractor", "📐", "Угломер", "Наклон, углы между поверхностями"),
    ToolCard("level", "🎚", "Уровень", "Пузырьковый уровень"),
    ToolCard("area", "⬛", "Площадь", "Длина × ширина"),
    ToolCard("height", "↕", "Высота", "Через AR или по углу"),
    ToolCard("history", "🕘", "История", "Сохранённые измерения")
)

@Composable
fun HomeScreen(onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenTop("Measure Pro")
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(tools) { t ->
                Card(onClick = { onOpen(t.route) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp).heightIn(min = 120.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Text(t.icon, fontSize = 34.sp)
                        Column {
                            Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(t.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Note(
            "Измерения смартфоном приблизительны: погрешность зависит от метода, света и поверхности. " +
                "Не используйте для ответственных работ.",
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}
