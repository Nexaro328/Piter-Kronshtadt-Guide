package ru.piterkronstadt.guide.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import ru.piterkronstadt.guide.data.GuideDistrict
import ru.piterkronstadt.guide.data.TourTheme

internal data class DistrictFilter(val ids: Set<String> = emptySet(), val theme: TourTheme? = null)

@Composable
internal fun DistrictDialog(
    districts: List<GuideDistrict>,
    current: DistrictFilter,
    showBoundaries: Boolean,
    onDismiss: () -> Unit,
    onApply: (DistrictFilter, Boolean) -> Unit,
) {
    var ids by remember { mutableStateOf(current.ids) }
    var theme by remember { mutableStateOf(current.theme) }
    var boundaries by remember { mutableStateOf(showBoundaries) }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * .55f).dp
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Районы и темы") },
        text = {
            LazyColumn(Modifier.heightIn(max = maxHeight), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().clickable { boundaries = !boundaries },
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = boundaries, onCheckedChange = { boundaries = it })
                        Text("Показывать границы на карте")
                    }
                    Text("Тема прогулки", style = MaterialTheme.typography.titleSmall)
                }
                items(TourTheme.entries.chunked(2)) { themes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        themes.forEach { option ->
                            FilterChip(
                                modifier = Modifier.weight(1f),
                                selected = option == theme,
                                onClick = { theme = option.takeUnless { option == theme } },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
                item {
                    Text("Районы", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                    FilterChip(selected = ids.isEmpty(), onClick = { ids = emptySet() },
                        label = { Text("Весь Санкт-Петербург") })
                }
                items(districts, key = GuideDistrict::id) { district ->
                    Column(Modifier.fillMaxWidth().clickable {
                        ids = if (district.id in ids) ids - district.id else ids + district.id
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = district.id in ids, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                            Text(district.name)
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onApply(DistrictFilter(ids, theme), boundaries) }) { Text("Показать") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
