package ru.piterkronstadt.guide.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ru.piterkronstadt.guide.data.AgeGroup
import ru.piterkronstadt.guide.data.TourPreferences
import ru.piterkronstadt.guide.data.TourWeather

private val durationOptions = listOf(30, 60, 90, 120, 180, 240, 360)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TourPreferencesDialog(
    initial: TourPreferences,
    areaLabel: String,
    modeLabel: String,
    usesLocation: Boolean,
    onDismiss: () -> Unit,
    onApply: (TourPreferences) -> Unit,
) {
    var weather by rememberSaveable { mutableStateOf(initial.weather) }
    var groupText by rememberSaveable { mutableStateOf(initial.groupSize.toString()) }
    var ages by rememberSaveable { mutableStateOf(ArrayList(initial.ages)) }
    var duration by rememberSaveable { mutableStateOf(initial.availableMinutes) }
    val count = groupText.toIntOrNull() ?: 0
    val canApply = count > 0 && ages.isNotEmpty() && ages.size <= count

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Параметры прогулки") },
        containerColor = MaterialTheme.colorScheme.surface,
        text = {
            Column(
                Modifier.heightIn(max = 470.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text("$areaLabel · $modeLabel", style = MaterialTheme.typography.bodyMedium)
                Text("Погода", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (condition in TourWeather.entries) {
                        PreferenceChip(condition.label, weather == condition) { weather = condition }
                    }
                }
                if (weather == TourWeather.WET) {
                    Text("Осмотр под крышей, переходы между местами на улице.",
                        style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = groupText,
                    onValueChange = { groupText = it.filter(Char::isDigit) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Сколько человек") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = count < 1,
                    singleLine = true,
                )
                Text("Возраст участников", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (age in AgeGroup.entries) {
                        PreferenceChip(age.label, age in ages) {
                            ages = ArrayList(if (age in ages) ages - age else ages + age)
                        }
                    }
                }
                if (ages.isEmpty() || (count > 0 && ages.size > count)) {
                    Text(
                        if (ages.isEmpty()) "Выберите хотя бы одну возрастную группу."
                        else "Возрастных групп больше, чем участников.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Text("Время всей прогулки", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (minutes in durationOptions) {
                        PreferenceChip(tourDuration(minutes), duration == minutes) { duration = minutes }
                    }
                }
                Text("Включает дорогу, осмотр и паузы.", style = MaterialTheme.typography.bodySmall)
                if (usesLocation) {
                    Text("При онлайн-расчёте BRouter получает координаты старта и остановок.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
        confirmButton = {
            Button(enabled = canApply, onClick = {
                onApply(TourPreferences(weather, count, ages.toSet(), duration))
            }) { Text("Подобрать маршрут") }
        },
    )
}

@Composable
private fun PreferenceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

internal fun tourDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes мин"
    minutes % 60 == 0 -> "${minutes / 60} ч"
    else -> "${minutes / 60} ч ${minutes % 60} мин"
}
