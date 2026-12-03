package ru.piterkronstadt.guide.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import ru.piterkronstadt.guide.data.*

@Composable
internal fun CatalogFilterDialog(
    places: List<Place>,
    current: PlaceFilters,
    location: LocationState,
    onLocate: () -> Unit,
    onDismiss: () -> Unit,
    onApply: (PlaceFilters) -> Unit,
) {
    var draft by remember { mutableStateOf(current) }
    val context = LocalContext.current
    val scoped = remember(places, draft.regionId) { places.filter { draft.regionId == null || it.area.regionId == draft.regionId } }
    val regions = remember(places) { places.associate { it.area.regionId to it.region } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Фильтры мест") },
        text = {
            Column(Modifier.heightIn(max = 490.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterValue("Регион", draft.regionId, regions.keys.toList(), { regions.getValue(it) }) {
                    draft = draft.copy(regionId = it, district = null)
                }
                FilterValue("Район", draft.district, scoped.mapNotNull(Place::district).distinct().sorted(), { it }) {
                    draft = draft.copy(district = it)
                }
                FilterValue("Категория", draft.category, places.map(Place::category).distinct().sorted(), { it }) {
                    draft = draft.copy(category = it)
                }
                FilterValue("Расстояние по прямой", draft.radiusKm, listOf(1, 3, 5, 10, 25, 50), { "До $it км" }) {
                    draft = draft.copy(radiusKm = it)
                    if (it != null && location !is LocationState.Found && location != LocationState.Loading) onLocate()
                }
                if (draft.radiusKm != null && location !is LocationState.Found) {
                    if (location == LocationState.Loading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text("Определяем местоположение…", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(if (location == LocationState.PermissionDenied)
                            "Разрешите геолокацию в настройках приложения или уберите ограничение по расстоянию."
                            else "Нужно определить местоположение.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = onLocate) { Text("Определить местоположение") }
                    }
                }
                FilterValue("Помещение", draft.shelter, Shelter.entries, Shelter::label) {
                    draft = draft.copy(shelter = it)
                }
                FilterValue("Вход", draft.admission, Admission.entries, Admission::label) {
                    draft = draft.copy(admission = it)
                }
                FilterValue("Время осмотра", draft.maxMinutes, listOf(15, 30, 45, 60, 90), { "До $it мин" }) {
                    draft = draft.copy(maxMinutes = it)
                }
                val time = draft.visitAt
                val moscow = moscowCalendar()
                val format = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru-RU")).apply {
                    timeZone = moscow.timeZone
                }
                TextButton(onClick = {
                    time?.let { moscow.timeInMillis = it }
                    DatePickerDialog(context, { _, year, month, day ->
                        TimePickerDialog(context, { _, hour, minute ->
                            moscow.clear()
                            moscow.set(year, month, day, hour, minute)
                            draft = draft.copy(visitAt = moscow.timeInMillis)
                        }, moscow[Calendar.HOUR_OF_DAY], moscow[Calendar.MINUTE], true).show()
                    }, moscow[Calendar.YEAR], moscow[Calendar.MONTH], moscow[Calendar.DAY_OF_MONTH]).show()
                }) { Text(time?.let { "Открыто · ${format.format(Date(it))}" } ?: "Открыто в выбранное время") }
                if (time != null) {
                    Text("Московское время. Только места с проверенным графиком на эту дату.",
                        style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { draft = draft.copy(visitAt = null) }) { Text("Убрать время") }
                }
            }
        },
        dismissButton = { TextButton(onClick = { onApply(PlaceFilters()) }) { Text("Сбросить") } },
        confirmButton = {
            Button(enabled = draft.radiusKm == null || location is LocationState.Found,
                onClick = { onApply(draft) }) { Text("Показать") }
        },
    )
}

@Composable
private fun <T> FilterValue(title: String, current: T?, values: List<T>, label: (T) -> String, onChange: (T?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$title · ${current?.let(label) ?: "Любой"}")
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 300.dp)) {
            DropdownMenuItem(text = { Text("Любой") }, onClick = { expanded = false; onChange(null) })
            values.forEach { value ->
                DropdownMenuItem(text = { Text(label(value)) }, onClick = { expanded = false; onChange(value) })
            }
        }
    }
}
