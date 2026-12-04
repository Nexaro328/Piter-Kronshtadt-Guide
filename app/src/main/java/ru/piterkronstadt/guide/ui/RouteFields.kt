package ru.piterkronstadt.guide.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.piterkronstadt.guide.data.Place
import ru.piterkronstadt.guide.data.TravelMode

@Composable
internal fun EndpointButton(field: EndpointField, value: String, onClick: (EndpointField) -> Unit) {
    Surface(
        onClick = { onClick(field) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(field.label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TravelModeButtons(mode: TravelMode, trip: Boolean, onMode: (TravelMode) -> Unit) {
    val modes = if (trip) TravelMode.entries else listOf(TravelMode.WALKING, TravelMode.DRIVING)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        modes.forEach { option ->
            val label = when (option) {
                TravelMode.WALKING -> "Пешком"
                TravelMode.DRIVING -> "Авто"
                TravelMode.TRANSIT -> "Транспорт"
            }
            FilterChip(selected = mode == option, onClick = { onMode(option) }, label = { Text(label) })
        }
    }
}

@Composable
internal fun EndpointPicker(
    field: EndpointField,
    searchPlaces: (String) -> List<Place>,
    onPlace: (Place) -> Unit,
    onLocation: () -> Unit,
    onMap: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable(field) { mutableStateOf("") }
    val results = searchPlaces(query)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(field.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CatalogSearch(query, { query = it }, Modifier.fillMaxWidth())
                Row {
                    if (field == EndpointField.FROM) {
                        TextButton(onClick = onLocation, modifier = Modifier.weight(1f)) {
                            Text("Моё местоположение")
                        }
                    }
                    TextButton(onClick = onMap, modifier = Modifier.weight(1f)) { Text("На карте") }
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    if (results.isEmpty()) item { Text("Места не найдены") }
                    items(results, key = Place::id) { place ->
                        Surface(onClick = { onPlace(place) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(vertical = 9.dp)) {
                                Text(place.name, style = MaterialTheme.typography.bodyMedium)
                                Text(place.area.label + " · " + place.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}
