package ru.piterkronstadt.guide.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.piterkronstadt.guide.data.CatalogTour
import ru.piterkronstadt.guide.data.Place

internal enum class GuideTab(val label: String, val icon: ImageVector) {
    MAP("Карта", Icons.Default.LocationOn),
    ROUTES("Маршруты", Icons.AutoMirrored.Filled.List),
    PLACES("Места", Icons.Default.Info),
    FAVORITES("Избранное", Icons.Default.Favorite),
}

internal enum class GuideAppearance(val label: String) {
    SYSTEM("Как в системе"), LIGHT("Светлая"), DARK("Тёмная"),
}

@Composable
internal fun CatalogSearch(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value, onChange, modifier, singleLine = true,
        placeholder = { Text("Поиск мест") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Поиск мест") },
        trailingIcon = if (value.isBlank()) null else {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, "Очистить поиск") } }
        },
        shape = RoundedCornerShape(24.dp),
    )
}

@Composable
internal fun PlacesPage(places: List<Place>, empty: String, onOpen: (Place) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (places.isEmpty()) item { Text(empty, style = MaterialTheme.typography.bodyLarge) }
        items(places, key = Place::id) { place ->
            Card(onClick = { onOpen(place) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium)
                    Text("${place.area.label} · ${place.category}", style = MaterialTheme.typography.bodyMedium)
                    Text(place.address, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
internal fun RoutesPage(
    tours: List<CatalogTour>,
    areaNames: Map<String, String>,
    saved: Set<String>,
    onOpen: (CatalogTour) -> Unit,
    onSave: (CatalogTour) -> Unit,
    onPlan: (() -> Unit)? = null,
    onTrip: (() -> Unit)? = null,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        if (onPlan != null) {
            item { Button(onClick = onPlan, modifier = Modifier.fillMaxWidth()) { Text("Спланировать прогулку") } }
        }
        if (onTrip != null) {
            item { OutlinedButton(onClick = onTrip, modifier = Modifier.fillMaxWidth()) { Text("Маршрут между точками") } }
        }
        if (tours.isEmpty()) item { Text("Сохраните маршрут во вкладке «Маршруты».") }
        items(tours.sortedByDescending { it.id in saved }, key = CatalogTour::id) { tour ->
            Card(onClick = { onOpen(tour) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 14.dp, top = 7.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                        Text(tour.title, style = MaterialTheme.typography.titleMedium)
                        Text("${areaNames[tour.areaId].orEmpty()} · остановок: ${tour.stopIds.size}",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    val selected = tour.id in saved
                    IconButton(onClick = { onSave(tour) }) {
                        Icon(if (selected) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            if (selected) "Убрать сохранённый маршрут" else "Сохранить маршрут")
                    }
                }
            }
        }
    }
}

@Composable
internal fun FavoritesPage(
    places: List<Place>,
    tours: List<CatalogTour>,
    areaNames: Map<String, String>,
    saved: Set<String>,
    onPlace: (Place) -> Unit,
    onTour: (CatalogTour) -> Unit,
    onSave: (CatalogTour) -> Unit,
) {
    var showRoutes by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showRoutes, onClick = { showRoutes = false }, label = { Text("Места") })
            FilterChip(selected = showRoutes, onClick = { showRoutes = true }, label = { Text("Маршруты") })
        }
        if (showRoutes) RoutesPage(tours, areaNames, saved, onTour, onSave)
        else PlacesPage(places, "Добавьте место в избранное из его карточки.", onPlace)
    }
}

@Composable
internal fun GuideSettings(appearance: GuideAppearance, onAppearance: (GuideAppearance) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GuideAppearance.entries.forEach { option ->
            Surface(onClick = { onAppearance(option) }, modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = option == appearance, onClick = null, modifier = Modifier.padding(12.dp))
                    Text(option.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
internal fun GuideNavigation(tab: GuideTab, onTab: (GuideTab) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
        GuideTab.entries.forEach { item ->
            NavigationBarItem(selected = tab == item, onClick = { onTab(item) },
                icon = { Icon(item.icon, contentDescription = null) },
                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                alwaysShowLabel = true)
        }
    }
}
