package ru.piterkronstadt.guide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil
import ru.piterkronstadt.guide.data.TransitJourney
import ru.piterkronstadt.guide.data.TransitKind

@Composable
internal fun TransitJourneyPanel(journey: TransitJourney) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(15.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Поездка · ≈ ${minutes(journey.seconds)}", style = MaterialTheme.typography.titleMedium)
        val wait = journey.waitSeconds?.let { " · ожидание ≈ ${minutes(it)}" }.orEmpty()
        Text("Пересадок: ${journey.transfers}$wait", style = MaterialTheme.typography.bodySmall)
        var boarded = false
        for (leg in journey.legs) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val color = Color(leg.kind.color)
                Text(leg.kind.icon, color = color, style = MaterialTheme.typography.titleMedium)
                Column {
                    val transit = leg.kind != TransitKind.WALK
                    val prefix = if (transit && boarded && !leg.stayOnVehicle) "Пересадка · " else ""
                    val number = leg.number?.let { " $it" }.orEmpty()
                    Text("$prefix${leg.kind.label}$number · ≈ ${minutes(leg.seconds)}",
                        color = color, fontWeight = FontWeight.SemiBold)
                    val stops = listOfNotNull(leg.from, leg.to).joinToString(" → ")
                    if (stops.isNotEmpty()) Text(stops, style = MaterialTheme.typography.bodySmall)
                    leg.headsign?.let { Text("В сторону: $it", style = MaterialTheme.typography.bodySmall) }
                    if (transit) {
                        val source = if (leg.realtime) "Прогноз" else "По расписанию"
                        Text("$source · ${time(leg.startMillis)} – ${time(leg.endMillis)}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    if (transit) boarded = true
                }
            }
        }
        Text("Данные OpenTripPlanner · время московское", style = MaterialTheme.typography.labelSmall)
    }
}

private fun minutes(seconds: Double) = tourDuration(ceil(seconds / 60).toInt())

private fun time(millis: Long) = SimpleDateFormat("HH:mm", Locale.forLanguageTag("ru-RU")).apply {
    timeZone = TimeZone.getTimeZone("Europe/Moscow")
}.format(Date(millis))
